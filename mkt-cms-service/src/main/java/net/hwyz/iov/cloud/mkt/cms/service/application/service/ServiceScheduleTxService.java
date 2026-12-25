package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceIdGenerator;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.TraceContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageCurrent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * 服务页调度事务服务（定时生效/到期、取消定时、立即下线）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.4：激活与到期都按 releaseId 比较后更新，重启或重复执行不重复切换；
 * 到期后无当前版本，不回退旧版本；锁顺序统一为「当前指针 → 页面版本」，避免死锁；
 * 调度器使用固定系统身份写操作留痕。
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceScheduleTxService {

    private static final String SYSTEM_OPERATOR = "system-scheduler";

    private final ServicePageRepository pageRepository;
    private final ServicePageCurrentRepository currentRepository;
    private final ServicePageOperationRepository operationRepository;
    private final ServicePublishTxService publishTxService;
    private final Clock clock;

    /**
     * 取消待生效版本（不改变当前页面）
     *
     * @param pageCode 页面编码
     * @param operator 操作人
     * @return 已取消的版本
     */
    @Transactional(rollbackFor = Exception.class)
    public ServicePage cancelSchedule(String pageCode, String operator) {
        ServicePage scheduled = pageRepository.findScheduled(pageCode)
                .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_SCHEDULE_CONFLICT,
                        "服务页没有待生效版本"));
        ServicePage locked = pageRepository.findByIdForUpdate(scheduled.getPageId())
                .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                        "服务页待生效版本不存在"));
        if (locked.getStatus() != ServicePageStatus.SCHEDULED) {
            throw new ServiceException(ServiceErrorCode.SERVICE_SCHEDULE_CONFLICT, "服务页待生效版本状态已变化");
        }
        Instant now = Instant.now(clock);
        ServicePage canceled = locked.withStatus(ServicePageStatus.CANCELED, operator, now);
        pageRepository.updateStatus(canceled);
        operationRepository.insert(ServicePageOperation.success(ServiceIdGenerator.operationId(),
                ServiceAction.CANCEL_SCHEDULE, "SERVICE_PAGE", canceled.getPageId(), operator, now,
                null, TraceContext.currentTraceId(), "pageCode=" + pageCode));
        log.info("服务页定时发布已取消: pageCode={}, releaseId={}", pageCode, canceled.getPageId());
        return canceled;
    }

    /**
     * 立即下线服务页并取消待生效版本（清空当前指针；保留历史）
     *
     * @param pageCode    页面编码
     * @param operator    操作人
     * @param lockVersion 可选指针乐观锁版本
     * @param requestId   可选请求标识（留痕）
     * @return 被下线的当前版本（无当前版本时返回 null）
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ServicePage offline(String pageCode, String operator, Integer lockVersion, String requestId) {
        Instant now = Instant.now(clock);
        ServicePageCurrent current = publishTxService.lockOrCreateCurrent(pageCode, now);
        if (lockVersion != null && current.getLockVersion() != lockVersion) {
            throw new ServiceException(ServiceErrorCode.SERVICE_VERSION_CONFLICT,
                    "服务页当前指针已被并发修改，请重新读取后重试");
        }
        boolean hadScheduled = false;
        ServicePage scheduled = pageRepository.findScheduled(pageCode).orElse(null);
        if (scheduled != null) {
            hadScheduled = true;
            ServicePage lockedScheduled = pageRepository.findByIdForUpdate(scheduled.getPageId())
                    .orElse(scheduled);
            if (lockedScheduled.getStatus() == ServicePageStatus.SCHEDULED) {
                pageRepository.updateStatus(lockedScheduled.withStatus(
                        ServicePageStatus.CANCELED, operator, now));
            }
        }
        if (current.getReleaseId() == null) {
            if (!hadScheduled) {
                throw new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                        "服务页当前没有可下线的页面");
            }
            return null;
        }
        ServicePage release = pageRepository.findByIdForUpdate(current.getReleaseId())
                .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                        "服务页当前版本不存在"));
        ServicePage offline = release.offline(operator, now);
        pageRepository.updateStatus(offline);
        // 服务页支持定向/灰度多个已发布版本：下线页面时一并置 OFFLINE，避免旧默认/定向版本被重新命中
        pageRepository.offlinePublishedReleases(pageCode, operator, now);
        if (currentRepository.clearPointer(pageCode, current.getLockVersion(), now) == 0) {
            throw new ServiceException(ServiceErrorCode.SERVICE_PUBLISH_CONFLICT,
                    "服务页当前版本已被并发切换，下线整体回滚");
        }
        operationRepository.insert(ServicePageOperation.success(ServiceIdGenerator.operationId(),
                ServiceAction.OFFLINE, "SERVICE_PAGE", release.getPageId(), operator, now,
                requestId, TraceContext.currentTraceId(), "pageCode=" + pageCode));
        log.info("服务页已立即下线: pageCode={}, releaseId={}", pageCode, release.getPageId());
        return offline;
    }

    /**
     * 激活到期的定时版本（调度器）
     *
     * @param releaseId 定时版本标识
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void activate(String releaseId) {
        ServicePage scheduled = pageRepository.findById(releaseId).orElse(null);
        if (scheduled == null || scheduled.getStatus() != ServicePageStatus.SCHEDULED) {
            return;
        }
        Instant now = Instant.now(clock);
        ServicePageCurrent current = publishTxService.lockOrCreateCurrent(scheduled.getPageCode(), now);
        ServicePage locked = pageRepository.findByIdForUpdate(releaseId).orElse(null);
        if (locked == null || locked.getStatus() != ServicePageStatus.SCHEDULED
                || locked.getEffectiveAt() == null || locked.getEffectiveAt().isAfter(now)) {
            return;
        }
        if (locked.getExpireAt() != null && !locked.getExpireAt().isAfter(now)) {
            pageRepository.updateStatus(locked.withStatus(ServicePageStatus.EXPIRED, SYSTEM_OPERATOR, now));
            return;
        }
        if (currentRepository.activate(scheduled.getPageCode(), current.getReleaseId(), releaseId, now) == 0) {
            log.info("服务页定时激活跳过（指针已变化）: releaseId={}", releaseId);
            return;
        }
        ServicePage activated = locked.toBuilder()
                .status(ServicePageStatus.PUBLISHED)
                .publishedAt(now)
                .modifyBy(SYSTEM_OPERATOR)
                .modifyTime(now)
                .build();
        pageRepository.updateStatus(activated);
        operationRepository.insert(ServicePageOperation.success(ServiceIdGenerator.operationId(),
                ServiceAction.SCHEDULE_ACTIVATE, "SERVICE_PAGE", releaseId, SYSTEM_OPERATOR, now,
                null, TraceContext.currentTraceId(), "pageCode=" + scheduled.getPageCode()));
        log.info("服务页定时版本已生效: pageCode={}, releaseId={}",
                scheduled.getPageCode(), releaseId);
    }

    /**
     * 清除已到期当前版本（调度器，不回退旧版本）
     *
     * @param releaseId 当前版本标识
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void expire(String releaseId) {
        ServicePage page = pageRepository.findById(releaseId).orElse(null);
        if (page == null || page.getStatus() != ServicePageStatus.PUBLISHED) {
            return;
        }
        Instant now = Instant.now(clock);
        ServicePageCurrent current = publishTxService.lockOrCreateCurrent(page.getPageCode(), now);
        if (!releaseId.equals(current.getReleaseId())) {
            return;
        }
        ServicePage locked = pageRepository.findByIdForUpdate(releaseId).orElse(null);
        if (locked == null || locked.getExpireAt() == null || locked.getExpireAt().isAfter(now)) {
            return;
        }
        if (currentRepository.expire(page.getPageCode(), releaseId, now) == 0) {
            return;
        }
        pageRepository.updateStatus(locked.withStatus(ServicePageStatus.EXPIRED, SYSTEM_OPERATOR, now));
        operationRepository.insert(ServicePageOperation.success(ServiceIdGenerator.operationId(),
                ServiceAction.SCHEDULE_EXPIRE, "SERVICE_PAGE", releaseId, SYSTEM_OPERATOR, now,
                null, TraceContext.currentTraceId(), "pageCode=" + page.getPageCode()));
        log.info("服务页当前版本已到期: pageCode={}, releaseId={}", page.getPageCode(), releaseId);
    }
}
