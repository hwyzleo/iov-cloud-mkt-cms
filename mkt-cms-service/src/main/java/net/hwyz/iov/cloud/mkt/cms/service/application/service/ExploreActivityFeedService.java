package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreComponentView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ActivityInteractionGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 探索页活动列表组件装配服务。
 * <p>
 * MKT-CMS-DSN-CR-009 §22 / D-028：活动列表组件零条目，页面发布只固定组件存在性、类型、
 * 受控配置与排序；活动内容在读取时实时查询 CMS 自身活动列表（根状态 PUBLISHED、未下线、
 * {@code endAt > 服务端当前时间}，含 UPCOMING 与 ONGOING），按 {@code startAt ASC + activityId ASC}
 * 页码物理分页。列表数据源为 CMS 自身故无组件级 {@code unavailable}；
 * 互动计数来自 mkt-comm，不可用时置 {@code null} 并标记 {@code interactionsUnavailable}，不得伪造 0。
 *
 * @author hwyz_leo
 */
@Service
@RequiredArgsConstructor
public class ExploreActivityFeedService {

    /**
     * 首屏条数缺省值（与元数据 activityFeedMaxItemsDefault 一致）
     */
    public static final int MAX_ITEMS_DEFAULT = 10;

    /**
     * 首屏条数上限（与元数据 activityFeedMaxItemsMax 一致）
     */
    public static final int MAX_ITEMS_MAX = 20;

    /**
     * 活动列表支持的展示样式
     */
    public static final Set<String> STYLES = Set.of("ADAPTIVE_GRID", "HORIZONTAL_SCROLL", "IMAGE_TEXT_LIST");

    private static final String STYLE_ADAPTIVE_GRID = "ADAPTIVE_GRID";

    private final ActivityRepository activityRepository;

    private final ActivityInteractionGateway interactionGateway;

    private final Clock clock;

    /**
     * 活动列表组件首屏（首页与预览共用；受组件 maxItems 约束）
     *
     * @param component 活动列表组件
     * @return 组件视图（零条目组件，条目读取时生成）
     */
    public ExploreComponentView firstScreen(ExplorePageComponent component) {
        return componentView(component, null, 0, maxItems(component));
    }

    /**
     * 活动列表翻页（页码物理分页，绑定当前发布版本）
     *
     * @param component 活动列表组件
     * @param releaseId 当前发布版本标识
     * @param page      页码（从 0 开始）
     * @param size      页大小（已规范化）
     * @return 翻页视图
     */
    public Map<String, Object> feedPage(ExplorePageComponent component, String releaseId, int page, int size) {
        Map<String, Object> view = pagedView(component, releaseId, page, size);
        return view;
    }

    /**
     * 首屏条数（受控配置 maxItems：缺省 10、上限 20）
     *
     * @param component 组件
     * @return 首屏条数
     */
    public int maxItems(ExplorePageComponent component) {
        Object value = component.getConfig() == null ? null : component.getConfig().get("maxItems");
        if (value == null) {
            return MAX_ITEMS_DEFAULT;
        }
        int parsed;
        try {
            parsed = Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException exception) {
            return MAX_ITEMS_DEFAULT;
        }
        if (parsed <= 0) {
            return MAX_ITEMS_DEFAULT;
        }
        return Math.min(parsed, MAX_ITEMS_MAX);
    }

    /**
     * 组件配置视图（受控 Schema：title/style/columns/maxItems，缺失键按缺省补齐）
     *
     * @param component 组件
     * @return 有序配置
     */
    public Map<String, Object> configOf(ExplorePageComponent component) {
        Map<String, Object> config = new LinkedHashMap<>();
        if (component.getConfig() != null) {
            config.putAll(component.getConfig());
        }
        Object style = config.get("style");
        String normalized = style == null ? STYLE_ADAPTIVE_GRID
                : String.valueOf(style).trim().toUpperCase(java.util.Locale.ROOT);
        if (!STYLES.contains(normalized)) {
            normalized = STYLE_ADAPTIVE_GRID;
        }
        config.put("style", normalized);
        if (STYLE_ADAPTIVE_GRID.equals(normalized)) {
            if (config.get("columns") == null) {
                config.put("columns", 4);
            }
        } else {
            config.remove("columns");
        }
        if (config.get("maxItems") == null) {
            config.put("maxItems", MAX_ITEMS_DEFAULT);
        } else {
            // 历史/异常配置防御性收敛到上限，避免对外契约出现超限值
            config.put("maxItems", maxItems(component));
        }
        return config;
    }

    private ExploreComponentView componentView(ExplorePageComponent component, String releaseId,
                                              int page, int size) {
        Map<String, Object> view = pagedView(component, releaseId, page, size);
        return ExploreComponentView.builder()
                .type(ExploreComponentType.ACTIVITY_FEED.name())
                .componentId(component.getComponentId())
                .sortNo(component.getSortNo())
                .config(configOf(component))
                .items(new ArrayList<>(items(view)))
                .hasMore(Boolean.TRUE.equals(view.get("hasMore")))
                .emitHasMore(true)
                .total((Long) view.get("total"))
                .page((Integer) view.get("page"))
                .size((Integer) view.get("size"))
                .build();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> items(Map<String, Object> view) {
        Object items = view.get("items");
        return items == null ? List.of() : (List<Map<String, Object>>) items;
    }

    /**
     * 页码物理分页视图（首页与翻页共用）
     *
     * @param component 组件
     * @param releaseId 发布版本标识（首页为 null）
     * @param page      页码（从 0 开始）
     * @param size      页大小
     * @return 视图
     */
    private Map<String, Object> pagedView(ExplorePageComponent component, String releaseId,
                                          int page, int size) {
        Instant now = Instant.now(clock);
        long total = activityRepository.countVisible(now);
        long offset = (long) page * size;
        List<ActivityRevision> revisions = total <= 0 || offset >= total
                ? List.of() : activityRepository.findVisiblePage(now, offset, size);
        List<Map<String, Object>> items = itemViews(revisions, now);
        boolean hasMore = offset + items.size() < total;
        Map<String, Object> view = new LinkedHashMap<>();
        if (releaseId != null) {
            view.put("releaseId", releaseId);
        }
        view.put("componentId", component.getComponentId());
        view.put("items", items);
        view.put("total", total);
        view.put("page", page);
        view.put("size", size);
        view.put("hasMore", hasMore);
        return view;
    }

    /**
     * 条目视图（读取时生成，不写入发布版本快照）：一次批量互动计数，禁止 N+1
     *
     * @param revisions 本页活动修订
     * @param now       服务端当前时间
     * @return 条目视图
     */
    private List<Map<String, Object>> itemViews(List<ActivityRevision> revisions, Instant now) {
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
        List<Map<String, Object>> items = new ArrayList<>(revisions.size());
        for (ActivityRevision revision : revisions) {
            List<ActivityImage> revisionImages = images.getOrDefault(revision.getRevisionId(), List.of());
            ActivityPhase phase = ActivityPhase.of(revision.getStartAt(), revision.getEndAt(), now);
            ActivityInteractionCounts count = counts.isAvailable()
                    ? counts.getCounts().get(revision.getActivityId()) : null;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("activityId", revision.getActivityId());
            item.put("title", revision.getTitle());
            item.put("summary", revision.getSummary());
            item.put("cover", imageView(revisionImages.isEmpty() ? null : revisionImages.get(0)));
            item.put("regionText", revision.getRegionText());
            item.put("startAt", iso(revision.getStartAt()));
            item.put("endAt", iso(revision.getEndAt()));
            item.put("phase", phase.name());
            item.put("likeCount", count == null ? null : count.getLikeCount());
            item.put("commentCount", count == null ? null : count.getCommentCount());
            item.put("interactionsUnavailable", count == null);
            item.put("target", activityTarget(revision.getActivityId()));
            items.add(item);
        }
        return items;
    }

    private Map<String, Object> activityTarget(String activityId) {
        return ExploreTarget.builder()
                .type(ExploreTargetType.ACTIVITY)
                .refId(activityId)
                .build()
                .toView();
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

    private String iso(Instant value) {
        return value == null ? null : DateTimeFormatter.ISO_INSTANT.format(value);
    }
}
