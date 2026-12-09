package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.external;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ActivityInteractionGateway;
import net.hwyz.iov.cloud.mkt.comm.api.service.InteractionService;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.InteractionCountResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 活动互动计数网关实现（mkt-comm InteractionService Feign 适配）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.6 / D-027：
 * <ul>
 *   <li>批量上限 200（与 mkt-comm 契约一致），超出按 200 分片；入参去重保序；</li>
 *   <li>空集合短路，不发起远程调用；</li>
 *   <li>任何 {@link RuntimeException}（含 Feign 直抛与降级工厂抛出的 IllegalStateException）
 *       返回不可用标记，由视图层置 null 并标记 {@code interactionsUnavailable}；</li>
 *   <li>服务可用但目标缺失时按 0 返回（确实无互动）。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommActivityInteractionGatewayImpl implements ActivityInteractionGateway {

    /**
     * 单次调用批量上限（mkt-comm InteractionService 约束）
     */
    private static final int BATCH_LIMIT = 200;

    private final InteractionService interactionService;

    @Override
    public ActivityInteractionCountsResult counts(Collection<String> activityIds) {
        List<String> ids = normalize(activityIds);
        if (ids.isEmpty()) {
            return ActivityInteractionCountsResult.available(Map.of());
        }
        Map<String, ActivityInteractionCounts> counts = new LinkedHashMap<>();
        for (int start = 0; start < ids.size(); start += BATCH_LIMIT) {
            List<String> batch = ids.subList(start, Math.min(start + BATCH_LIMIT, ids.size()));
            List<InteractionCountResponse> response;
            try {
                response = interactionService.counts("ACTIVITY", batch);
            } catch (RuntimeException exception) {
                log.warn("读取活动互动计数失败，按不可用降级: batchSize={}, cause={}",
                        batch.size(), exception.getMessage());
                return ActivityInteractionCountsResult.unavailable();
            }
            if (response == null) {
                log.warn("活动互动计数返回结构不可用，按不可用降级: batchSize={}", batch.size());
                return ActivityInteractionCountsResult.unavailable();
            }
            for (InteractionCountResponse item : response) {
                if (item == null || !StringUtils.hasText(item.getBizId())) {
                    continue;
                }
                counts.put(item.getBizId(), ActivityInteractionCounts.builder()
                        .activityId(item.getBizId())
                        .likeCount(item.getLikeCount() == null ? 0L : item.getLikeCount())
                        .commentCount(item.getCommentCount() == null ? 0L : item.getCommentCount())
                        .build());
            }
            for (String id : batch) {
                counts.putIfAbsent(id, ActivityInteractionCounts.zero(id));
            }
        }
        return ActivityInteractionCountsResult.available(counts);
    }

    private List<String> normalize(Collection<String> activityIds) {
        if (activityIds == null || activityIds.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String id : activityIds) {
            if (StringUtils.hasText(id)) {
                unique.add(id.trim());
            }
        }
        return new ArrayList<>(unique);
    }
}
