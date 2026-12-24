package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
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
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTopicRef;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunityGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreCommunityCursorCodec;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ExploreProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 社区动态组件装配测试（MKT-CMS-DSN-CR-007 §20.3 / §20.4 / AT-033、AT-034、AT-035）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("社区组件 - 首屏装配/游标信封/降级/页大小")
class ExploreCommunityComponentServiceTest {

    private static final String RELEASE_ID = "er_01";

    @Mock
    private ExploreCommunityGateway gateway;

    private ExploreCommunityComponentService service;

    @BeforeEach
    void setUp() {
        ExploreProperties properties = new ExploreProperties();
        service = new ExploreCommunityComponentService(gateway, new ExploreCommunityCursorCodec(),
                properties);
    }

    @Test
    @DisplayName("信息流首屏装配：条目为 POST、目标类型 POST、图片仅 url、作者字段透传")
    void 信息流首屏() {
        when(gateway.fetchFeed(eq("latest"), eq(null), eq(10))).thenReturn(feedPage(
                List.of(post("p_01", "阿耀", "https://oss/u_01.png")), "inner", true));

        ExploreComponentView view = service.firstScreen(feedComponent(Map.of("sort", "latest")),
                RELEASE_ID, 10);

        assertEquals("COMMUNITY_FEED", view.getType());
        assertFalse(view.isUnavailable());
        assertTrue(view.isHasMore());
        Map<String, Object> item = view.getItems().get(0);
        assertEquals("POST", item.get("itemType"));
        assertEquals("p_01", item.get("postId"));
        assertEquals("阿耀", item.get("authorName"));
        assertEquals(2, item.get("imageCount"));
        assertEquals("TWO_COLUMNS", item.get("imageLayout"));
        assertEquals("https://oss/a.png", ((Map<?, ?>) item.get("cover")).get("url"));
        assertEquals("POST", ((Map<?, ?>) item.get("target")).get("type"));
        assertEquals("p_01", ((Map<?, ?>) item.get("target")).get("postId"));
        assertEquals(List.of(Map.of("topicId", "t_01", "name", "车友")), item.get("topicRefs"));
        ExploreCommunityCursor cursor = new ExploreCommunityCursorCodec()
                .decode(view.getNextCursor());
        assertEquals(RELEASE_ID, cursor.getReleaseId());
        assertEquals("ecp_feed", cursor.getComponentId());
        assertEquals("inner", cursor.getInnerCursor());
    }

    @Test
    @DisplayName("topicRefs 原样透传：空串 topicId 与 null name 保留")
    void 话题引用透传边界() {
        ExploreCommunityPost post = post("p_01", "阿耀", null).toBuilder()
                .topicRefs(List.of(
                        ExploreTopicRef.builder().topicId("t_02").name("车友").build(),
                        ExploreTopicRef.builder().topicId("").name(null).build()))
                .build();
        when(gateway.fetchFeed(any(), any(), anyInt()))
                .thenReturn(feedPage(List.of(post), null, false));

        ExploreComponentView view = service.firstScreen(feedComponent(Map.of()), RELEASE_ID, 10);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> topicRefs =
                (List<Map<String, Object>>) view.getItems().get(0).get("topicRefs");
        assertEquals(2, topicRefs.size());
        assertEquals("t_02", topicRefs.get(0).get("topicId"));
        assertEquals("车友", topicRefs.get(0).get("name"));
        assertEquals("", topicRefs.get(1).get("topicId"));
        assertTrue(topicRefs.get(1).containsKey("name"));
        assertNull(topicRefs.get(1).get("name"));
    }

    @Test
    @DisplayName("信息流首屏社区不可用时降级为空列表并标记 unavailable，配置保留")
    void 信息流降级() {
        when(gateway.fetchFeed(any(), any(), anyInt()))
                .thenThrow(new ExploreException(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, "down"));

        ExploreComponentView view = service.firstScreen(
                feedComponent(Map.of("sort", "hot", "title", "社区热帖")), RELEASE_ID, 10);

        assertTrue(view.isUnavailable());
        assertEquals(List.of(), view.getItems());
        assertFalse(view.isHasMore());
        assertNull(view.getNextCursor());
        assertEquals("hot", view.getConfig().get("sort"));
        assertEquals("社区热帖", view.getConfig().get("title"));
    }

    @Test
    @DisplayName("群组首屏返回 total/page/size 与 GROUP 目标")
    void 群组首屏() {
        when(gateway.fetchGroups(eq("CAR_FRIEND"), eq(0), eq(10))).thenReturn(
                ExploreCommunityGroupPage.builder()
                        .items(groups(10))
                        .total(23)
                        .page(0)
                        .size(10)
                        .build());

        ExploreComponentView view = service.firstScreen(
                groupComponent(Map.of("groupType", "CAR_FRIEND")), RELEASE_ID, 10);

        assertEquals(23L, view.getTotal());
        assertEquals(0, view.getPage());
        assertEquals(10, view.getSize());
        assertTrue(view.isHasMore());
        Map<String, Object> item = view.getItems().get(0);
        assertEquals("GROUP", item.get("itemType"));
        assertEquals("GROUP", ((Map<?, ?>) item.get("target")).get("type"));
        assertEquals("g_0", ((Map<?, ?>) item.get("target")).get("groupId"));
    }

    @Test
    @DisplayName("群组翻页末页 hasMore=false")
    void 群组末页() {
        when(gateway.fetchGroups(any(), eq(2), eq(10))).thenReturn(ExploreCommunityGroupPage.builder()
                .items(groups(3))
                .total(23)
                .page(2)
                .size(10)
                .build());

        Map<String, Object> page = service.groupPage(groupComponent(Map.of()), RELEASE_ID, 2, 10);

        assertEquals(Boolean.FALSE, page.get("hasMore"));
        assertEquals(23L, page.get("total"));
        assertEquals(2, page.get("page"));
    }

    @Test
    @DisplayName("信息流翻页：游标跨组件 105009、跨发布版本 105017、畸形 105009")
    void 信息流翻页游标校验() {
        ExploreCommunityCursorCodec codec = new ExploreCommunityCursorCodec();
        ExplorePageComponent component = feedComponent(Map.of());

        ExploreException wrongComponent = assertThrows(ExploreException.class,
                () -> service.feedPage(component, RELEASE_ID,
                        codec.encode(RELEASE_ID, "ecp_other", "inner"), 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, wrongComponent.getErrorCode());

        ExploreException wrongRelease = assertThrows(ExploreException.class,
                () -> service.feedPage(component, RELEASE_ID,
                        codec.encode("er_old", "ecp_feed", "inner"), 10));
        assertEquals(ExploreErrorCode.EXPLORE_RELEASE_CHANGED, wrongRelease.getErrorCode());

        ExploreException malformed = assertThrows(ExploreException.class,
                () -> service.feedPage(component, RELEASE_ID, "not-a-cursor", 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, malformed.getErrorCode());

        verify(gateway, never()).fetchFeed(any(), any(), anyInt());
    }

    @Test
    @DisplayName("信息流翻页透传内层游标并重新封装 nextCursor")
    void 信息流翻页透传() {
        ExploreCommunityCursorCodec codec = new ExploreCommunityCursorCodec();
        String token = codec.encode(RELEASE_ID, "ecp_feed", "inner-token");
        when(gateway.fetchFeed(eq("latest"), eq("inner-token"), eq(10)))
                .thenReturn(feedPage(List.of(post("p_01", null, null)), "next-inner", true));

        Map<String, Object> page = service.feedPage(feedComponent(Map.of()), RELEASE_ID, token, 10);

        assertEquals(RELEASE_ID, page.get("releaseId"));
        assertEquals("latest", page.get("sort"));
        assertEquals(Boolean.TRUE, page.get("hasMore"));
        ExploreCommunityCursor next = codec.decode(String.valueOf(page.get("nextCursor")));
        assertEquals("next-inner", next.getInnerCursor());
    }

    @Test
    @DisplayName("翻页失败抛 105016，不以空列表伪造末页")
    void 翻页失败不透支末页() {
        when(gateway.fetchFeed(any(), any(), anyInt()))
                .thenThrow(new ExploreException(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, "down"));

        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.feedPage(feedComponent(Map.of()), RELEASE_ID, null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, exception.getErrorCode());
    }

    @Test
    @DisplayName("页大小缺省 10、上限收敛 20、非法值 105009")
    void 页大小规范化() {
        assertEquals(10, service.normalizePageSize(null));
        assertEquals(20, service.normalizePageSize(50));
        assertEquals(5, service.normalizePageSize(5));
        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.normalizePageSize(0));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("排序与群组类型取自受控配置，缺省 latest/不筛选")
    void 配置读取() {
        assertEquals("latest", service.sort(feedComponent(Map.of())));
        assertEquals("hot", service.sort(feedComponent(Map.of("sort", "hot"))));
        assertNull(service.groupType(groupComponent(Map.of())));
        assertEquals("INTEREST", service.groupType(groupComponent(Map.of("groupType", "INTEREST"))));
    }

    @Test
    @DisplayName("作者字段缺失时为 null，不伪造")
    void 作者缺失() {
        when(gateway.fetchFeed(any(), any(), anyInt()))
                .thenReturn(feedPage(List.of(post("p_01", null, null)), null, false));

        ExploreComponentView view = service.firstScreen(feedComponent(Map.of()), RELEASE_ID, 10);

        assertNull(view.getItems().get(0).get("authorName"));
        assertNull(view.getItems().get(0).get("authorAvatarUrl"));
        assertNotNull(view.getItems().get(0).get("userId"));
    }

    private ExploreCommunityFeedPage feedPage(List<ExploreCommunityPost> posts, String nextCursor,
                                               boolean hasMore) {
        return ExploreCommunityFeedPage.builder()
                .items(posts)
                .nextCursor(nextCursor)
                .hasMore(hasMore)
                .build();
    }

    private ExploreCommunityPost post(String postId, String authorName, String avatar) {
        return ExploreCommunityPost.builder()
                .postId(postId)
                .userId("u_01")
                .authorName(authorName)
                .authorAvatarUrl(avatar)
                .content("正文")
                .images(List.of(ExploreImage.builder().url("https://oss/a.png").build(),
                        ExploreImage.builder().url("https://oss/b.png").build()))
                .topics(List.of("车友"))
                .topicRefs(List.of(ExploreTopicRef.builder().topicId("t_01").name("车友").build()))
                .groupId("")
                .viewCount(1)
                .likeCount(2)
                .commentCount(3)
                .createdAt(Instant.parse("2026-12-08T01:00:00Z"))
                .build();
    }

    private List<ExploreCommunityGroup> groups(int count) {
        List<ExploreCommunityGroup> groups = new java.util.ArrayList<>();
        for (int index = 0; index < count; index++) {
            groups.add(ExploreCommunityGroup.builder()
                    .groupId("g_" + index)
                    .name("群组" + index)
                    .groupType("CAR_FRIEND")
                    .avatar("https://oss/g.png")
                    .memberCount(10)
                    .build());
        }
        return groups;
    }

    private ExplorePageComponent feedComponent(Map<String, Object> config) {
        return ExplorePageComponent.builder()
                .componentId("ecp_feed")
                .pageId(RELEASE_ID)
                .componentType(ExploreComponentType.COMMUNITY_FEED)
                .sortNo(40)
                .config(config)
                .build();
    }

    private ExplorePageComponent groupComponent(Map<String, Object> config) {
        return ExplorePageComponent.builder()
                .componentId("ecp_group")
                .pageId(RELEASE_ID)
                .componentType(ExploreComponentType.COMMUNITY_GROUP)
                .sortNo(50)
                .config(config)
                .build();
    }
}
