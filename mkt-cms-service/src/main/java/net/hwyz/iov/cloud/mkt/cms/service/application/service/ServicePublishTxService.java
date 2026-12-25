package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePagePublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePublishType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceIdGenerator;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.TraceContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageCurrent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * 服务页发布事务服务。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.4 / D-032：同一数据库事务内完成
 * 「锁当前指针 → 锁后重查幂等 → 校验 expectedReleaseId → 校验调度冲突 →
 * 校验 lockVersion 与草稿 → 重新物化快照与哈希 → 默认版本兜底校验 → 切换指针 → 写审计」，
 * 任一写入失败整体回滚；幂等冲突 105028、旧前提 105027、乐观锁 105026、调度冲突 105029。
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServicePublishTxService {

    private final ServicePageRepository pageRepository;
    private final ServicePageCurrentRepository currentRepository;
    private final ServicePageOperationRepository operationRepository;
    private final ServicePageContentService contentService;
    private final ServicePageValidator validator;
    private final Clock clock;

    /**
     * 发布事务
     *
     * @param cmd         发布命令（已规范化）
     * @param requestHash 规范化命令哈希
     * @return 发布版本
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ServicePage publish(ServicePagePublishCmd cmd, String requestHash) {
        String pageCode = ServiceProperties.PAGE_CODE;
        ServicePage existing = pageRepository.findByRequestId(cmd.getRequestId()).orElse(null);
        if (existing != null) {
            return requireSameCommand(existing, requestHash);
        }

        Instant now = Instant.now(clock);
        ServicePageCurrent current = lockOrCreateCurrent(pageCode, now);

        // 锁等待后必须看到最新已提交数据，不能用旧事务快照判断幂等与当前版本
        existing = pageRepository.findByRequestId(cmd.getRequestId()).orElse(null);
        if (existing != null) {
            return requireSameCommand(existing, requestHash);
        }
        if (!Objects.equals(cmd.getExpectedReleaseId(), current.getReleaseId())) {
            throw new ServiceException(ServiceErrorCode.SERVICE_PUBLISH_CONFLICT,
                    "服务页当前版本已变化，请重新读取后重试");
        }
        if (pageRepository.findScheduled(pageCode).isPresent()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_SCHEDULE_CONFLICT,
                    "服务页已存在待生效版本，请先取消定时发布");
        }

        ServicePage draft = pageRepository.findDraftForUpdate(pageCode)
                .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                        "服务页尚无草稿，无法发布"));
        if (cmd.getLockVersion() == null || draft.getLockVersion() != cmd.getLockVersion()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_VERSION_CONFLICT,
                    "服务页草稿已变化，请重新读取后重试");
        }

        // 发布前二次校验（阻止历史非法草稿绕过），同时物化新版本快照
        String releaseId = ServiceIdGenerator.releaseId();
        ServicePageSaveCmd saveCmd = validator.toSaveCmd(draft, contentService.load(draft.getPageId()));
        ServicePageValidator.ValidatedContent validated = validator.validateAndBuild(
                releaseId, pageCode, saveCmd.getTargeting(), saveCmd.getComponents(),
                cmd.getOperator(), now);

        ServicePublishType publishType = ServicePublishType.parse(cmd.getPublishType());
        ServicePageStatus status = publishType == ServicePublishType.SCHEDULED
                ? ServicePageStatus.SCHEDULED : ServicePageStatus.PUBLISHED;
        if (!validated.targeting().isEmpty() && !hasActiveDefaultRelease(pageCode, now)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    "定向/灰度版本发布前必须存在生效中的默认版本（无条件发布版本）");
        }

        int pageVersion = pageRepository.maxPageVersion(pageCode) + 1;
        Instant effectiveAt = publishType == ServicePublishType.SCHEDULED ? cmd.getEffectiveAt() : null;
        ServicePage release = ServicePage.releaseOf(draft, releaseId, pageVersion, status,
                validated.targeting(), validated.contentHash(), effectiveAt, cmd.getExpireAt(),
                cmd.getRequestId(), requestHash, cmd.getExpectedReleaseId(), cmd.getOperator(), now);
        pageRepository.insert(release);
        for (ServiceComponentData data : validated.components()) {
            pageRepository.insertComponent(data.getComponent());
            for (ServicePageItem item : data.getItems()) {
                pageRepository.insertItem(item);
            }
        }
        if (status == ServicePageStatus.PUBLISHED) {
            int switched = currentRepository.switchPointer(pageCode, current.getLockVersion(),
                    releaseId, now);
            if (switched == 0) {
                throw new ServiceException(ServiceErrorCode.SERVICE_PUBLISH_CONFLICT,
                        "服务页当前版本已被并发切换，发布整体回滚");
            }
        }
        operationRepository.insert(ServicePageOperation.success(ServiceIdGenerator.operationId(),
                ServiceAction.PUBLISH, "SERVICE_PAGE", releaseId, cmd.getOperator(), now,
                cmd.getRequestId(), TraceContext.currentTraceId(),
                "pageCode=" + pageCode + ", pageVersion=" + pageVersion
                        + ", status=" + status + ", publishType=" + publishType));
        log.info("服务页发布成功: pageCode={}, releaseId={}, pageVersion={}, status={}",
                pageCode, releaseId, pageVersion, status);
        return release;
    }

    /**
     * 获取或初始化服务页当前指针并加锁
     *
     * @param pageCode 页面编码
     * @param now      服务端时间
     * @return 已锁定的当前指针
     */
    public ServicePageCurrent lockOrCreateCurrent(String pageCode, Instant now) {
        ServicePageCurrent current = currentRepository.lock(pageCode).orElse(null);
        if (current != null) {
            return current;
        }
        currentRepository.insertEmpty(pageCode, now);
        return currentRepository.lock(pageCode)
                .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE,
                        "服务页当前指针初始化失败"));
    }

    private boolean hasActiveDefaultRelease(String pageCode, Instant now) {
        List<ServicePage> releases = pageRepository.findPublishedReleases(pageCode);
        for (ServicePage release : releases) {
            if (release.unconditional() && isActive(release, now)) {
                return true;
            }
        }
        return false;
    }

    private boolean isActive(ServicePage release, Instant now) {
        if (release.getEffectiveAt() != null && release.getEffectiveAt().isAfter(now)) {
            return false;
        }
        return release.getExpireAt() == null || release.getExpireAt().isAfter(now);
    }

    private ServicePage requireSameCommand(ServicePage existing, String requestHash) {
        if (!requestHash.equals(existing.getRequestHash())) {
            throw new ServiceException(ServiceErrorCode.SERVICE_IDEMPOTENCY_CONFLICT,
                    "同一 requestId 已用于不同发布命令");
        }
        return existing;
    }
}
