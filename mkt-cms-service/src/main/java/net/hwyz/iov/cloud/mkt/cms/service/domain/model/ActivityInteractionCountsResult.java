package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.Map;

/**
 * 活动互动计数查询结果（含可用性标记）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.5 / AC-106：mkt-comm 不可用时必须显式标记不可用，
 * 计数置 null 由视图层表达，禁止以 0 伪装「无互动」。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ActivityInteractionCountsResult {

    private final boolean available;

    private final Map<String, ActivityInteractionCounts> counts;

    /**
     * 可用结果
     *
     * @param counts 活动标识 → 计数
     * @return 结果
     */
    public static ActivityInteractionCountsResult available(Map<String, ActivityInteractionCounts> counts) {
        return new ActivityInteractionCountsResult(true, counts);
    }

    /**
     * 不可用结果（降级）
     *
     * @return 结果
     */
    public static ActivityInteractionCountsResult unavailable() {
        return new ActivityInteractionCountsResult(false, Map.of());
    }
}
