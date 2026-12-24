package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.external;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchCommunityResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.comm.api.service.CommunitySearchService;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityGroupItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityGroupPageResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityPostSearchPageResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunitySearchPostItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunitySearchResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunitySearchTopicItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityTopicSearchPageResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommTopicRefResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 社区聚合搜索网关适配测试（MKT-CMS-DSN-CR-011 §25.1.3 / AT-047、AT-048）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("社区聚合搜索网关 - 字段映射、分页与降级")
class CommCommunitySearchGatewayImplTest {

    @Mock
    private CommunitySearchService communitySearchService;

    private CommCommunitySearchGatewayImpl gateway;

    @BeforeEach
    void setUp() {
        gateway = new CommCommunitySearchGatewayImpl(communitySearchService);
    }

    @Test
    @DisplayName("三域字段映射：条目字段沿用 mkt-comm 契约，分页回显请求页码与页大小")
    void 三域映射() {
        when(communitySearchService.search(eq("星舰"), eq("u1"), eq(1), eq(5), eq(0), eq(10), eq(2), eq(3)))
                .thenReturn(CommunitySearchResponse.builder()
                        .posts(CommunityPostSearchPageResponse.builder()
                                .total(6L).page(1).size(5)
                                .items(List.of(CommunitySearchPostItemResponse.builder()
                                        .postId("p1").userId("u2").authorName("作者")
                                        .authorAvatarUrl("https://assets.example/a.png")
                                        .content("正文")
                                        .images(List.of("https://assets.example/i.png", " "))
                                        .topics(List.of("星舰"))
                                        .topicRefs(List.of(
                                                CommTopicRefResponse.builder().topicId("t_02")
                                                        .name("星舰话题").build(),
                                                CommTopicRefResponse.builder().topicId("")
                                                        .name(null).build()))
                                        .groupId("g1").viewCount(10L).likeCount(3L).commentCount(2L)
                                        .createdAt(Instant.parse("2026-12-11T00:00:00Z"))
                                        .build()))
                                .build())
                        .topics(CommunityTopicSearchPageResponse.builder()
                                .total(1L).page(0).size(10)
                                .items(List.of(CommunitySearchTopicItemResponse.builder()
                                        .topicId("t1").name("星舰话题").postCount(9).build()))
                                .build())
                        .groups(CommunityGroupPageResponse.builder()
                                .total(4L).page(2).size(3)
                                .items(List.of(CommunityGroupItemResponse.builder()
                                        .groupId("g1").name("星舰群").groupType("INTEREST")
                                        .avatar("https://assets.example/g.png").description("简介")
                                        .memberCount(12).vehicleSeriesId("vs1").vehicleSeriesName("车系")
                                        .build()))
                                .build())
                        .build());

        ExploreSearchCommunityResult result = gateway.search("星舰", "u1", 1, 5, 0, 10, 2, 3);

        ExploreSearchPage<?> posts = result.getPosts();
        assertEquals(6L, posts.getTotal());
        assertEquals(1, posts.getPage());
        assertEquals(5, posts.getSize());
        assertFalse(posts.isHasMore());
        assertFalse(posts.isUnavailable());
        var post = (net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPostItem) posts.getItems().get(0);
        assertEquals("p1", post.getPostId());
        assertEquals("作者", post.getAuthorName());
        assertEquals(List.of("https://assets.example/i.png"), post.getImages());
        assertEquals(List.of("星舰"), post.getTopics());
        assertEquals(2, post.getTopicRefs().size());
        assertEquals("t_02", post.getTopicRefs().get(0).getTopicId());
        assertEquals("星舰话题", post.getTopicRefs().get(0).getName());
        assertEquals("", post.getTopicRefs().get(1).getTopicId());
        assertNull(post.getTopicRefs().get(1).getName());

        ExploreSearchPage<?> topics = result.getTopics();
        assertEquals(1L, topics.getTotal());
        assertEquals(0, topics.getPage());
        assertEquals(10, topics.getSize());

        ExploreSearchPage<?> groups = result.getGroups();
        assertEquals(4L, groups.getTotal());
        assertEquals(2, groups.getPage());
        assertEquals(3, groups.getSize());
        var group = (net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchGroupItem) groups.getItems().get(0);
        assertEquals("g1", group.getGroupId());
        assertEquals(12, group.getMemberCount());
        assertEquals("车系", group.getVehicleSeriesName());
    }

    @Test
    @DisplayName("topicRefs 上游缺失映射为空列表")
    void 话题引用缺失() {
        when(communitySearchService.search(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(CommunitySearchResponse.builder()
                .posts(CommunityPostSearchPageResponse.builder()
                        .total(1L).page(0).size(10)
                        .items(List.of(CommunitySearchPostItemResponse.builder()
                                .postId("p1").build()))
                        .build())
                .topics(CommunityTopicSearchPageResponse.builder()
                        .total(0L).page(0).size(10).items(List.of()).build())
                .groups(CommunityGroupPageResponse.builder()
                        .total(0L).page(0).size(10).items(List.of()).build())
                .build());

        ExploreSearchCommunityResult result = gateway.search("星舰", null, 0, 10, 0, 10, 0, 10);

        var post = (net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPostItem)
                result.getPosts().getItems().get(0);
        assertTrue(post.getTopicRefs().isEmpty());
    }

    @Test
    @DisplayName("社区降级（fallback 返回 null）→ 网关返回 null，由应用层标记三域不可用")
    void 降级返回null() {
        when(communitySearchService.search(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(null);

        assertNull(gateway.search("星舰", null, 0, 10, 0, 10, 0, 10));
    }

    @Test
    @DisplayName("Feign 直抛异常 → 网关吞掉并返回 null，禁止冒泡")
    void 异常归一() {
        when(communitySearchService.search(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenThrow(new IllegalStateException("community down"));

        assertNull(gateway.search("星舰", null, 0, 10, 0, 10, 0, 10));
    }

    @Test
    @DisplayName("单域结构缺失 → 该域 unavailable，其余域正常")
    void 单域结构缺失() {
        when(communitySearchService.search(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(CommunitySearchResponse.builder()
                .posts(null)
                .topics(CommunityTopicSearchPageResponse.builder()
                        .total(0L).page(0).size(10).items(List.of()).build())
                .groups(CommunityGroupPageResponse.builder()
                        .total(0L).page(0).size(10).items(List.of()).build())
                .build());

        ExploreSearchCommunityResult result = gateway.search("星舰", null, 0, 10, 0, 10, 0, 10);

        assertTrue(result.getPosts().isUnavailable());
        assertFalse(result.getTopics().isUnavailable());
        assertFalse(result.getGroups().isUnavailable());
    }

    @Test
    @DisplayName("脏条目（缺少主键）跳过，不整块失败")
    void 脏条目跳过() {
        when(communitySearchService.search(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(CommunitySearchResponse.builder()
                .posts(CommunityPostSearchPageResponse.builder()
                        .total(2L).page(0).size(10)
                        .items(List.of(
                                CommunitySearchPostItemResponse.builder().postId(" ").build(),
                                CommunitySearchPostItemResponse.builder().postId("p2").build()))
                        .build())
                .topics(CommunityTopicSearchPageResponse.builder()
                        .total(1L).page(0).size(10)
                        .items(List.of(CommunitySearchTopicItemResponse.builder().topicId("").build()))
                        .build())
                .groups(CommunityGroupPageResponse.builder()
                        .total(1L).page(0).size(10)
                        .items(List.of(CommunityGroupItemResponse.builder().groupId(null).build()))
                        .build())
                .build());

        ExploreSearchCommunityResult result = gateway.search("星舰", null, 0, 10, 0, 10, 0, 10);

        assertEquals(1, result.getPosts().getItems().size());
        assertEquals("p2", result.getPosts().getItems().get(0).getPostId());
        assertTrue(result.getTopics().getItems().isEmpty());
        assertTrue(result.getGroups().getItems().isEmpty());
    }
}
