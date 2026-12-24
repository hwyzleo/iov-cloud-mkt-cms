package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.external;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityFeedPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityGroup;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityGroupPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityPost;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunityGateway;
import net.hwyz.iov.cloud.mkt.comm.api.service.CommunityFeedService;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityFeedCursorResponse;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePostLocation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTopicRef;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommPostLocationResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommTopicRefResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityFeedItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityGroupItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityGroupPageResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 社区只读网关实现（mkt-comm Feign 适配）。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.5 / D-022-1：
 * <ul>
 *   <li>只做字段映射与失败归一，不做缓存、不写回、不落库；</li>
 *   <li>任何 {@link RuntimeException}（含 Feign 直抛与 mkt-comm 降级工厂抛出的
 *       {@code IllegalStateException}）统一转成 105016，禁止冒泡成 500；</li>
 *   <li>社区图片仅有 URL：映射为 CMS 图片结构时仅填 {@code url}，其余元数据保持 null，不编造；</li>
 *   <li>缺少 {@code postId} / {@code groupId} 的脏条目跳过并记录 WARN，不整块失败。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommCommunityGatewayImpl implements ExploreCommunityGateway {

    private final CommunityFeedService communityFeedService;

    @Override
    public ExploreCommunityFeedPage fetchFeed(String sort, String cursor, int limit) {
        CommunityFeedCursorResponse response;
        try {
            response = communityFeedService.listFeed(sort, cursor, limit);
        } catch (RuntimeException exception) {
            log.warn("读取社区信息流失败，按不可用降级: sort={}, hasCursor={}, limit={}, cause={}",
                    sort, StringUtils.hasText(cursor), limit, exception.getMessage());
            throw ExploreCommunityGateway.unavailable("社区信息流暂不可用", exception);
        }
        if (response == null || response.getItems() == null) {
            log.warn("社区信息流返回结构不可用，按不可用降级: sort={}, limit={}", sort, limit);
            throw ExploreCommunityGateway.unavailable("社区信息流返回结构不可用", null);
        }
        List<ExploreCommunityPost> items = new ArrayList<>(response.getItems().size());
        for (CommunityFeedItemResponse item : response.getItems()) {
            ExploreCommunityPost post = toPost(item);
            if (post != null) {
                items.add(post);
            }
        }
        String nextCursor = response.isHasMore() ? response.getNextCursor() : null;
        return ExploreCommunityFeedPage.builder()
                .items(items)
                .nextCursor(nextCursor)
                .hasMore(nextCursor != null)
                .build();
    }

    @Override
    public ExploreCommunityGroupPage fetchGroups(String groupType, int page, int size) {
        CommunityGroupPageResponse response;
        try {
            response = communityFeedService.listGroups(groupType, page, size);
        } catch (RuntimeException exception) {
            log.warn("读取社区群组失败，按不可用降级: groupType={}, page={}, size={}, cause={}",
                    groupType, page, size, exception.getMessage());
            throw ExploreCommunityGateway.unavailable("社区群组暂不可用", exception);
        }
        if (response == null || response.getItems() == null) {
            log.warn("社区群组返回结构不可用，按不可用降级: groupType={}, page={}, size={}",
                    groupType, page, size);
            throw ExploreCommunityGateway.unavailable("社区群组返回结构不可用", null);
        }
        List<ExploreCommunityGroup> items = new ArrayList<>(response.getItems().size());
        for (CommunityGroupItemResponse item : response.getItems()) {
            ExploreCommunityGroup group = toGroup(item);
            if (group != null) {
                items.add(group);
            }
        }
        return ExploreCommunityGroupPage.builder()
                .items(items)
                .total(response.getTotal())
                .page(response.getPage())
                .size(response.getSize())
                .build();
    }

    private ExploreCommunityPost toPost(CommunityFeedItemResponse item) {
        if (item == null || !StringUtils.hasText(item.getPostId())) {
            log.warn("社区信息流条目缺少 postId，已跳过");
            return null;
        }
        return ExploreCommunityPost.builder()
                .postId(item.getPostId())
                .userId(item.getUserId())
                .authorName(text(item.getAuthorName()))
                .authorAvatarUrl(text(item.getAuthorAvatarUrl()))
                .content(item.getContent())
                .images(toImages(item.getImages()))
                .topics(item.getTopics() == null ? List.of() : new ArrayList<>(item.getTopics()))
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

    private ExploreCommunityGroup toGroup(CommunityGroupItemResponse item) {
        if (item == null || !StringUtils.hasText(item.getGroupId())) {
            log.warn("社区群组条目缺少 groupId，已跳过");
            return null;
        }
        return ExploreCommunityGroup.builder()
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

    private List<ExploreImage> toImages(List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return List.of();
        }
        List<ExploreImage> images = new ArrayList<>(urls.size());
        for (String url : urls) {
            if (StringUtils.hasText(url)) {
                images.add(ExploreImage.builder().url(url.trim()).build());
            }
        }
        return images;
    }

    private String text(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
