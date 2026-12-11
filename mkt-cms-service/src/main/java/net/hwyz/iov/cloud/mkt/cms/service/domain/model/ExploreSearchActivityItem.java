package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.Map;

/**
 * 聚合搜索「活动」域条目（读取时生成，不物化）。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.2：字段与探索页活动列表条目一致；
 * 互动计数来自 mkt-comm，不可用时置 {@code null} 并标记 {@code interactionsUnavailable}，
 * 不得伪造 0（AC-106 / INV-033 口径沿用）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ExploreSearchActivityItem {

    private final String activityId;

    private final String title;

    private final String summary;

    /**
     * 封面（有序图集首图；无图为 null）
     */
    private final Map<String, Object> cover;

    private final String regionText;

    private final Instant startAt;

    private final Instant endAt;

    /**
     * 展示状态：UPCOMING / ONGOING（搜索只返回未结束活动）
     */
    private final String phase;

    /**
     * 点赞数；互动服务不可用时为 null
     */
    private final Long likeCount;

    /**
     * 评论数；互动服务不可用时为 null
     */
    private final Long commentCount;

    /**
     * 互动计数是否不可用
     */
    private final boolean interactionsUnavailable;
}
