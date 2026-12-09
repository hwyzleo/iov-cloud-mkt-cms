package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExploreIdGenerator;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.TraceContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.Activity;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * 活动发布事务服务。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.3 / D-024：同一数据库事务内完成
 * “检查幂等 → 锁定活动根 → 重查幂等 → 校验 lockVersion 与 expectedCurrentRevisionId
 * → 草稿定稿 → 切换当前指针 → 写审计”，任一步失败整体回滚；
 * 不触达探索页页面版本、调度与当前页面指针。
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityPublishTxService {

    private final ActivityRepository activityRepository;
    private final ActivityOperationRepository operationRepository;
    private final Clock clock;

    /**
     * 活动发布事务
     *
     * @param cmd         发布命令（已规范化）
     * @param requestHash 规范化命令哈希
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void publish(ActivityPublishCmd cmd, String requestHash) {
        String activityId = cmd.getActivityId();
        ActivityRevision existing = activityRepository.findByRequestId(cmd.getRequestId()).orElse(null);
        if (existing != null) {
            requireSameCommand(existing, requestHash);
            return;
        }
        Activity root = activityRepository.findForUpdate(activityId)
                .orElseThrow(() -> new ActivityException(ActivityErrorCode.ACTIVITY_NOT_FOUND,
                        "活动不存在: " + activityId));
        // 锁等待后必须看到最新已提交数据，不能用旧快照判断幂等与当前指针
        existing = activityRepository.findByRequestId(cmd.getRequestId()).orElse(null);
        if (existing != null) {
            requireSameCommand(existing, requestHash);
            return;
        }
        if (root.getLockVersion() != cmd.getLockVersion()) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_VERSION_CONFLICT,
                    "活动已被修改，请基于最新乐观锁版本重试");
        }
        if (!Objects.equals(cmd.getExpectedCurrentRevisionId(), root.getCurrentRevisionId())) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_PUBLISH_CONFLICT,
                    "活动当前发布修订已变化，请重新读取后重试");
        }
        if (!StringUtils.hasText(root.getDraftRevisionId())) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_PUBLISH_CONFLICT,
                    "活动尚无草稿，无法发布");
        }
        ActivityRevision draft = activityRepository.findRevision(root.getDraftRevisionId())
                .filter(revision -> revision.getRevisionStatus() == ExploreRevisionStatus.DRAFT)
                .orElseThrow(() -> new ActivityException(ActivityErrorCode.ACTIVITY_PUBLISH_CONFLICT,
                        "活动草稿状态已变化，无法发布"));
        if (!StringUtils.hasText(draft.getTitle()) || draft.getStartAt() == null
                || draft.getEndAt() == null || !draft.getEndAt().isAfter(draft.getStartAt())) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    "活动草稿内容不完整，无法发布");
        }
        if (!StringUtils.hasText(draft.getBody())) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    "活动草稿正文为空，无法发布");
        }
        if (activityRepository.findImages(java.util.List.of(draft.getRevisionId()))
                .getOrDefault(draft.getRevisionId(), java.util.List.of()).isEmpty()) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    "活动草稿缺少封面图，无法发布");
        }

        Instant now = Instant.now(clock);
        ActivityRevision published = draft.published(cmd.getRequestId(), requestHash,
                cmd.getExpectedCurrentRevisionId(), cmd.getOperator(), now);
        if (activityRepository.publishRevision(published) == 0) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_PUBLISH_CONFLICT,
                    "活动草稿状态已变化，发布失败");
        }
        Activity updated = root.published(draft.getRevisionId(), cmd.getOperator(), now);
        if (activityRepository.update(updated, root.getLockVersion()) == 0) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_VERSION_CONFLICT,
                    "活动已被并发修改，发布整体回滚");
        }
        operationRepository.insert(ActivityOperation.success(ExploreIdGenerator.activityOperationId(),
                activityId, ActivityAction.PUBLISH_ACTIVITY, cmd.getOperator(), now, cmd.getRequestId(),
                TraceContext.currentTraceId(),
                "revisionId=" + draft.getRevisionId() + ", revisionNo=" + draft.getRevisionNo()));
        log.info("活动发布成功: activityId={}, revisionId={}, revisionNo={}",
                activityId, draft.getRevisionId(), draft.getRevisionNo());
    }

    private void requireSameCommand(ActivityRevision existing, String requestHash) {
        if (!requestHash.equals(existing.getRequestHash())) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_IDEMPOTENCY_CONFLICT,
                    "同一 requestId 已用于不同发布命令");
        }
    }
}
