package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePagePublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePublishResult;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePublishType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceGuard;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceJson;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务页发布应用服务（发布编排、幂等哈希、并发竞争重试、取消定时与立即下线）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.4：相同 requestId 复用原命令（即使当前指针已变化）；
 * 不同 requestId 的并发发布基于旧 expectedReleaseId 失败；锁竞争有限重试后 105030。
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServicePublishAppService {

    private static final int MAX_ATTEMPTS = 3;

    private static final int REQUEST_ID_MAX_LENGTH = 64;

    private final ServicePageRepository pageRepository;
    private final ServicePageContentService contentService;
    private final ServicePublishTxService publishTxService;
    private final ServiceScheduleTxService scheduleTxService;
    private final ServicePageAppService pageAppService;

    /**
     * 立即或定时发布服务页
     *
     * @param cmd 发布命令
     * @return 发布结果
     */
    public ServicePublishResult publish(ServicePagePublishCmd cmd) {
        String operator = ServiceGuard.requireOperator(cmd.getOperator());
        String pageCode = pageAppService.normalizePageCode(cmd.getPageCode());
        if (cmd.getRequestId() == null || cmd.getRequestId().trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "requestId 不能为空");
        }
        String requestId = ServiceGuard.requireText(cmd.getRequestId(), "requestId", REQUEST_ID_MAX_LENGTH);
        ServiceGuard.requireLockVersion(cmd.getLockVersion());
        pageAppService.validatePublishTimes(cmd);
        ServicePagePublishCmd normalized = normalize(cmd, operator, pageCode, requestId);

        // requestHash 仅绑定规范化发布命令字段（含 draft lockVersion，天然绑定草稿内容版本），
        // 不含 requestId 与服务端字段；同命令重试即使当前指针/草稿已变化也返回同一结果。
        String requestHash = requestHash(normalized);
        ServicePage existing = pageRepository.findByRequestId(normalized.getRequestId()).orElse(null);
        if (existing != null) {
            if (!requestHash.equals(existing.getRequestHash())) {
                throw new ServiceException(ServiceErrorCode.SERVICE_IDEMPOTENCY_CONFLICT,
                        "同一 requestId 已用于不同发布命令");
            }
            return new ServicePublishResult(existing);
        }

        pageRepository.findDraft(pageCode)
                .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                        "服务页尚无草稿，无法发布"));

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                ServicePage release = publishTxService.publish(normalized, requestHash);
                return new ServicePublishResult(release);
            } catch (DataIntegrityViolationException | PessimisticLockingFailureException e) {
                ServicePage winner = pageRepository.findByRequestId(normalized.getRequestId()).orElse(null);
                if (winner != null) {
                    if (!requestHash.equals(winner.getRequestHash())) {
                        throw new ServiceException(ServiceErrorCode.SERVICE_IDEMPOTENCY_CONFLICT,
                                "同一 requestId 已用于不同发布命令");
                    }
                    return new ServicePublishResult(winner);
                }
                if (attempt == MAX_ATTEMPTS) {
                    log.warn("服务页发布并发竞争重试耗尽: pageCode={}, requestId={}",
                            pageCode, normalized.getRequestId());
                    throw new ServiceException(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE,
                            "服务页发布并发竞争冲突，请重试", e);
                }
                log.info("服务页发布并发竞争，重试: pageCode={}, attempt={}", pageCode, attempt);
            }
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE, "服务页发布失败，请重试");
    }

    /**
     * 取消待生效版本（不改变当前页面）
     *
     * @param pageCode 页面编码
     * @param operator 操作人
     * @return 被取消的定时版本
     */
    public ServicePage cancelSchedule(String pageCode, String operator) {
        String currentOperator = ServiceGuard.requireOperator(operator);
        String code = pageAppService.normalizePageCode(pageCode);
        return scheduleTxService.cancelSchedule(code, currentOperator);
    }

    /**
     * 立即下线服务页（清空当前指针并取消待生效版本）
     *
     * @param pageCode    页面编码
     * @param operator    操作人
     * @param lockVersion 可选乐观锁（指针版本）
     * @param requestId   可选幂等请求标识（留痕）
     * @return 被下线的当前版本；无当前版本时返回 null
     */
    public ServicePage offline(String pageCode, String operator, Integer lockVersion, String requestId) {
        String currentOperator = ServiceGuard.requireOperator(operator);
        String code = pageAppService.normalizePageCode(pageCode);
        String normalizedRequestId = ServiceGuard.optionalText(requestId, "requestId", REQUEST_ID_MAX_LENGTH);
        return scheduleTxService.offline(code, currentOperator, lockVersion, normalizedRequestId);
    }


    private ServicePagePublishCmd normalize(ServicePagePublishCmd cmd, String operator,
                                            String pageCode, String requestId) {
        ServicePublishType publishType = ServicePublishType.parse(cmd.getPublishType());
        Instant effectiveAt = publishType == ServicePublishType.SCHEDULED ? cmd.getEffectiveAt() : null;
        return ServicePagePublishCmd.builder()
                .pageCode(pageCode)
                .requestId(requestId)
                .expectedReleaseId(cmd.getExpectedReleaseId())
                .lockVersion(cmd.getLockVersion())
                .publishType(publishType.name())
                .effectiveAt(effectiveAt)
                .expireAt(cmd.getExpireAt())
                .operator(operator)
                .build();
    }

    private String requestHash(ServicePagePublishCmd cmd) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("pageCode", cmd.getPageCode());
        root.put("lockVersion", cmd.getLockVersion());
        root.put("publishType", cmd.getPublishType());
        root.put("effectiveAt", iso(cmd.getEffectiveAt()));
        root.put("expireAt", iso(cmd.getExpireAt()));
        root.put("expectedReleaseId", cmd.getExpectedReleaseId());
        return HexSha256.ofUtf8(ServiceJson.write(root));
    }

    private String iso(Instant value) {
        return value == null ? null : DateTimeFormatter.ISO_INSTANT.format(value);
    }
}
