package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchActivityItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ActivityInteractionGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 探索页聚合搜索「活动」域装配服务。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.3 / D-031-6：活动域复用 CMS 自身活动仓储，
 * {@code title LIKE %kw% OR region_text LIKE %kw%}，仅返回根状态 PUBLISHED、当前修订未下线且
 * {@code endAt > 服务端当前时间} 的活动，按 {@code startAt ASC + activityId ASC} 页码物理分页。
 * 互动计数来自 mkt-comm，不可用时置 {@code null} 并标记 {@code interactionsUnavailable}，不伪造 0。
 * 搜索结果不物化、不缓存（INV-040）。
 *
 * @author hwyz_leo
 */
@Service
@RequiredArgsConstructor
public class ExploreActivitySearchService {

    private final ActivityRepository activityRepository;

    private final ActivityInteractionGateway interactionGateway;

    private final Clock clock;

    /**
     * 活动域搜索（数据库物理分页）
     *
     * @param keyword 关键词（已 trim 并校验）
     * @param page    页码（从 0 开始）
     * @param size    页大小
     * @return 活动域分页结果（真无结果时 unavailable=false、total=0）
     */
    public ExploreSearchPage<ExploreSearchActivityItem> search(String keyword, int page, int size) {
        Instant now = Instant.now(clock);
        long total = activityRepository.countSearchVisible(keyword, now);
        long offset = (long) page * size;
        List<ActivityRevision> revisions = total <= 0 || offset >= total
                ? List.of() : activityRepository.findSearchVisiblePage(keyword, now, offset, size);
        return ExploreSearchPage.of(itemViews(revisions, now), total, page, size);
    }

    /**
     * 条目视图（读取时生成；一次批量查图集与互动计数，禁止 N+1）
     *
     * @param revisions 本页活动修订
     * @param now       服务端当前时间
     * @return 条目列表
     */
    private List<ExploreSearchActivityItem> itemViews(List<ActivityRevision> revisions, Instant now) {
        if (revisions.isEmpty()) {
            return List.of();
        }
        Set<String> revisionIds = new LinkedHashSet<>();
        Set<String> activityIds = new LinkedHashSet<>();
        for (ActivityRevision revision : revisions) {
            revisionIds.add(revision.getRevisionId());
            activityIds.add(revision.getActivityId());
        }
        Map<String, List<ActivityImage>> images = activityRepository.findImages(revisionIds);
        ActivityInteractionCountsResult counts = interactionGateway.counts(activityIds);
        List<ExploreSearchActivityItem> items = new ArrayList<>(revisions.size());
        for (ActivityRevision revision : revisions) {
            List<ActivityImage> revisionImages = images.getOrDefault(revision.getRevisionId(), List.of());
            ActivityInteractionCounts count = counts.isAvailable()
                    ? counts.getCounts().get(revision.getActivityId()) : null;
            items.add(ExploreSearchActivityItem.builder()
                    .activityId(revision.getActivityId())
                    .title(revision.getTitle())
                    .summary(revision.getSummary())
                    .cover(imageView(revisionImages.isEmpty() ? null : revisionImages.get(0)))
                    .regionText(revision.getRegionText())
                    .startAt(revision.getStartAt())
                    .endAt(revision.getEndAt())
                    .phase(ActivityPhase.of(revision.getStartAt(), revision.getEndAt(), now).name())
                    .likeCount(count == null ? null : count.getLikeCount())
                    .commentCount(count == null ? null : count.getCommentCount())
                    .interactionsUnavailable(count == null)
                    .build());
        }
        return items;
    }

    private Map<String, Object> imageView(ActivityImage image) {
        if (image == null || image.getUrl() == null || image.getUrl().trim().isEmpty()) {
            return null;
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("url", image.getUrl());
        view.put("width", image.getWidth());
        view.put("height", image.getHeight());
        view.put("mime", image.getMime());
        view.put("size", image.getSize());
        return view;
    }
}
