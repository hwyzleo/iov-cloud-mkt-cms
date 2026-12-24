package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityCursor;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityFeedPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityGroup;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityGroupPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityPost;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreComponentView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTopicRef;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunityGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreCommunityCursorCodec;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreImageLayout;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ExploreProperties;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 探索页社区动态组件装配服务。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.3 / §20.4 / D-022：社区组件零条目，内容在读取时实时拉取；
 * 首屏与预览在社区不可用时降级为 {@code items=[] + unavailable=true}（HTTP 200），
 * 翻页失败一律 105016，不得以空列表伪造末页。
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExploreCommunityComponentService {

    /**
     * 默认排序：最新
     */
    public static final String SORT_LATEST = "latest";

    /**
     * 排序：热门
     */
    public static final String SORT_HOT = "hot";

    private final ExploreCommunityGateway communityGateway;

    private final ExploreCommunityCursorCodec cursorCodec;

    private final ExploreProperties properties;

    /**
     * 社区组件首屏（首页与预览共用；社区不可用时组件级降级）
     *
     * @param component 社区组件
     * @param releaseId 页面标识（发布版本；预览为草稿标识）
     * @param pageSize  页大小（已规范化）
     * @return 组件视图
     */
    public ExploreComponentView firstScreen(ExplorePageComponent component, String releaseId, int pageSize) {
        ExploreComponentType type = component.getComponentType();
        if (type == ExploreComponentType.COMMUNITY_FEED) {
            try {
                ExploreCommunityFeedPage page = communityGateway.fetchFeed(sort(component), null, pageSize);
                String nextCursor = page.isHasMore() && StringUtils.hasText(page.getNextCursor())
                        ? cursorCodec.encode(releaseId, component.getComponentId(), page.getNextCursor())
                        : null;
                return view(component, feedItems(page.getItems()), nextCursor != null, nextCursor,
                        null, null, null, false);
            } catch (ExploreException exception) {
                return degrade(component, exception, "COMMUNITY_FEED");
            }
        }
        try {
            ExploreCommunityGroupPage page = communityGateway.fetchGroups(groupType(component), 0, pageSize);
            boolean hasMore = hasMoreGroups(page.getTotal(), page.getPage(), page.getSize(),
                    page.getItems().size());
            return view(component, groupItems(page.getItems()), hasMore, null,
                    page.getTotal(), page.getPage(), page.getSize(), false);
        } catch (ExploreException exception) {
            return degrade(component, exception, "COMMUNITY_GROUP");
        }
    }

    /**
     * 社区信息流翻页（游标信封绑定 releaseId + componentId）
     *
     * @param component    社区信息流组件
     * @param releaseId    当前发布版本标识
     * @param cursorToken  CMS 游标信封（首页为空）
     * @param pageSize     页大小（已规范化）
     * @return 翻页视图
     */
    public Map<String, Object> feedPage(ExplorePageComponent component, String releaseId,
                                        String cursorToken, int pageSize) {
        String innerCursor = null;
        if (StringUtils.hasText(cursorToken)) {
            ExploreCommunityCursor cursor = cursorCodec.decode(cursorToken);
            if (!releaseId.equals(cursor.getReleaseId())) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_RELEASE_CHANGED,
                        "游标所属发布版本已变化，请刷新探索页首页");
            }
            if (!component.getComponentId().equals(cursor.getComponentId())) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "游标组件不匹配");
            }
            innerCursor = cursor.getInnerCursor();
        }
        ExploreCommunityFeedPage page = communityGateway.fetchFeed(sort(component), innerCursor, pageSize);
        String nextCursor = page.isHasMore() && StringUtils.hasText(page.getNextCursor())
                ? cursorCodec.encode(releaseId, component.getComponentId(), page.getNextCursor())
                : null;
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("releaseId", releaseId);
        view.put("componentId", component.getComponentId());
        view.put("sort", sort(component));
        view.put("items", feedItems(page.getItems()));
        view.put("hasMore", nextCursor != null);
        if (nextCursor != null) {
            view.put("nextCursor", nextCursor);
        }
        return view;
    }

    /**
     * 社区群组翻页（社区侧 offset 分页）
     *
     * @param component 社区群组组件
     * @param releaseId 当前发布版本标识
     * @param page      页码（从 0 开始）
     * @param size      页大小（已规范化）
     * @return 翻页视图
     */
    public Map<String, Object> groupPage(ExplorePageComponent component, String releaseId,
                                         int page, int size) {
        ExploreCommunityGroupPage result = communityGateway.fetchGroups(groupType(component), page, size);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("releaseId", releaseId);
        view.put("componentId", component.getComponentId());
        view.put("items", groupItems(result.getItems()));
        view.put("total", result.getTotal());
        view.put("page", result.getPage());
        view.put("size", result.getSize());
        view.put("hasMore", hasMoreGroups(result.getTotal(), result.getPage(), result.getSize(),
                result.getItems().size()));
        return view;
    }

    /**
     * 规范化页大小（默认 10、上限 20，独立于社区侧上限 50）
     *
     * @param pageSize 请求页大小
     * @return 规范化页大小
     */
    public int normalizePageSize(Integer pageSize) {
        int defaultValue = properties.getFeedPageSizeDefault();
        int max = properties.getFeedPageSizeMax();
        if (pageSize == null) {
            return defaultValue;
        }
        if (pageSize <= 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "pageSize 必须为正数");
        }
        return Math.min(pageSize, max);
    }

    /**
     * 组件排序（仅社区信息流；缺省 latest）
     *
     * @param component 组件
     * @return latest / hot
     */
    public String sort(ExplorePageComponent component) {
        Object value = component.getConfig() == null ? null : component.getConfig().get("sort");
        String sort = value == null ? SORT_LATEST : String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        return SORT_HOT.equals(sort) ? SORT_HOT : SORT_LATEST;
    }

    /**
     * 群组类型（可空表示不筛选）
     *
     * @param component 组件
     * @return 群组类型
     */
    public String groupType(ExplorePageComponent component) {
        Object value = component.getConfig() == null ? null : component.getConfig().get("groupType");
        return value == null ? null : String.valueOf(value).trim();
    }

    private boolean hasMoreGroups(long total, int page, int size, int current) {
        if (size <= 0) {
            return false;
        }
        return (long) page * size + current < total;
    }

    private ExploreComponentView degrade(ExplorePageComponent component, ExploreException exception,
                                         String type) {
        log.warn("社区组件降级为空列表: type={}, componentId={}, cause={}",
                type, component.getComponentId(), exception.getMessage());
        return view(component, List.of(), false, null, null, null, null, true);
    }

    private ExploreComponentView view(ExplorePageComponent component, List<Map<String, Object>> items,
                                      boolean hasMore, String nextCursor, Long total, Integer page,
                                      Integer size, boolean unavailable) {
        return ExploreComponentView.builder()
                .type(component.getComponentType().name())
                .componentId(component.getComponentId())
                .sortNo(component.getSortNo())
                .config(configOf(component))
                .items(new ArrayList<>(items))
                .hasMore(hasMore)
                .nextCursor(nextCursor)
                .total(total)
                .page(page)
                .size(size)
                .unavailable(unavailable)
                .build();
    }

    /**
     * 组件配置视图（受控 Schema：title/sort/groupType/style/columns）
     *
     * @param component 组件
     * @return 有序配置
     */
    public Map<String, Object> configOf(ExplorePageComponent component) {
        Map<String, Object> config = new LinkedHashMap<>();
        if (component.getConfig() != null) {
            config.putAll(component.getConfig());
        }
        return config;
    }

    private List<Map<String, Object>> feedItems(List<ExploreCommunityPost> posts) {
        List<Map<String, Object>> items = new ArrayList<>(posts.size());
        for (ExploreCommunityPost post : posts) {
            items.add(feedItem(post));
        }
        return items;
    }

    private List<Map<String, Object>> groupItems(List<ExploreCommunityGroup> groups) {
        List<Map<String, Object>> items = new ArrayList<>(groups.size());
        for (ExploreCommunityGroup group : groups) {
            items.add(groupItem(group));
        }
        return items;
    }

    private Map<String, Object> feedItem(ExploreCommunityPost post) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("itemType", "POST");
        view.put("postId", post.getPostId());
        view.put("userId", post.getUserId());
        view.put("authorName", post.getAuthorName());
        view.put("authorAvatarUrl", post.getAuthorAvatarUrl());
        view.put("content", post.getContent());
        List<ExploreImage> images = post.getImages() == null ? List.of() : post.getImages();
        view.put("cover", imageView(images.isEmpty() ? null : images.get(0)));
        view.put("images", images.stream().map(this::imageView).toList());
        view.put("imageCount", images.size());
        view.put("imageLayout", ExploreImageLayout.of(images.size()));
        view.put("topics", post.getTopics() == null ? List.of() : post.getTopics());
        view.put("topicRefs", topicRefsView(post.getTopicRefs()));
        view.put("groupId", post.getGroupId());
        view.put("location", locationView(post.getLocation()));
        view.put("viewCount", post.getViewCount());
        view.put("likeCount", post.getLikeCount());
        view.put("commentCount", post.getCommentCount());
        view.put("createdAt", iso(post.getCreatedAt()));
        view.put("target", postTarget(post.getPostId()));
        return view;
    }

    /**
     * 话题引用视图（MKT-CMS-DSN-CR-012 §26.4/§26.5）：输出 {@code [{topicId, name}]}，
     * 原样透传，空串与 null 保留。
     */
    private List<Map<String, Object>> topicRefsView(List<ExploreTopicRef> topicRefs) {
        if (topicRefs == null || topicRefs.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> views = new ArrayList<>(topicRefs.size());
        for (ExploreTopicRef ref : topicRefs) {
            if (ref == null) {
                views.add(null);
                continue;
            }
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("topicId", ref.getTopicId());
            view.put("name", ref.getName());
            views.add(view);
        }
        return views;
    }

    private Map<String, Object> groupItem(ExploreCommunityGroup group) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("itemType", "GROUP");
        view.put("groupId", group.getGroupId());
        view.put("name", group.getName());
        view.put("groupType", group.getGroupType());
        view.put("avatar", group.getAvatar());
        view.put("description", group.getDescription());
        view.put("memberCount", group.getMemberCount());
        view.put("vehicleSeriesId", group.getVehicleSeriesId());
        view.put("vehicleSeriesName", group.getVehicleSeriesName());
        view.put("target", groupTarget(group.getGroupId()));
        return view;
    }

    private Map<String, Object> postTarget(String postId) {
        return ExploreTarget.builder()
                .type(ExploreTargetType.POST)
                .refId(postId)
                .build()
                .toView();
    }

    private Map<String, Object> groupTarget(String groupId) {
        return ExploreTarget.builder()
                .type(ExploreTargetType.GROUP)
                .refId(groupId)
                .build()
                .toView();
    }

    private Map<String, Object> locationView(net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePostLocation location) {
        if (location == null) {
            return null;
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("poiId", location.getPoiId());
        view.put("name", location.getName());
        view.put("address", location.getAddress());
        view.put("longitude", location.getLongitude());
        view.put("latitude", location.getLatitude());
        view.put("coordType", location.getCoordType());
        return view;
    }

    private Map<String, Object> imageView(ExploreImage image) {
        if (image == null || !StringUtils.hasText(image.getUrl())) {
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
