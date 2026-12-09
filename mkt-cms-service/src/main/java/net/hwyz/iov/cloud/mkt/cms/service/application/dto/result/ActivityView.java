package net.hwyz.iov.cloud.mkt.cms.service.application.dto.result;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;

/**
 * 活动管理视图（根状态 + 草稿/当前发布修订 + 展示状态 + 互动计数）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ActivityView {

    private final String activityId;

    private final ExploreContentStatus status;

    private final ActivityRevision draft;

    private final ActivityRevision published;

    private final boolean hasUnpublishedChanges;

    /**
     * 发布状态：UNPUBLISHED（从未发布）/ PUBLISHED（已发布）/ OFFLINE（已下线）。
     * <p>
     * 不得仅用根状态判断：根状态为 NULL 时表示从未发布（V1.1.9 起）。
     */
    private final String publishState;

    private final int lockVersion;

    private final ActivityPhase phase;

    /**
     * 点赞数；mkt-comm 不可用时为 null（不得伪装 0）
     */
    private final Long likeCount;

    /**
     * 可见评论数；mkt-comm 不可用时为 null（不得伪装 0）
     */
    private final Long commentCount;

    /**
     * 互动计数是否不可用（降级标记）
     */
    private final boolean interactionsUnavailable;
}
