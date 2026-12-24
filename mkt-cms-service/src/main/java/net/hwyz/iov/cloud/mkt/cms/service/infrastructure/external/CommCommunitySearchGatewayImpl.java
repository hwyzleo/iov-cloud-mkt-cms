package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.external;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchCommunityResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchGroupItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePostLocation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTopicRef;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPostItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchTopicItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunitySearchGateway;
import net.hwyz.iov.cloud.mkt.comm.api.service.CommunitySearchService;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityGroupItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityGroupPageResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityPostSearchPageResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommPostLocationResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommTopicRefResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunitySearchPostItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunitySearchResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunitySearchTopicItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityTopicSearchPageResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 社区聚合搜索网关实现（mkt-comm {@link CommunitySearchService} Feign 适配）。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.3 / D-031-2：
 * <ul>
 *   <li>只做字段映射与失败归一，不缓存、不落库、不写回；</li>
 *   <li>{@code CommunitySearchServiceFallbackFactory} 以降级返回 {@code null} 表达不可用，
 *       与 Feign 直抛异常一并归一为 {@code null}，禁止冒泡成 500；</li>
 *   <li>缺少 {@code postId} / {@code topicId} / {@code groupId} 的脏条目跳过并 WARN，不整块失败；</li>
 *   <li>帖子的 {@code images} / {@code topics} 沿用上游契约（仅 URL / 名称），不编造图片元数据。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommCommunitySearchGatewayImpl implements ExploreCommunitySearchGateway {

    private final CommunitySearchService communitySearchService;

    @Override
    public ExploreSearchCommunityResult search(String keyword, String viewer,
                                               int postsPage, int postsSize,
                                               int topicsPage, int topicsSize,
                                               int groupsPage, int groupsSize) {
        CommunitySearchResponse response;
        try {
            response = communitySearchService.search(keyword, viewer,
                    postsPage, postsSize, topicsPage, topicsSize, groupsPage, groupsSize);
        } catch (RuntimeException exception) {
            // 关键词属用户输入，日志不回显原文（O-028）
            log.warn("社区聚合搜索失败，按不可用降级: hasViewer={}, postsPage={}, postsSize={}, cause={}",
                    viewer != null, postsPage, postsSize, exception.getMessage());
            return null;
        }
        if (response == null) {
            log.warn("社区聚合搜索返回不可用（降级），按三域不可用处理: postsPage={}, postsSize={}",
                    postsPage, postsSize);
            return null;
        }
        return ExploreSearchCommunityResult.builder()
                .posts(posts(response.getPosts(), postsPage, postsSize))
                .topics(topics(response.getTopics(), topicsPage, topicsSize))
                .groups(groups(response.getGroups(), groupsPage, groupsSize))
                .build();
    }

    private ExploreSearchPage<ExploreSearchPostItem> posts(CommunityPostSearchPageResponse source,
                                                           int page, int size) {
        if (source == null) {
            log.warn("社区聚合搜索帖子域结构缺失，按不可用处理: page={}, size={}", page, size);
            return ExploreSearchPage.unavailable(page, size);
        }
        List<ExploreSearchPostItem> items = new ArrayList<>();
        if (source.getItems() != null) {
            for (CommunitySearchPostItemResponse item : source.getItems()) {
                ExploreSearchPostItem mapped = toPost(item);
                if (mapped != null) {
                    items.add(mapped);
                }
            }
        }
        return ExploreSearchPage.of(items, source.getTotal(), page, size);
    }

    private ExploreSearchPage<ExploreSearchTopicItem> topics(CommunityTopicSearchPageResponse source,
                                                             int page, int size) {
        if (source == null) {
            log.warn("社区聚合搜索话题域结构缺失，按不可用处理: page={}, size={}", page, size);
            return ExploreSearchPage.unavailable(page, size);
        }
        List<ExploreSearchTopicItem> items = new ArrayList<>();
        if (source.getItems() != null) {
            for (CommunitySearchTopicItemResponse item : source.getItems()) {
                ExploreSearchTopicItem mapped = toTopic(item);
                if (mapped != null) {
                    items.add(mapped);
                }
            }
        }
        return ExploreSearchPage.of(items, source.getTotal(), page, size);
    }

    private ExploreSearchPage<ExploreSearchGroupItem> groups(CommunityGroupPageResponse source,
                                                             int page, int size) {
        if (source == null) {
            log.warn("社区聚合搜索群组域结构缺失，按不可用处理: page={}, size={}", page, size);
            return ExploreSearchPage.unavailable(page, size);
        }
        List<ExploreSearchGroupItem> items = new ArrayList<>();
        if (source.getItems() != null) {
            for (CommunityGroupItemResponse item : source.getItems()) {
                ExploreSearchGroupItem mapped = toGroup(item);
                if (mapped != null) {
                    items.add(mapped);
                }
            }
        }
        return ExploreSearchPage.of(items, source.getTotal(), page, size);
    }

    private ExploreSearchPostItem toPost(CommunitySearchPostItemResponse item) {
        if (item == null || !StringUtils.hasText(item.getPostId())) {
            log.warn("社区聚合搜索帖子条目缺少 postId，已跳过");
            return null;
        }
        return ExploreSearchPostItem.builder()
                .postId(item.getPostId())
                .userId(item.getUserId())
                .authorName(text(item.getAuthorName()))
                .authorAvatarUrl(text(item.getAuthorAvatarUrl()))
                .content(item.getContent())
                .images(texts(item.getImages()))
                .topics(texts(item.getTopics()))
                .topicRefs(toTopicRefs(item.getTopicRefs()))
                .groupId(item.getGroupId() == null ? "" : item.getGroupId())
                .location(toLocation(item.getLocation()))
                .viewCount(item.getViewCount())
                .likeCount(item.getLikeCount())
                .commentCount(item.getCommentCount())
                .createdAt(item.getCreatedAt())
                .build();
    }

    /**
     * 话题引用映射（MKT-CMS-DSN-CR-012 §26.3/§26.5）：原样透传，
     * {@code topicId} 空串与 {@code name=null} 保留，不过滤、不编造、不改顺序。
     */
    private List<ExploreTopicRef> toTopicRefs(List<CommTopicRefResponse> topicRefs) {
        if (topicRefs == null || topicRefs.isEmpty()) {
            return List.of();
        }
        List<ExploreTopicRef> refs = new ArrayList<>(topicRefs.size());
        for (CommTopicRefResponse ref : topicRefs) {
            refs.add(ref == null ? null : ExploreTopicRef.builder()
                    .topicId(ref.getTopicId())
                    .name(ref.getName())
                    .build());
        }
        return refs;
    }

    private ExplorePostLocation toLocation(CommPostLocationResponse location) {
        if (location == null) {
            return null;
        }
        return ExplorePostLocation.builder()
                .poiId(location.getPoiId())
                .name(location.getName())
                .address(location.getAddress())
                .longitude(location.getLongitude())
                .latitude(location.getLatitude())
                .coordType(location.getCoordType())
                .build();
    }

    private ExploreSearchTopicItem toTopic(CommunitySearchTopicItemResponse item) {
        if (item == null || !StringUtils.hasText(item.getTopicId())) {
            log.warn("社区聚合搜索话题条目缺少 topicId，已跳过");
            return null;
        }
        return ExploreSearchTopicItem.builder()
                .topicId(item.getTopicId())
                .name(item.getName())
                .postCount(item.getPostCount())
                .build();
    }

    private ExploreSearchGroupItem toGroup(CommunityGroupItemResponse item) {
        if (item == null || !StringUtils.hasText(item.getGroupId())) {
            log.warn("社区聚合搜索群组条目缺少 groupId，已跳过");
            return null;
        }
        return ExploreSearchGroupItem.builder()
                .groupId(item.getGroupId())
                .name(item.getName())
                .groupType(item.getGroupType())
                .avatar(item.getAvatar())
                .description(item.getDescription())
                .memberCount(item.getMemberCount())
                .vehicleSeriesId(item.getVehicleSeriesId())
                .vehicleSeriesName(item.getVehicleSeriesName())
                .build();
    }

    private List<String> texts(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>(values.size());
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                result.add(value.trim());
            }
        }
        return result;
    }

    private String text(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
