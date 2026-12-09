package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ActivityView;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityException;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ActivityGuard;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExploreIdGenerator;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExploreJson;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.TraceContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.Activity;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivitySearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.SanitizedHtml;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ActivityInteractionGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreHtmlSanitizer;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ActivityContentHash;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreMediaValidator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 活动内容应用服务（管理端维护 + 发布/下线 + 手机读取装配）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.2～§21.5 / D-023～D-026：
 * <ul>
 *   <li>根实体 + 草稿/发布修订 + 当前指针；发布后修订不可改删；</li>
 *   <li>展示状态由服务端时间推导；根状态只由显式发布/下线改变；</li>
 *   <li>活动不落互动数据，计数由 mkt-comm 批量读取，失败降级为 null 并显式标记。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityAppService {

    private static final int MAX_TITLE_LENGTH = 64;

    private static final int MAX_SUMMARY_LENGTH = 200;

    private static final int MAX_REGION_LENGTH = 64;

    private static final int MAX_IMAGES = 9;

    private static final int MAX_REQUEST_ID_LENGTH = 64;

    private static final int MAX_ATTEMPTS = 3;

    private static final int MOBILE_PAGE_SIZE_DEFAULT = 10;

    private static final int MOBILE_PAGE_SIZE_MAX = 20;

    private final ActivityRepository activityRepository;
    private final ActivityOperationRepository operationRepository;
    private final ActivityPublishTxService publishTxService;
    private final ExploreHtmlSanitizer htmlSanitizer;
    private final ExploreMediaValidator mediaValidator;
    private final ActivityInteractionGateway interactionGateway;
    private final Clock clock;

    /**
     * 管理端检索（数据库物理分页由调用方 PageHelper 控制）
     *
     * @param criteria 检索条件
     * @return 活动视图列表
     */
    public List<ActivityView> search(ActivitySearchCriteria criteria) {
        Instant now = Instant.now(clock);
        List<Activity> roots = activityRepository.search(criteria, now);
        return buildViews(roots, now);
    }

    /**
     * 手机端活动列表（仅已发布、未下线、未结束；默认含未开始）
     *
     * @param phase 展示状态筛选（可空）
     * @return 活动视图列表
     */
    public List<ActivityView> mobileList(ActivityPhase phase) {
        Instant now = Instant.now(clock);
        List<ActivityRevision> revisions = activityRepository.searchVisible(phase, now);
        if (revisions.isEmpty()) {
            return List.of();
        }
        Map<String, ActivityRevision> revisionMap = new LinkedHashMap<>();
        for (ActivityRevision revision : revisions) {
            revisionMap.put(revision.getRevisionId(), revision);
        }
        Map<String, List<ActivityImage>> images = activityRepository.findImages(revisionMap.keySet());
        List<Activity> roots = new ArrayList<>(revisions.size());
        for (ActivityRevision revision : revisions) {
            roots.add(Activity.builder()
                    .activityId(revision.getActivityId())
                    .status(ExploreContentStatus.PUBLISHED)
                    .currentRevisionId(revision.getRevisionId())
                    .build());
        }
        return buildViews(roots, now, revisionMap, images);
    }

    /**
     * 手机端活动详情（已发布即可读，含已结束；未发布/已下线 105019）
     *
     * @param activityId 活动标识
     * @return 活动视图
     */
    public ActivityView mobileDetail(String activityId) {
        String id = ActivityGuard.requireText(activityId, "活动标识", 64);
        Instant now = Instant.now(clock);
        Activity root = activityRepository.find(id)
                .orElseThrow(() -> new ActivityException(ActivityErrorCode.ACTIVITY_NOT_FOUND,
                        "活动不存在: " + id));
        if (root.getStatus() != ExploreContentStatus.PUBLISHED || root.getCurrentRevisionId() == null) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_NOT_FOUND, "活动未发布或已下线: " + id);
        }
        return buildViews(List.of(root), now).get(0);
    }

    /**
     * 新增活动：创建根实体与 revision_no=1 的初始草稿
     *
     * @param cmd 新增命令
     * @return 活动视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ActivityView create(ActivityCmd cmd) {
        String operator = ActivityGuard.requireOperator(cmd.getOperator());
        ActivityRevision content = buildContent(cmd, ExploreIdGenerator.activityRevisionId(), 1,
                operator);
        Instant now = Instant.now(clock);
        Activity root = Activity.builder()
                .activityId(ExploreIdGenerator.activityId())
                .status(null)
                .draftRevisionId(content.getRevisionId())
                .currentRevisionId(null)
                .lockVersion(0)
                .createBy(operator)
                .createTime(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        content = content.toBuilder()
                .activityId(root.getActivityId())
                .createBy(operator)
                .createTime(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        activityRepository.insert(root);
        activityRepository.insertRevision(content);
        activityRepository.replaceImages(content.getRevisionId(), content.getImages(), operator, now);
        audit(ActivityAction.CREATE_ACTIVITY, root.getActivityId(), operator, now, null,
                "revisionId=" + content.getRevisionId());
        log.info("活动创建成功: activityId={}, operator={}", root.getActivityId(), operator);
        return view(root.getActivityId());
    }

    /**
     * 保存活动草稿：已有草稿原地更新，否则从当前发布修订复制生成下一修订
     *
     * @param cmd 修改命令
     * @return 活动视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ActivityView update(ActivityCmd cmd) {
        String operator = ActivityGuard.requireOperator(cmd.getOperator());
        String activityId = ActivityGuard.requireText(cmd.getActivityId(), "活动标识", 64);
        int expectedLockVersion = ActivityGuard.requireLockVersion(cmd.getLockVersion());
        Activity root = activityRepository.findForUpdate(activityId)
                .orElseThrow(() -> new ActivityException(ActivityErrorCode.ACTIVITY_NOT_FOUND,
                        "活动不存在: " + activityId));
        if (root.getLockVersion() != expectedLockVersion) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_VERSION_CONFLICT,
                    "活动已被修改，请基于最新乐观锁版本重试");
        }
        Instant now = Instant.now(clock);
        ActivityRevision draft = root.getDraftRevisionId() == null
                ? null : activityRepository.findRevision(root.getDraftRevisionId())
                .filter(revision -> revision.getRevisionStatus() == ExploreRevisionStatus.DRAFT)
                .orElse(null);
        ActivityRevision saved;
        if (draft != null) {
            ActivityRevision content = buildContent(cmd, draft.getRevisionId(), draft.getRevisionNo(),
                    operator);
            saved = draft.revised(content.getTitle(), content.getSummary(), content.getRegionText(),
                    content.getStartAt(), content.getEndAt(), content.isCommentable(), content.isLikeable(),
                    content.getContentType(), content.getBody(), content.getContentHash(),
                    content.getImages(), operator, now);
            if (activityRepository.updateDraftRevision(saved) == 0) {
                throw new ActivityException(ActivityErrorCode.ACTIVITY_VERSION_CONFLICT,
                        "活动草稿已被并发修改，请重试");
            }
        } else {
            int nextRevisionNo = activityRepository.findLatestRevision(activityId)
                    .map(latest -> latest.getRevisionNo() + 1)
                    .orElse(1);
            saved = buildContent(cmd, ExploreIdGenerator.activityRevisionId(), nextRevisionNo, operator)
                    .toBuilder()
                    .activityId(activityId)
                    .createBy(operator)
                    .createTime(now)
                    .modifyBy(operator)
                    .modifyTime(now)
                    .build();
            activityRepository.insertRevision(saved);
        }
        activityRepository.replaceImages(saved.getRevisionId(), saved.getImages(), operator, now);
        Activity updated = root.drafted(saved.getRevisionId(), operator, now);
        if (activityRepository.update(updated, expectedLockVersion) == 0) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_VERSION_CONFLICT,
                    "活动已被并发修改，请重试");
        }
        audit(ActivityAction.UPDATE_ACTIVITY, activityId, operator, now, null,
                "revisionNo=" + saved.getRevisionNo());
        log.info("活动草稿保存成功: activityId={}, revisionNo={}, operator={}",
                activityId, saved.getRevisionNo(), operator);
        return view(activityId);
    }

    /**
     * 发布草稿（幂等、乐观锁与发布前提校验）
     *
     * @param cmd 发布命令
     * @return 活动视图
     */
    public ActivityView publish(ActivityPublishCmd cmd) {
        String operator = ActivityGuard.requireOperator(cmd.getOperator());
        String activityId = ActivityGuard.requireText(cmd.getActivityId(), "活动标识", 64);
        String requestId = ActivityGuard.requireText(cmd.getRequestId(), "requestId",
                MAX_REQUEST_ID_LENGTH);
        int lockVersion = ActivityGuard.requireLockVersion(cmd.getLockVersion());
        String expected = StringUtils.hasText(cmd.getExpectedCurrentRevisionId())
                ? cmd.getExpectedCurrentRevisionId().trim() : null;

        ActivityRevision existing = activityRepository.findByRequestId(requestId).orElse(null);
        if (existing != null) {
            return idempotentView(existing, activityId, expected);
        }
        Activity root = activityRepository.find(activityId)
                .orElseThrow(() -> new ActivityException(ActivityErrorCode.ACTIVITY_NOT_FOUND,
                        "活动不存在: " + activityId));
        String requestHash = requestHash(activityId, root.getDraftRevisionId(), expected);
        ActivityPublishCmd normalized = ActivityPublishCmd.builder()
                .activityId(activityId)
                .requestId(requestId)
                .expectedCurrentRevisionId(expected)
                .lockVersion(lockVersion)
                .operator(operator)
                .build();
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                publishTxService.publish(normalized, requestHash);
                return view(activityId);
            } catch (DataIntegrityViolationException | PessimisticLockingFailureException e) {
                ActivityRevision winner = activityRepository.findByRequestId(requestId).orElse(null);
                if (winner != null) {
                    return idempotentView(winner, activityId, expected);
                }
                if (attempt == MAX_ATTEMPTS) {
                    log.warn("活动发布并发竞争重试耗尽: activityId={}, requestId={}", activityId, requestId);
                    throw new ActivityException(ActivityErrorCode.ACTIVITY_STATE_CONFLICT,
                            "活动发布并发竞争冲突，请重试", e);
                }
                log.info("活动发布并发竞争，重试: activityId={}, attempt={}", activityId, attempt);
            }
        }
        throw new ActivityException(ActivityErrorCode.ACTIVITY_STATE_CONFLICT, "活动发布失败，请重试");
    }

    /**
     * 立即下线（已下线幂等返回；未发布活动不允许下线）
     *
     * @param activityId         活动标识
     * @param expectedLockVersion 期望乐观锁版本
     * @param operator           操作人
     * @return 活动视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ActivityView offline(String activityId, Integer expectedLockVersion, String operator) {
        String currentOperator = ActivityGuard.requireOperator(operator);
        String id = ActivityGuard.requireText(activityId, "活动标识", 64);
        int lockVersion = ActivityGuard.requireLockVersion(expectedLockVersion);
        Activity root = activityRepository.findForUpdate(id)
                .orElseThrow(() -> new ActivityException(ActivityErrorCode.ACTIVITY_NOT_FOUND,
                        "活动不存在: " + id));
        if (root.getStatus() == ExploreContentStatus.OFFLINE) {
            return view(id);
        }
        if (root.getStatus() != ExploreContentStatus.PUBLISHED || root.getCurrentRevisionId() == null) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_STATE_CONFLICT,
                    "活动尚未发布，无法下线");
        }
        if (root.getLockVersion() != lockVersion) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_VERSION_CONFLICT,
                    "活动已被修改，请基于最新乐观锁版本重试");
        }
        Instant now = Instant.now(clock);
        Activity updated = root.offline(currentOperator, now);
        if (activityRepository.update(updated, lockVersion) == 0) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_VERSION_CONFLICT,
                    "活动已被并发修改，下线失败");
        }
        audit(ActivityAction.OFFLINE_ACTIVITY, id, currentOperator, now, null, null);
        log.info("活动下线成功: activityId={}, operator={}", id, currentOperator);
        return view(id);
    }

    /**
     * 管理端活动视图（含草稿、当前发布修订、展示状态与互动计数）
     *
     * @param activityId 活动标识
     * @return 活动视图
     */
    public ActivityView view(String activityId) {
        String id = ActivityGuard.requireText(activityId, "活动标识", 64);
        Instant now = Instant.now(clock);
        Activity root = activityRepository.find(id)
                .orElseThrow(() -> new ActivityException(ActivityErrorCode.ACTIVITY_NOT_FOUND,
                        "活动不存在: " + id));
        return buildViews(List.of(root), now).get(0);
    }

    /**
     * 活动互动目标只读状态（供 mkt-comm 写入前校验）
     *
     * @param activityId 活动标识
     * @return 目标状态视图（不存在返回 exists=false，不抛异常）
     */
    public ActivityTargetStatus targetStatus(String activityId) {
        String id = ActivityGuard.requireText(activityId, "活动标识", 64);
        Activity root = activityRepository.find(id).orElse(null);
        if (root == null) {
            return ActivityTargetStatus.notFound(id);
        }
        ActivityRevision current = root.getCurrentRevisionId() == null
                ? null : activityRepository.findRevision(root.getCurrentRevisionId()).orElse(null);
        boolean published = root.getStatus() == ExploreContentStatus.PUBLISHED && current != null;
        return ActivityTargetStatus.builder()
                .activityId(id)
                .exists(true)
                .interactable(published)
                .commentable(published && current.isCommentable())
                .likeable(published && current.isLikeable())
                .status(root.getStatus() == null ? null : root.getStatus().name())
                .startAt(current == null ? null : current.getStartAt())
                .endAt(current == null ? null : current.getEndAt())
                .build();
    }

    /**
     * 手机列表页大小收敛
     *
     * @param size 请求页大小
     * @return 合法页大小
     */
    public int normalizePageSize(Integer size) {
        if (size == null || size <= 0) {
            return MOBILE_PAGE_SIZE_DEFAULT;
        }
        return Math.min(size, MOBILE_PAGE_SIZE_MAX);
    }

    private List<ActivityView> buildViews(List<Activity> roots, Instant now) {
        Set<String> revisionIds = roots.stream()
                .flatMap(root -> Stream.of(root.getDraftRevisionId(), root.getCurrentRevisionId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<String, ActivityRevision> revisions = activityRepository.findRevisions(revisionIds);
        Map<String, List<ActivityImage>> images = activityRepository.findImages(revisionIds);
        return buildViews(roots, now, revisions, images);
    }

    private List<ActivityView> buildViews(List<Activity> roots, Instant now,
                                          Map<String, ActivityRevision> revisions,
                                          Map<String, List<ActivityImage>> images) {
        if (roots.isEmpty()) {
            return List.of();
        }
        Map<String, ActivityRevision> withImages = withImages(revisions, images);
        ActivityInteractionCountsResult counts = interactionGateway.counts(
                roots.stream().map(Activity::getActivityId).collect(Collectors.toCollection(LinkedHashSet::new)));
        List<ActivityView> views = new ArrayList<>(roots.size());
        for (Activity root : roots) {
            ActivityRevision draft = root.getDraftRevisionId() == null
                    ? null : withImages.get(root.getDraftRevisionId());
            ActivityRevision published = root.getCurrentRevisionId() == null
                    ? null : withImages.get(root.getCurrentRevisionId());
            ActivityRevision display = published != null ? published : draft;
            ActivityPhase phase = display == null ? null
                    : ActivityPhase.of(display.getStartAt(), display.getEndAt(), now);
            ActivityInteractionCounts item = counts.isAvailable()
                    ? counts.getCounts().getOrDefault(root.getActivityId(),
                    ActivityInteractionCounts.zero(root.getActivityId())) : null;
            views.add(ActivityView.builder()
                    .activityId(root.getActivityId())
                    .status(root.getStatus())
                    .publishState(publishState(root, published))
                    .draft(draft)
                    .published(published)
                    .hasUnpublishedChanges(draft != null)
                    .lockVersion(root.getLockVersion())
                    .phase(phase)
                    .likeCount(item == null ? null : item.getLikeCount())
                    .commentCount(item == null ? null : item.getCommentCount())
                    .interactionsUnavailable(item == null)
                    .build());
        }
        return views;
    }

    /**
     * 发布状态：以当前发布指针是否存在为主，根状态只区分已发布/已下线
     *
     * @param root      活动根实体
     * @param published 当前发布修订（可空）
     * @return UNPUBLISHED / PUBLISHED / OFFLINE
     */
    private String publishState(Activity root, ActivityRevision published) {
        if (published == null) {
            return "UNPUBLISHED";
        }
        return root.getStatus() == ExploreContentStatus.OFFLINE ? "OFFLINE" : "PUBLISHED";
    }

    private Map<String, ActivityRevision> withImages(Map<String, ActivityRevision> revisions,
                                                     Map<String, List<ActivityImage>> images) {
        Map<String, ActivityRevision> result = new LinkedHashMap<>();
        for (Map.Entry<String, ActivityRevision> entry : revisions.entrySet()) {
            result.put(entry.getKey(), entry.getValue().toBuilder()
                    .images(images.getOrDefault(entry.getKey(), List.of()))
                    .build());
        }
        return result;
    }

    private ActivityRevision buildContent(ActivityCmd cmd, String revisionId, int revisionNo,
                                          String operator) {
        String title = ActivityGuard.requireText(cmd.getTitle(), "活动标题", MAX_TITLE_LENGTH);
        String summary = ActivityGuard.optionalText(cmd.getSummary(), "活动摘要", MAX_SUMMARY_LENGTH);
        String region = ActivityGuard.requireText(cmd.getRegionText(), "活动所在地区", MAX_REGION_LENGTH);
        if (cmd.getStartAt() == null || cmd.getEndAt() == null) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    "活动开始时间与结束时间不能为空");
        }
        if (!cmd.getEndAt().isAfter(cmd.getStartAt())) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    "活动结束时间必须晚于开始时间");
        }
        boolean commentable = cmd.getCommentable() == null || cmd.getCommentable();
        boolean likeable = cmd.getLikeable() == null || cmd.getLikeable();
        List<ActivityImage> images = normalizeImages(cmd.getImages());
        SanitizedHtml sanitized = sanitize(cmd.getBody());
        String hash = ActivityContentHash.compute(title, summary, region, cmd.getStartAt(), cmd.getEndAt(),
                commentable, likeable, SanitizedHtml.CONTENT_TYPE, sanitized.getBody(), images);
        return ActivityRevision.builder()
                .revisionId(revisionId)
                .revisionNo(revisionNo)
                .title(title)
                .summary(summary)
                .regionText(region)
                .startAt(cmd.getStartAt())
                .endAt(cmd.getEndAt())
                .commentable(commentable)
                .likeable(likeable)
                .contentType(SanitizedHtml.CONTENT_TYPE)
                .body(sanitized.getBody())
                .contentHash(hash)
                .revisionStatus(ExploreRevisionStatus.DRAFT)
                .images(images)
                .build();
    }

    private List<ActivityImage> normalizeImages(List<ExploreImage> images) {
        if (images == null || images.isEmpty()) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    "活动封面图不能为空，至少 1 张");
        }
        if (images.size() > MAX_IMAGES) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    "活动封面图最多 " + MAX_IMAGES + " 张");
        }
        List<ActivityImage> normalized = new ArrayList<>(images.size());
        for (int index = 0; index < images.size(); index++) {
            ExploreImage image = images.get(index);
            if (image == null) {
                throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                        "第 " + (index + 1) + " 张图片不能为空");
            }
            try {
                mediaValidator.validateRequiredImage(image, "第 " + (index + 1) + " 张图片");
            } catch (ExploreException exception) {
                throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                        exception.getMessage());
            }
            normalized.add(ActivityImage.of(image));
        }
        return normalized;
    }

    private SanitizedHtml sanitize(String body) {
        try {
            return htmlSanitizer.sanitize(body);
        } catch (ExploreException exception) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    exception.getMessage());
        }
    }

    private String requestHash(String activityId, String draftRevisionId, String expected) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("activityId", activityId);
        payload.put("draftRevisionId", draftRevisionId);
        payload.put("expectedCurrentRevisionId", expected);
        return HexSha256.ofUtf8(ExploreJson.write(payload));
    }

    private ActivityView idempotentView(ActivityRevision existing, String activityId, String expected) {
        if (!activityId.equals(existing.getActivityId())
                || !Objects.equals(expected, existing.getExpectedCurrentRevisionId())
                || !requestHash(activityId, existing.getRevisionId(), expected)
                .equals(existing.getRequestHash())) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_IDEMPOTENCY_CONFLICT,
                    "同一 requestId 已用于不同发布命令");
        }
        return view(existing.getActivityId());
    }

    private void audit(ActivityAction action, String activityId, String operator, Instant now,
                       String requestId, String detail) {
        operationRepository.insert(ActivityOperation.success(ExploreIdGenerator.activityOperationId(),
                activityId, action, operator, now, requestId, TraceContext.currentTraceId(), detail));
    }

    /**
     * 活动互动目标状态（服务间只读契约）
     */
    @lombok.Getter
    @lombok.Builder
    @lombok.AllArgsConstructor
    public static class ActivityTargetStatus {

        private final String activityId;

        private final boolean exists;

        private final boolean interactable;

        private final boolean commentable;

        private final boolean likeable;

        private final String status;

        private final Instant startAt;

        private final Instant endAt;

        public static ActivityTargetStatus notFound(String activityId) {
            return ActivityTargetStatus.builder()
                    .activityId(activityId)
                    .exists(false)
                    .interactable(false)
                    .commentable(false)
                    .likeable(false)
                    .build();
        }
    }
}
