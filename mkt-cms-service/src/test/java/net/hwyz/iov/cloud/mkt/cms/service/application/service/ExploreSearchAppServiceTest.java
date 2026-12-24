package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchActivityItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchCommunityResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchGroupItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPostItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchTopicItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchUserItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTopicRef;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunitySearchGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreUserSearchGateway;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ExploreProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 探索页聚合搜索应用服务测试（MKT-CMS-DSN-CR-011 §25.1.2～§25.1.5 / AT-047～AT-049）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("探索页聚合搜索 - 参数校验、并行装配与域级降级")
class ExploreSearchAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T02:00:00Z");

    @Mock
    private ExploreCommunitySearchGateway communityGateway;

    @Mock
    private ExploreUserSearchGateway userGateway;

    @Mock
    private ExploreActivitySearchService activitySearchService;

    private ExploreProperties properties;

    private ExecutorService executor;

    private ExploreSearchAppService service;

    @BeforeEach
    void setUp() {
        properties = new ExploreProperties();
        executor = Executors.newFixedThreadPool(3);
        service = new ExploreSearchAppService(communityGateway, userGateway, activitySearchService,
                properties, executor);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    @DisplayName("keyword 空/超长与 page/size 非法返回 105009")
    void 参数校验() {
        assertInvalid(null, null, null);
        assertInvalid("   ", null, null);
        assertInvalid("x".repeat(65), null, null);
        assertInvalid("星舰", -1, null);
        assertInvalid("星舰", null, 0);
        assertInvalid("星舰", null, 51);
    }

    private void assertInvalid(String keyword, Integer postsPage, Integer postsSize) {
        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.search(keyword, postsPage, postsSize, null, null, null, null,
                        null, null, null, null, null));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT.getCode(),
                exception.getErrorCode().getCode());
    }

    @Test
    @DisplayName("五域并行装配：分域独立 items/total/page/size/hasMore，关键词 trim 后下发")
    void 五域聚合与分域分页() {
        when(communityGateway.search(eq("星舰"), isNull(), eq(1), eq(10), eq(0), eq(10), eq(2), eq(5)))
                .thenReturn(ExploreSearchCommunityResult.builder()
                        .posts(pageOf(List.of(post("p1")), 25L, 1, 10))
                        .topics(pageOf(List.of(topic("t1")), 1L, 0, 10))
                        .groups(pageOf(List.of(group("g1")), 3L, 2, 5))
                        .build());
        when(userGateway.search("星舰", 0, 10)).thenReturn(pageOf(List.of(user("u1")), 2L, 0, 10));
        when(activitySearchService.search("星舰", 0, 10)).thenReturn(pageOf(List.of(activity("a1")), 4L, 0, 10));

        Map<String, Object> view = service.search("  星舰 ", 1, 10, 0, 10, 0, 10, 2, 5,
                0, 10, null);

        assertEquals("星舰", view.get("keyword"));
        ExploreSearchPage<?> posts = (ExploreSearchPage<?>) view.get("posts");
        assertEquals(25L, posts.getTotal());
        assertEquals(1, posts.getPage());
        assertEquals(10, posts.getSize());
        assertTrue(posts.isHasMore());
        assertFalse(posts.isUnavailable());
        assertEquals("p1", ((ExploreSearchPostItem) posts.getItems().get(0)).getPostId());
        assertEquals(List.of("t_01"), ((ExploreSearchPostItem) posts.getItems().get(0))
                .getTopicRefs().stream().map(ExploreTopicRef::getTopicId).toList());
        assertEquals(List.of("车友"), ((ExploreSearchPostItem) posts.getItems().get(0))
                .getTopicRefs().stream().map(ExploreTopicRef::getName).toList());

        ExploreSearchPage<?> topics = (ExploreSearchPage<?>) view.get("topics");
        assertEquals(10, topics.getSize());
        assertFalse(topics.isHasMore());

        ExploreSearchPage<?> groups = (ExploreSearchPage<?>) view.get("groups");
        assertEquals(2, groups.getPage());
        assertEquals(5, groups.getSize());

        ExploreSearchPage<?> users = (ExploreSearchPage<?>) view.get("users");
        assertEquals(2L, users.getTotal());
        assertEquals("u1", ((ExploreSearchUserItem) users.getItems().get(0)).getUserId());

        ExploreSearchPage<?> activities = (ExploreSearchPage<?>) view.get("activities");
        assertEquals(4L, activities.getTotal());
        assertEquals("a1", ((ExploreSearchActivityItem) activities.getItems().get(0)).getActivityId());

        verify(userGateway).search("星舰", 0, 10);
    }

    @Test
    @DisplayName("登录态 viewer 透传给社区帖子域（仅用于拉黑排除）")
    void viewer透传() {
        when(communityGateway.search(eq("星舰"), eq("10086"), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt()))
                .thenReturn(ExploreSearchCommunityResult.builder()
                        .posts(pageOf(List.of(), 0L, 0, 10))
                        .topics(pageOf(List.of(), 0L, 0, 10))
                        .groups(pageOf(List.of(), 0L, 0, 10))
                        .build());
        when(userGateway.search(anyString(), anyInt(), anyInt())).thenReturn(pageOf(List.of(), 0L, 0, 10));
        when(activitySearchService.search(anyString(), anyInt(), anyInt()))
                .thenReturn(pageOf(List.of(), 0L, 0, 10));

        service.search("星舰", null, null, null, null, null, null, null, null, null, null, "10086");

        verify(communityGateway).search("星舰", "10086", 0, 10, 0, 10, 0, 10);
    }

    @Test
    @DisplayName("社区不可用：帖子/话题/群组三域 unavailable=true，其余域正常，整体不抛错")
    void 社区三域降级() {
        when(communityGateway.search(anyString(), isNull(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(null);
        when(userGateway.search(anyString(), anyInt(), anyInt())).thenReturn(pageOf(List.of(user("u1")), 1L, 0, 10));
        when(activitySearchService.search(anyString(), anyInt(), anyInt()))
                .thenReturn(pageOf(List.of(activity("a1")), 1L, 0, 10));

        Map<String, Object> view = service.search("星舰", 0, 10, null, null, null, null, null, null, null, null, null);

        assertUnavailable(view, "posts");
        assertUnavailable(view, "topics");
        assertUnavailable(view, "groups");
        assertFalse(((ExploreSearchPage<?>) view.get("users")).isUnavailable());
        assertFalse(((ExploreSearchPage<?>) view.get("activities")).isUnavailable());
    }

    @Test
    @DisplayName("用户域返回 null：仅用户域 unavailable，社区与活动域不受影响")
    void 用户域降级() {
        when(communityGateway.search(anyString(), isNull(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(ExploreSearchCommunityResult.builder()
                .posts(pageOf(List.of(post("p1")), 1L, 0, 10))
                .topics(pageOf(List.of(), 0L, 0, 10))
                .groups(pageOf(List.of(), 0L, 0, 10))
                .build());
        when(userGateway.search(anyString(), anyInt(), anyInt())).thenReturn(null);
        when(activitySearchService.search(anyString(), anyInt(), anyInt()))
                .thenReturn(pageOf(List.of(), 0L, 0, 10));

        Map<String, Object> view = service.search("星舰", null, null, null, null, null, null, null, null, null, null, null);

        assertFalse(((ExploreSearchPage<?>) view.get("posts")).isUnavailable());
        assertUnavailable(view, "users");
        assertFalse(((ExploreSearchPage<?>) view.get("activities")).isUnavailable());
    }

    @Test
    @DisplayName("社区单域结构缺失：仅该域 unavailable，其余社区域正常")
    void 社区单域结构缺失() {
        when(communityGateway.search(anyString(), isNull(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(ExploreSearchCommunityResult.builder()
                .posts(null)
                .topics(pageOf(List.of(topic("t1")), 1L, 0, 10))
                .groups(pageOf(List.of(group("g1")), 1L, 0, 10))
                .build());
        when(userGateway.search(anyString(), anyInt(), anyInt())).thenReturn(pageOf(List.of(), 0L, 0, 10));
        when(activitySearchService.search(anyString(), anyInt(), anyInt()))
                .thenReturn(pageOf(List.of(), 0L, 0, 10));

        Map<String, Object> view = service.search("星舰", null, null, null, null, null, null, null, null, null, null, null);

        assertUnavailable(view, "posts");
        assertFalse(((ExploreSearchPage<?>) view.get("topics")).isUnavailable());
        assertFalse(((ExploreSearchPage<?>) view.get("groups")).isUnavailable());
    }

    @Test
    @DisplayName("域调用抛异常：unavailable=true 且整体不失败（禁止冒泡 500）")
    void 异常降级() {
        when(communityGateway.search(anyString(), isNull(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenThrow(new IllegalStateException("community down"));
        when(userGateway.search(anyString(), anyInt(), anyInt())).thenThrow(new IllegalStateException("ciam down"));
        when(activitySearchService.search(anyString(), anyInt(), anyInt()))
                .thenReturn(pageOf(List.of(activity("a1")), 1L, 0, 10));

        Map<String, Object> view = service.search("星舰", null, null, null, null, null, null, null, null, null, null, null);

        assertUnavailable(view, "posts");
        assertUnavailable(view, "users");
        assertFalse(((ExploreSearchPage<?>) view.get("activities")).isUnavailable());
    }

    @Test
    @DisplayName("域超时：超过 domain-timeout-ms 按该域不可用降级")
    void 超时降级() {
        properties.getSearch().setDomainTimeoutMs(80);
        when(communityGateway.search(anyString(), isNull(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenAnswer(invocation -> {
            Thread.sleep(600);
            return ExploreSearchCommunityResult.builder()
                    .posts(pageOf(List.of(), 0L, 0, 10))
                    .topics(pageOf(List.of(), 0L, 0, 10))
                    .groups(pageOf(List.of(), 0L, 0, 10))
                    .build();
        });
        when(userGateway.search(anyString(), anyInt(), anyInt())).thenReturn(pageOf(List.of(), 0L, 0, 10));
        when(activitySearchService.search(anyString(), anyInt(), anyInt()))
                .thenReturn(pageOf(List.of(), 0L, 0, 10));

        long startedAt = System.currentTimeMillis();
        Map<String, Object> view = service.search("星舰", null, null, null, null, null, null, null, null, null, null, null);
        long elapsed = System.currentTimeMillis() - startedAt;

        assertUnavailable(view, "posts");
        assertTrue(elapsed < 600, "超时降级不得等待慢域完成: elapsed=" + elapsed);
    }

    @Test
    @DisplayName("真无结果与不可用区分：total=0 且 unavailable=false")
    void 空结果非不可用() {
        when(communityGateway.search(anyString(), isNull(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(ExploreSearchCommunityResult.builder()
                .posts(pageOf(List.of(), 0L, 0, 10))
                .topics(pageOf(List.of(), 0L, 0, 10))
                .groups(pageOf(List.of(), 0L, 0, 10))
                .build());
        when(userGateway.search(anyString(), anyInt(), anyInt())).thenReturn(pageOf(List.of(), 0L, 0, 10));
        when(activitySearchService.search(anyString(), anyInt(), anyInt()))
                .thenReturn(pageOf(List.of(), 0L, 0, 10));

        Map<String, Object> view = service.search("星舰", null, null, null, null, null, null, null, null, null, null, null);

        for (String domain : List.of("posts", "users", "topics", "groups", "activities")) {
            ExploreSearchPage<?> page = (ExploreSearchPage<?>) view.get(domain);
            assertEquals(0L, page.getTotal());
            assertTrue(page.getItems().isEmpty());
            assertFalse(page.isHasMore());
            assertFalse(page.isUnavailable(), domain + " 不得以空列表伪装不可用");
        }
    }

    @Test
    @DisplayName("缺省分页：page=0、size=10")
    void 缺省分页() {
        when(communityGateway.search(anyString(), isNull(), eq(0), eq(10), eq(0), eq(10), eq(0), eq(10)))
                .thenReturn(ExploreSearchCommunityResult.builder()
                        .posts(pageOf(List.of(), 0L, 0, 10))
                        .topics(pageOf(List.of(), 0L, 0, 10))
                        .groups(pageOf(List.of(), 0L, 0, 10))
                        .build());
        when(userGateway.search(anyString(), eq(0), eq(10))).thenReturn(pageOf(List.of(), 0L, 0, 10));
        when(activitySearchService.search(anyString(), eq(0), eq(10)))
                .thenReturn(pageOf(List.of(), 0L, 0, 10));

        service.search("星舰", null, null, null, null, null, null, null, null, null, null, null);

        verify(activitySearchService).search("星舰", 0, 10);
    }

    @SuppressWarnings("unchecked")
    private void assertUnavailable(Map<String, Object> view, String domain) {
        ExploreSearchPage<Object> page = (ExploreSearchPage<Object>) view.get(domain);
        assertTrue(page.isUnavailable(), domain + " 应标记 unavailable");
        assertTrue(page.getItems().isEmpty());
        assertEquals(0L, page.getTotal());
        assertFalse(page.isHasMore());
    }

    private <T> ExploreSearchPage<T> pageOf(List<T> items, long total, int page, int size) {
        return ExploreSearchPage.of(items, total, page, size);
    }

    private ExploreSearchPostItem post(String postId) {
        return ExploreSearchPostItem.builder().postId(postId).content("c").images(List.of())
                .topics(List.of()).topicRefs(List.of(ExploreTopicRef.builder().topicId("t_01").name("车友").build()))
                .groupId("").viewCount(1L).likeCount(1L).commentCount(1L)
                .createdAt(NOW).build();
    }

    private ExploreSearchTopicItem topic(String topicId) {
        return ExploreSearchTopicItem.builder().topicId(topicId).name("t").postCount(1).build();
    }

    private ExploreSearchGroupItem group(String groupId) {
        return ExploreSearchGroupItem.builder().groupId(groupId).name("g").build();
    }

    private ExploreSearchUserItem user(String userId) {
        return ExploreSearchUserItem.builder().userId(userId).nickname("n").build();
    }

    private ExploreSearchActivityItem activity(String activityId) {
        return ExploreSearchActivityItem.builder().activityId(activityId).title("a")
                .phase("UPCOMING").likeCount(0L).commentCount(0L).interactionsUnavailable(false)
                .build();
    }
}
