package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 活动互动计数（来自 mkt-comm，CMS 不落库）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ActivityInteractionCounts {

    private final String activityId;

    private final long likeCount;

    private final long commentCount;

    /**
     * 零计数（目标无互动数据时的占位，不代表服务不可用）
     *
     * @param activityId 活动标识
     * @return 计数
     */
    public static ActivityInteractionCounts zero(String activityId) {
        return new ActivityInteractionCounts(activityId, 0L, 0L);
    }
}
