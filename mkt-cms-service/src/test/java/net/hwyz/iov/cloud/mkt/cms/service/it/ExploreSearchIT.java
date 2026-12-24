package net.hwyz.iov.cloud.mkt.cms.service.it;

import net.hwyz.iov.cloud.edd.oss.api.service.ImageService;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusLanguageDriverAutoConfiguration;
import com.github.pagehelper.autoconfigure.PageHelperAutoConfiguration;
import net.hwyz.iov.cloud.framework.mysql.config.MyBatisMetaObjectHandler;
import net.hwyz.iov.cloud.framework.mysql.config.MyBatisPlusConfig;
import net.hwyz.iov.cloud.mkt.cms.service.CmsApplication;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ActivityView;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreSearchAppService;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchActivityItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchCommunityResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchGroupItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPostItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchTopicItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchUserItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTopicRef;
import net.hwyz.iov.cloud.mkt.cms.service.support.JsonTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ActivityInteractionGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunitySearchGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreUserSearchGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 探索页聚合搜索真实 MySQL 集成测试（MKT-CMS-DSN-CR-011 / AT-047、AT-050）。
 * <p>
 * 执行方式（需要本地或 CI MySQL）：
 * <pre>
 * mvn test -Dit.mysql.password=&lt;password&gt; [-Dit.mysql.username=root] \
 *          [-Dit.mysql.host=127.0.0.1] [-Dit.mysql.db=db_cms_search_it]
 * </pre>
 * 未提供密码时显式跳过（不伪造通过）。社区与用户域以 mock gateway 隔离，真实联调另记。
 *
 * @author hwyz_leo
 */
@EnabledIfSystemProperty(named = "it.mysql.password", matches = ".+")
@SpringBootTest(classes = ExploreSearchIT.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.cloud.nacos.config.enabled=false",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.datasource.url=jdbc:mysql://${it.mysql.host:127.0.0.1}:3306/${it.mysql.db:db_cms_search_it}"
                        + "?useUnicode=true&characterEncoding=utf8&allowMultiQueries=true"
                        + "&allowPublicKeyRetrieval=true&useSSL=false&connectionTimeZone=UTC"
                        + "&forceConnectionTimeZoneToSession=true&preserveInstants=true&createDatabaseIfNotExist=true",
                "spring.datasource.username=${it.mysql.username:root}",
                "spring.datasource.password=${it.mysql.password:}",
                "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
                "spring.flyway.enabled=true",
                "spring.flyway.locations=classpath:db/migration",
                "spring.flyway.baseline-on-migrate=true",
                "spring.flyway.baseline-version=0",
                "spring.flyway.validate-on-migrate=true",
                "iov.web.jackson.zone-id=UTC",
                "iov.mysql.mapper-validation.mode=fail",
                "mybatis-plus.mapper-locations=classpath*:mappers/*.xml",
                "cms.explore.scheduler-enabled=false",
                "cms.explore.search.domain-timeout-ms=2000",
                "cms.explore.allowed-asset-hosts=assets.example",
                "cms.explore.allowed-h5-origins=https://h5.example",
                "cms.explore.native-route-codes=articleDetail",
                "cms.explore.native-param-keys=id"
        })
class ExploreSearchIT {

    private static final String OPERATOR = "tester";

    private static final AtomicInteger REQUEST_SEQUENCE = new AtomicInteger();

    @Autowired
    private ActivityAppService activityAppService;

    @Autowired
    private ExploreSearchAppService searchAppService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private ImageService imageService;

    @MockBean
    private net.hwyz.iov.cloud.mkt.comm.api.service.CommunityFeedService communityFeedService;

    @MockBean
    private net.hwyz.iov.cloud.mkt.comm.api.service.InteractionService interactionService;

    @MockBean
    private ActivityInteractionGateway interactionGateway;

    @MockBean
    private ExploreCommunitySearchGateway communitySearchGateway;

    @MockBean
    private ExploreUserSearchGateway userSearchGateway;

    @BeforeEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM cms_activity_operation");
        jdbcTemplate.update("DELETE FROM cms_activity_image");
        jdbcTemplate.update("DELETE FROM cms_activity_revision");
        jdbcTemplate.update("DELETE FROM cms_activity");
        when(interactionGateway.counts(any())).thenAnswer(invocation -> {
            Map<String, ActivityInteractionCounts> counts = new LinkedHashMap<>();
            for (String id : invocation.<java.util.Collection<String>>getArgument(0)) {
                counts.put(id, new ActivityInteractionCounts(id, 5L, 2L));
            }
            return ActivityInteractionCountsResult.available(counts);
        });
    }

    @Test
    @DisplayName("AT-050：仅 PUBLISHED 且未结束进入搜索，标题/地区 LIKE 命中，草稿/下线/已结束不出现")
    void 活动域过滤与关键词命中() {
        Instant now = Instant.now();
        publish("星舰上海站", "上海", now.plusSeconds(3600), now.plusSeconds(7200));
        publish("冬季车主开放日", "星舰基地", now.minusSeconds(600), now.plusSeconds(3600));
        draft("星舰草稿活动", "上海", now.plusSeconds(3600), now.plusSeconds(7200));
        ActivityView offline = publish("星舰已下线活动", "上海",
                now.plusSeconds(3600), now.plusSeconds(7200));
        activityAppService.offline(offline.getActivityId(),
                activityAppService.view(offline.getActivityId()).getLockVersion(), OPERATOR);
        publish("星舰已结束活动", "上海", now.minusSeconds(7200), now.minusSeconds(3600));
        publish("无关活动", "北京", now.plusSeconds(3600), now.plusSeconds(7200));

        ExploreSearchPage<?> activities = activities(search("星舰", 0, 10));

        assertEquals(2L, activities.getTotal(), "仅未结束且已发布活动命中标题或地区");
        assertFalse(activities.isUnavailable());
        List<ExploreSearchActivityItem> items = itemsOf(activities);
        assertEquals(2, items.size());
        // startAt ASC：进行中（早开始）在前，未开始在后
        assertEquals("冬季车主开放日", items.get(0).getTitle());
        assertEquals("ONGOING", items.get(0).getPhase());
        assertEquals("星舰上海站", items.get(1).getTitle());
        assertEquals("UPCOMING", items.get(1).getPhase());
        assertEquals(5L, items.get(0).getLikeCount());
        assertEquals(2L, items.get(0).getCommentCount());
        assertFalse(items.get(0).isInteractionsUnavailable());
        assertTrue(items.stream().noneMatch(item -> item.getTitle().contains("草稿")
                || item.getTitle().contains("已下线") || item.getTitle().contains("已结束")));
    }

    @Test
    @DisplayName("AT-050：活动域页码物理分页稳定无重不漏，hasMore 边界正确")
    void 活动域物理分页() {
        Instant now = Instant.now();
        publish("星舰活动A", "上海", now.plusSeconds(100), now.plusSeconds(7200));
        publish("星舰活动B", "上海", now.plusSeconds(200), now.plusSeconds(7200));
        publish("星舰活动C", "上海", now.plusSeconds(300), now.plusSeconds(7200));

        ExploreSearchPage<?> first = activities(search("星舰", 0, 2));
        assertEquals(3L, first.getTotal());
        assertEquals(2, first.getItems().size());
        assertTrue(first.isHasMore());
        List<ExploreSearchActivityItem> firstItems = itemsOf(first);
        assertEquals("星舰活动A", firstItems.get(0).getTitle());
        assertEquals("星舰活动B", firstItems.get(1).getTitle());

        ExploreSearchPage<?> second = activities(search("星舰", 1, 2));
        assertEquals(3L, second.getTotal());
        assertEquals(1, second.getItems().size());
        assertFalse(second.isHasMore());
        assertEquals("星舰活动C", itemsOf(second).get(0).getTitle());

        // 越界页：真无结果，不得标记 unavailable
        ExploreSearchPage<?> beyond = activities(search("星舰", 5, 2));
        assertTrue(beyond.getItems().isEmpty());
        assertFalse(beyond.isUnavailable());
    }

    @Test
    @DisplayName("AT-047：五域聚合各域独立分页与 total，域级 mock 与真实活动域共存")
    void 五域聚合() {
        Instant now = Instant.now();
        publish("星舰上海站", "上海", now.plusSeconds(3600), now.plusSeconds(7200));
        when(communitySearchGateway.search(anyString(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(ExploreSearchCommunityResult.builder()
                .posts(ExploreSearchPage.of(List.of(ExploreSearchPostItem.builder()
                        .postId("post-1").images(List.of()).topics(List.of())
                        .topicRefs(List.of(
                                ExploreTopicRef.builder().topicId("t_01").name("星舰话题").build(),
                                ExploreTopicRef.builder().topicId("").name(null).build()))
                        .groupId("")
                        .build()), 11L, 0, 5))
                .topics(ExploreSearchPage.of(List.of(ExploreSearchTopicItem.builder()
                        .topicId("topic-1").name("星舰").postCount(3).build()), 1L, 0, 5))
                .groups(ExploreSearchPage.of(List.of(ExploreSearchGroupItem.builder()
                        .groupId("group-1").name("星舰群").build()), 1L, 0, 5))
                .build());
        when(userSearchGateway.search(anyString(), anyInt(), anyInt()))
                .thenReturn(ExploreSearchPage.of(List.of(ExploreSearchUserItem.builder()
                        .userId("user-1").nickname("星舰迷").build()), 1L, 0, 5));

        Map<String, Object> view = searchAppService.search("星舰", 0, 5, 0, 5, 0, 5, 0, 5, 0, 5, null);

        assertEquals(11L, ((ExploreSearchPage<?>) view.get("posts")).getTotal());
        assertTrue(((ExploreSearchPage<?>) view.get("posts")).isHasMore());
        ExploreSearchPostItem firstPost = (ExploreSearchPostItem) ((ExploreSearchPage<?>) view.get("posts"))
                .getItems().get(0);
        assertEquals(2, firstPost.getTopicRefs().size());
        assertEquals("t_01", firstPost.getTopicRefs().get(0).getTopicId());
        assertEquals("星舰话题", firstPost.getTopicRefs().get(0).getName());
        assertEquals("", firstPost.getTopicRefs().get(1).getTopicId());
        assertNull(firstPost.getTopicRefs().get(1).getName());
        JsonNode serialized = JsonTestSupport.objectMapper().valueToTree(view);
        JsonNode topicRefs = serialized.path("posts").path("items").get(0).path("topicRefs");
        assertEquals(2, topicRefs.size());
        assertEquals("t_01", topicRefs.get(0).path("topicId").asText());
        assertEquals("星舰话题", topicRefs.get(0).path("name").asText());
        assertEquals("", topicRefs.get(1).path("topicId").asText());
        assertTrue(topicRefs.get(1).has("name"));
        assertTrue(topicRefs.get(1).path("name").isNull());
        assertEquals(1L, ((ExploreSearchPage<?>) view.get("topics")).getTotal());
        assertEquals(1L, ((ExploreSearchPage<?>) view.get("groups")).getTotal());
        assertEquals(1L, ((ExploreSearchPage<?>) view.get("users")).getTotal());
        assertEquals(1L, ((ExploreSearchPage<?>) view.get("activities")).getTotal());
        assertFalse(((ExploreSearchPage<?>) view.get("activities")).isUnavailable());
    }

    @Test
    @DisplayName("AT-048：社区/用户域不可用时对应域 unavailable=true 且 items=[]，活动域正常")
    void 域级降级() {
        Instant now = Instant.now();
        publish("星舰上海站", "上海", now.plusSeconds(3600), now.plusSeconds(7200));
        when(communitySearchGateway.search(anyString(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                anyInt(), anyInt())).thenReturn(null);
        when(userSearchGateway.search(anyString(), anyInt(), anyInt())).thenReturn(null);

        Map<String, Object> view = searchAppService.search("星舰", null, null, null, null, null, null,
                null, null, null, null, null);

        for (String domain : List.of("posts", "users", "topics", "groups")) {
            ExploreSearchPage<?> page = (ExploreSearchPage<?>) view.get(domain);
            assertTrue(page.isUnavailable(), domain);
            assertTrue(page.getItems().isEmpty(), domain);
            assertEquals(0L, page.getTotal(), domain);
        }
        ExploreSearchPage<?> activities = (ExploreSearchPage<?>) view.get("activities");
        assertFalse(activities.isUnavailable());
        assertEquals(1L, activities.getTotal());
    }

    private Map<String, Object> search(String keyword, int page, int size) {
        return searchAppService.search(keyword, page, size, page, size, page, size, page, size,
                page, size, null);
    }

    private ExploreSearchPage<?> activities(Map<String, Object> view) {
        return (ExploreSearchPage<?>) view.get("activities");
    }

    @SuppressWarnings("unchecked")
    private List<ExploreSearchActivityItem> itemsOf(ExploreSearchPage<?> page) {
        return (List<ExploreSearchActivityItem>) page.getItems();
    }

    private ActivityView publish(String title, String region, Instant startAt, Instant endAt) {
        ActivityView draft = activityAppService.create(cmd(title, region, startAt, endAt));
        return activityAppService.publish(ActivityPublishCmd.builder()
                .activityId(draft.getActivityId())
                .requestId("req-" + REQUEST_SEQUENCE.incrementAndGet() + "-" + draft.getActivityId())
                .lockVersion(draft.getLockVersion())
                .operator(OPERATOR)
                .build());
    }

    private ActivityView draft(String title, String region, Instant startAt, Instant endAt) {
        return activityAppService.create(cmd(title, region, startAt, endAt));
    }

    private ActivityCmd cmd(String title, String region, Instant startAt, Instant endAt) {
        return ActivityCmd.builder()
                .title(title)
                .regionText(region)
                .startAt(startAt)
                .endAt(endAt)
                .commentable(true)
                .likeable(true)
                .body("<p>活动正文</p>")
                .images(images())
                .operator(OPERATOR)
                .build();
    }

    private List<ExploreImage> images() {
        List<ExploreImage> images = new ArrayList<>();
        images.add(ExploreImage.builder()
                .url("https://assets.example/activity.png")
                .width(100)
                .height(100)
                .mime("image/png")
                .size(1024L)
                .build());
        return images;
    }

    @SpringBootConfiguration
    @ImportAutoConfiguration({
            DataSourceAutoConfiguration.class,
            DataSourceTransactionManagerAutoConfiguration.class,
            JdbcTemplateAutoConfiguration.class,
            TransactionAutoConfiguration.class,
            MybatisPlusAutoConfiguration.class,
            MybatisPlusLanguageDriverAutoConfiguration.class,
            PageHelperAutoConfiguration.class,
            FlywayAutoConfiguration.class
    })
    @MapperScan("net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper")
    @ComponentScan(basePackageClasses = CmsApplication.class,
            excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                    classes = CmsApplication.class))
    @Import({MyBatisPlusConfig.class, MyBatisMetaObjectHandler.class})
    static class TestApplication {
    }
}
