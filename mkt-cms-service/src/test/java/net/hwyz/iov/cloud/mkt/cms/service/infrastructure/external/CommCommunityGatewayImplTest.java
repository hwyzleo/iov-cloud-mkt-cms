package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.external;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityFeedPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityGroupPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityPost;
import net.hwyz.iov.cloud.mkt.comm.api.service.CommunityFeedService;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommTopicRefResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityFeedCursorResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityFeedItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityGroupItemResponse;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.CommunityGroupPageResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 社区只读网关映射与失败归一测试（MKT-CMS-DSN-CR-007 §20.5 / AT-033、AT-035）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("社区网关 - 字段映射/脏数据跳过/失败归一")
class CommCommunityGatewayImplTest {

    @Mock
    private CommunityFeedService communityFeedService;

    @InjectMocks
    private CommCommunityGatewayImpl gateway;

    @Test
    @DisplayName("信息流条目映射：图片仅 url、作者字段透传、groupId 空串保留")
    void 信息流映射() {
        when(communityFeedService.listFeed(eq("latest"), eq(null), eq(10)))
                .thenReturn(CommunityFeedCursorResponse.builder()
                        .items(List.of(CommunityFeedItemResponse.builder()
                                .postId("p_01")
                                .userId("u_01")
                                .authorName("阿耀")
                                .authorAvatarUrl("https://oss/u_01.png")
                                .content("正文")
                                .images(List.of("https://oss/a.png", " ", "https://oss/b.png"))
                                .topics(List.of("车友"))
                                .groupId("")
                                .viewCount(11)
                                .likeCount(5)
                                .commentCount(2)
                                .createdAt(Instant.parse("2026-12-08T01:00:00Z"))
                                .build()))
                        .nextCursor("inner")
                        .hasMore(true)
                        .build());

        ExploreCommunityFeedPage page = gateway.fetchFeed("latest", null, 10);

        assertTrue(page.isHasMore());
        assertEquals("inner", page.getNextCursor());
        ExploreCommunityPost post = page.getItems().get(0);
        assertEquals("p_01", post.getPostId());
        assertEquals("阿耀", post.getAuthorName());
        assertEquals("https://oss/u_01.png", post.getAuthorAvatarUrl());
        assertEquals(2, post.getImages().size());
        assertEquals("https://oss/a.png", post.getImages().get(0).getUrl());
        assertNull(post.getImages().get(0).getWidth());
        assertEquals("", post.getGroupId());
        assertEquals(11, post.getViewCount());
    }

    @Test
    @DisplayName("topicRefs 透传：空串 topicId 与 null name 保留、不过滤不改顺序")
    void 话题引用透传() {
        when(communityFeedService.listFeed(any(), any(), eq(10)))
                .thenReturn(CommunityFeedCursorResponse.builder()
                        .items(List.of(CommunityFeedItemResponse.builder()
                                .postId("p_01")
                                .topicRefs(List.of(
                                        CommTopicRefResponse.builder().topicId("t_02").name("车友").build(),
                                        CommTopicRefResponse.builder().topicId("").name(null).build(),
                                        CommTopicRefResponse.builder().topicId("t_01").name(" 原样 ").build()))
                                .build()))
                        .hasMore(false)
                        .build());

        ExploreCommunityPost post = gateway.fetchFeed("latest", null, 10).getItems().get(0);

        assertEquals(3, post.getTopicRefs().size());
        assertEquals("t_02", post.getTopicRefs().get(0).getTopicId());
        assertEquals("车友", post.getTopicRefs().get(0).getName());
        assertEquals("", post.getTopicRefs().get(1).getTopicId());
        assertNull(post.getTopicRefs().get(1).getName());
        assertEquals("t_01", post.getTopicRefs().get(2).getTopicId());
        assertEquals(" 原样 ", post.getTopicRefs().get(2).getName());
    }

    @Test
    @DisplayName("topicRefs 上游缺失映射为空列表")
    void 话题引用缺失() {
        when(communityFeedService.listFeed(any(), any(), eq(10)))
                .thenReturn(CommunityFeedCursorResponse.builder()
                        .items(List.of(CommunityFeedItemResponse.builder()
                                .postId("p_01")
                                .build()))
                        .hasMore(false)
                        .build());

        ExploreCommunityPost post = gateway.fetchFeed("latest", null, 10).getItems().get(0);

        assertTrue(post.getTopicRefs().isEmpty());
    }

    @Test
    @DisplayName("作者字段缺失保持 null，不回退 userId")
    void 作者缺失不回退() {
        when(communityFeedService.listFeed(any(), any(), eq(10)))
                .thenReturn(CommunityFeedCursorResponse.builder()
                        .items(List.of(CommunityFeedItemResponse.builder()
                                .postId("p_01")
                                .userId("u_01")
                                .build()))
                        .hasMore(false)
                        .build());

        ExploreCommunityPost post = gateway.fetchFeed("latest", null, 10).getItems().get(0);

        assertNull(post.getAuthorName());
        assertNull(post.getAuthorAvatarUrl());
        assertEquals("u_01", post.getUserId());
    }

    @Test
    @DisplayName("缺少 postId 的脏条目跳过，不整块失败")
    void 脏条目跳过() {
        when(communityFeedService.listFeed(any(), any(), eq(10)))
                .thenReturn(CommunityFeedCursorResponse.builder()
                        .items(List.of(CommunityFeedItemResponse.builder().postId(null).build(),
                                CommunityFeedItemResponse.builder().postId("p_02").build()))
                        .hasMore(false)
                        .build());

        ExploreCommunityFeedPage page = gateway.fetchFeed("latest", null, 10);

        assertEquals(1, page.getItems().size());
        assertEquals("p_02", page.getItems().get(0).getPostId());
        assertFalse(page.isHasMore());
        assertNull(page.getNextCursor());
    }

    @Test
    @DisplayName("hasMore=false 时不返回游标")
    void 末页无游标() {
        when(communityFeedService.listFeed(any(), any(), eq(10)))
                .thenReturn(CommunityFeedCursorResponse.builder()
                        .items(List.of())
                        .nextCursor("stale")
                        .hasMore(false)
                        .build());

        ExploreCommunityFeedPage page = gateway.fetchFeed("latest", null, 10);

        assertNull(page.getNextCursor());
        assertFalse(page.isHasMore());
    }

    @Test
    @DisplayName("Feign 异常与降级工厂抛错统一归一为 105016")
    void 失败归一() {
        when(communityFeedService.listFeed(any(), any(), any()))
                .thenThrow(new IllegalStateException("读取社区信息流失败，mkt-comm 未返回可用数据"));

        ExploreException exception = assertThrows(ExploreException.class,
                () -> gateway.fetchFeed("hot", null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, exception.getErrorCode());
    }

    @Test
    @DisplayName("返回结构不可用时归一为 105016，不伪造空列表")
    void 空结构归一() {
        when(communityFeedService.listFeed(any(), any(), any())).thenReturn(null);

        ExploreException exception = assertThrows(ExploreException.class,
                () -> gateway.fetchFeed("latest", null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, exception.getErrorCode());
    }

    @Test
    @DisplayName("群组映射保留 total/page/size 与车系只读引用")
    void 群组映射() {
        when(communityFeedService.listGroups(eq("CAR_FRIEND"), eq(1), eq(10)))
                .thenReturn(CommunityGroupPageResponse.builder()
                        .total(23)
                        .page(1)
                        .size(10)
                        .items(List.of(CommunityGroupItemResponse.builder()
                                .groupId("g_01")
                                .name("车友会")
                                .groupType("CAR_FRIEND")
                                .avatar("https://oss/g.png")
                                .description("简介")
                                .memberCount(120)
                                .vehicleSeriesId("vs_01")
                                .vehicleSeriesName("车系一")
                                .build()))
                        .build());

        ExploreCommunityGroupPage page = gateway.fetchGroups("CAR_FRIEND", 1, 10);

        assertEquals(23, page.getTotal());
        assertEquals(1, page.getPage());
        assertEquals(10, page.getSize());
        assertEquals("vs_01", page.getItems().get(0).getVehicleSeriesId());
        assertEquals("车系一", page.getItems().get(0).getVehicleSeriesName());
    }

    @Test
    @DisplayName("群组服务异常归一为 105016")
    void 群组失败归一() {
        when(communityFeedService.listGroups(any(), any(), any()))
                .thenThrow(new RuntimeException("boom"));

        ExploreException exception = assertThrows(ExploreException.class,
                () -> gateway.fetchGroups(null, 0, 10));
        assertEquals(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, exception.getErrorCode());
    }
}
