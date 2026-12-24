package net.hwyz.iov.cloud.mkt.cms.service.it;

import net.hwyz.iov.cloud.edd.oss.api.service.ImageService;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusLanguageDriverAutoConfiguration;
import net.hwyz.iov.cloud.framework.mysql.config.MyBatisMetaObjectHandler;
import net.hwyz.iov.cloud.framework.mysql.config.MyBatisPlusConfig;
import net.hwyz.iov.cloud.mkt.cms.service.CmsApplication;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ActivityView;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExploreArticleCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExploreCardCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExploreContentPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExplorePagePublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExplorePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreArticleReferenceView;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreArticleView;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreCardView;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExplorePageData;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExplorePublishResult;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreArticleAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreCardAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreMobileQueryAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExplorePageAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExplorePublishAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreScheduleTxService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreArticleReferenceSourceType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreItemType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExplorePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleReference;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreComponentView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityFeedPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityGroup;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityGroupPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityPost;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTopicRef;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunityGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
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

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

/**
 * 探索页子域真实 MySQL 集成测试（MKT-CMS-DSN-CR-003 §7 / MKT-CMS-DSN-CR-006 §19.5 / AT-013～AT-032）。
 * <p>
 * 执行方式（需要本地或 CI MySQL）：
 * <pre>
 * mvn test -Dit.mysql.password=&lt;password&gt; [-Dit.mysql.username=root] \
 *          [-Dit.mysql.host=127.0.0.1] [-Dit.mysql.db=db_cms_explore_it]
 * </pre>
 * 未提供密码时显式跳过（不伪造通过）。调度使用可控数据库时间 + 直接调用调度事务方法，
 * 不依赖真实等待；页面发布使用真实事务、行锁与唯一键。
 *
 * @author hwyz_leo
 */
@EnabledIfSystemProperty(named = "it.mysql.password", matches = ".+")
@SpringBootTest(classes = ExploreFlowIT.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.cloud.nacos.config.enabled=false",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.datasource.url=jdbc:mysql://${it.mysql.host:127.0.0.1}:3306/${it.mysql.db:db_cms_explore_it}"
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
                "cms.explore.allowed-asset-hosts=assets.example",
                "cms.explore.allowed-h5-origins=https://h5.example",
                "cms.explore.native-route-codes=articleDetail",
                "cms.explore.native-param-keys=id"
        })
class ExploreFlowIT {

    private static final String OPERATOR = "tester";

    private static final String CHANNEL = "RECOMMEND";

    @Autowired
    private ExploreArticleAppService articleAppService;
    @Autowired
    private ExploreCardAppService cardAppService;
    @Autowired
    private ExplorePageAppService pageAppService;
    @Autowired
    private ExplorePublishAppService publishAppService;
    @Autowired
    private ExploreScheduleTxService scheduleTxService;
    @Autowired
    private ExploreMobileQueryAppService mobileQueryAppService;
    @Autowired
    private net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityAppService activityAppService;
    @MockBean
    private ImageService imageService;
    @MockBean
    private net.hwyz.iov.cloud.mkt.comm.api.service.CommunityFeedService communityFeedService;
    @MockBean
    private net.hwyz.iov.cloud.mkt.comm.api.service.InteractionService interactionService;
    @MockBean
    private ExploreCommunityGateway communityGateway;

    @MockBean
    private net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunitySearchGateway communitySearchGateway;
    @MockBean
    private net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreUserSearchGateway userSearchGateway;

    @Autowired
    private DataSource dataSource;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM cms_activity_operation");
        jdbcTemplate.update("DELETE FROM cms_activity_image");
        jdbcTemplate.update("DELETE FROM cms_activity_revision");
        jdbcTemplate.update("DELETE FROM cms_activity");
        jdbcTemplate.update("DELETE FROM cms_explore_page_item");
        jdbcTemplate.update("DELETE FROM cms_explore_page_component");
        jdbcTemplate.update("DELETE FROM cms_explore_page_current");
        jdbcTemplate.update("DELETE FROM cms_explore_page");
        jdbcTemplate.update("DELETE FROM cms_explore_card_image");
        jdbcTemplate.update("DELETE FROM cms_explore_card_item");
        jdbcTemplate.update("DELETE FROM cms_explore_card_revision");
        jdbcTemplate.update("DELETE FROM cms_explore_card");
        jdbcTemplate.update("DELETE FROM cms_explore_article_revision");
        jdbcTemplate.update("DELETE FROM cms_explore_article");
        jdbcTemplate.update("DELETE FROM cms_explore_operation");
        jdbcTemplate.update("UPDATE cms_explore_channel SET status = 'ENABLED'");
    }

    @Test
    @DisplayName("AT-013/AT-032：V1.1.7 建卡片表、删除旧表并保留频道预置")
    void 迁移与预置频道() throws Exception {
        for (String table : new String[]{"cms_explore_channel", "cms_explore_article",
                "cms_explore_article_revision", "cms_explore_card", "cms_explore_card_revision",
                "cms_explore_card_item", "cms_explore_card_image",
                "cms_explore_page", "cms_explore_page_component", "cms_explore_page_item",
                "cms_explore_page_current", "cms_explore_article_image",
                "cms_explore_operation"}) {
            assertEquals(1, countTable(table), "缺少表: " + table);
        }
        for (String legacy : new String[]{"cms_explore_topic", "cms_explore_topic_revision",
                "cms_explore_topic_item", "cms_explore_topic_image",
                "cms_explore_banner", "cms_explore_banner_revision"}) {
            assertEquals(0, countTable(legacy), "旧表应已删除: " + legacy);
        }
        assertEquals(3, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_channel WHERE channel_code IN"
                        + " ('RECOMMEND','ACTIVITY','LOCAL')", Integer.class));
        assertEquals(1, countIndex("cms_explore_page", "uk_page_channel_version"));
        assertEquals(1, countIndex("cms_explore_page", "uk_page_request_id"));
        assertEquals(1, countIndex("cms_explore_page_item", "idx_item_cursor"));
        assertEquals(1, countIndex("cms_explore_article_image", "uk_article_image_sort"));
        assertEquals(1, countIndex("cms_explore_card", "uk_card_id"));
        assertEquals(1, countIndex("cms_explore_card_revision", "uk_card_revision_no"));
        assertEquals(1, countIndex("cms_explore_card_image", "uk_card_image_sort"));
        assertEquals(0, countIndex("cms_explore_page_component", "uk_component_page_type"));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_page_component"
                        + " WHERE component_type IN ('BANNER_CAROUSEL','TOPIC_GRID')", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_page_item"
                        + " WHERE item_type IN ('BANNER','TOPIC')", Integer.class));
    }

    @Test
    @DisplayName("AT-013/AT-018：官方富文本清洗、不可变修订、UGC 引用与乐观锁")
    void 内容生命周期与安全() {
        ExploreArticleView created = articleAppService.create(ExploreArticleCmd.builder()
                .sourceType("OFFICIAL")
                .title("官方文章")
                .summary("摘要")
                .body("<p>正文</p><script>alert(1)</script><img src=\"https://assets.example/a.webp\">")
                .operator(OPERATOR)
                .build());
        assertEquals("<p>正文</p><img src=\"https://assets.example/a.webp\">",
                created.getRevision().getBody());
        assertNotNull(created.getRevision().getContentHash());

        ExploreArticleView updated = articleAppService.update(ExploreArticleCmd.builder()
                .articleId(created.getArticle().getArticleId())
                .sourceType("OFFICIAL")
                .title("官方文章 v2")
                .body("<h2>新正文</h2>")
                .lockVersion(0)
                .operator(OPERATOR)
                .build());
        assertEquals(1, updated.getArticle().getLockVersion());
        assertEquals(1, updated.getRevision().getRevisionNo());

        ExploreException conflict = assertThrows(ExploreException.class,
                () -> articleAppService.update(ExploreArticleCmd.builder()
                        .articleId(created.getArticle().getArticleId())
                        .sourceType("OFFICIAL")
                        .title("过期覆盖")
                        .body("<p>旧</p>")
                        .lockVersion(0)
                        .operator(OPERATOR)
                        .build()));
        assertEquals(ExploreErrorCode.EXPLORE_VERSION_CONFLICT, conflict.getErrorCode());

        ExploreArticleView published = articleAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(created.getArticle().getArticleId())
                .operator(OPERATOR)
                .build());
        assertEquals("<h2>新正文</h2>", published.getRevision().getBody());
        assertEquals(published.getRevision().getRevisionId(),
                published.getArticle().getCurrentRevisionId());

        ExploreArticleView ugc = articleAppService.create(ExploreArticleCmd.builder()
                .sourceType("UGC_REFERENCE")
                .title("用户内容引用")
                .summary("展示快照")
                .authorName("用户A")
                .sourceContentId("uc_001")
                .nativeRouteCode("articleDetail")
                .operator(OPERATOR)
                .build());
        ExploreArticleView ugcPublished = articleAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(ugc.getArticle().getArticleId())
                .operator(OPERATOR)
                .build());
        Map<String, Object> ugcDetail = mobileQueryAppService.articleDetail(
                ugc.getArticle().getArticleId(), ugcPublished.getRevision().getRevisionId());
        assertEquals("uc_001", ugcDetail.get("sourceContentId"));
        assertEquals("articleDetail", ugcDetail.get("nativeRouteCode"));
        assertFalse(ugcDetail.containsKey("body"));

        articleAppService.offline(ExploreContentPublishCmd.builder()
                .objectId(ugc.getArticle().getArticleId()).operator(OPERATOR).build());
        ExploreException offline = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.articleDetail(
                        ugc.getArticle().getArticleId(), ugcPublished.getRevision().getRevisionId()));
        assertEquals(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND, offline.getErrorCode());
    }

    @Test
    @DisplayName("AT-030：卡片字段矩阵、详情/直达互斥、文章顺序与下线过滤")
    void 卡片生命周期与字段矩阵() {
        ExploreArticleView first = publishedArticle("卡片文章一", "<p>正文一</p>");
        ExploreArticleView second = publishedArticle("卡片文章二", "<p>正文二</p>");

        ExploreCardView created = cardAppService.create(ExploreCardCmd.builder()
                .name("卡片一")
                .summary("卡片摘要")
                .images(List.of(testImage("https://assets.example/c1.png", "image/png"),
                        testImage("https://assets.example/c2.png", "image/png")))
                .articleRevisionIds(List.of(first.getRevision().getRevisionId(),
                        second.getRevision().getRevisionId()))
                .operator(OPERATOR)
                .build());
        assertEquals(2, created.getRevision().getImages().size());
        assertEquals("https://assets.example/c1.png", created.getRevision().getCover().getUrl());
        assertNull(created.getRevision().getTarget(), "详情模式目标必须为空");
        assertEquals(2, created.getItems().size());

        ExploreCardView published = cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(created.getCard().getCardId()).operator(OPERATOR).build());
        assertEquals(published.getRevision().getRevisionId(),
                published.getCard().getCurrentRevisionId());

        Map<String, Object> detail = mobileQueryAppService.cardDetail(
                published.getCard().getCardId(), published.getRevision().getRevisionId(), null, 10);
        assertEquals("卡片一", detail.get("name"));
        assertEquals(2, detail.get("imageCount"));
        assertEquals("TWO_COLUMNS", detail.get("imageLayout"));
        assertEquals(Map.of(), detail.get("target"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("items");
        assertEquals(2, items.size());
        assertEquals("ARTICLE", items.get(0).get("itemType"));
        assertEquals(10, items.get(0).get("sortNo"));

        ExploreException stale = assertThrows(ExploreException.class,
                () -> cardAppService.update(ExploreCardCmd.builder()
                        .cardId(published.getCard().getCardId())
                        .name("过期覆盖")
                        .lockVersion(0)
                        .operator(OPERATOR)
                        .build()));
        assertEquals(ExploreErrorCode.EXPLORE_VERSION_CONFLICT, stale.getErrorCode());

        ExploreCardView direct = cardAppService.update(ExploreCardCmd.builder()
                .cardId(published.getCard().getCardId())
                .name("卡片一")
                .summary("直达")
                .images(List.of(testImage("https://assets.example/c1.png", "image/png")))
                .target(articleTarget(first))
                .articleRevisionIds(List.of())
                .lockVersion(published.getCard().getLockVersion())
                .operator(OPERATOR)
                .build());
        ExploreCardView directPublished = cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(direct.getCard().getCardId()).operator(OPERATOR).build());
        Map<String, Object> directDetail = mobileQueryAppService.cardDetail(
                directPublished.getCard().getCardId(), directPublished.getRevision().getRevisionId(), null, 10);
        @SuppressWarnings("unchecked")
        Map<String, Object> target = (Map<String, Object>) directDetail.get("target");
        assertEquals("ARTICLE", target.get("type"));

        ExploreException directWithArticles = assertThrows(ExploreException.class,
                () -> cardAppService.update(ExploreCardCmd.builder()
                        .cardId(published.getCard().getCardId())
                        .name("直达混合")
                        .target(articleTarget(first))
                        .articleRevisionIds(List.of(first.getRevision().getRevisionId()))
                        .lockVersion(directPublished.getCard().getLockVersion())
                        .operator(OPERATOR)
                        .build()));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, directWithArticles.getErrorCode());

        ExploreException selfTarget = assertThrows(ExploreException.class,
                () -> cardAppService.update(ExploreCardCmd.builder()
                        .cardId(published.getCard().getCardId())
                        .name("自引用")
                        .target(ExploreTarget.builder().type(ExploreTargetType.CARD)
                                .refId(published.getCard().getCardId())
                                .revisionId(published.getRevision().getRevisionId()).build())
                        .lockVersion(directPublished.getCard().getLockVersion())
                        .operator(OPERATOR)
                        .build()));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, selfTarget.getErrorCode());

        ExploreCardView offline = cardAppService.offline(ExploreContentPublishCmd.builder()
                .objectId(directPublished.getCard().getCardId()).operator(OPERATOR).build());
        assertEquals("OFFLINE", offline.getCard().getStatus().name());
        ExploreException offlineDetail = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.cardDetail(offline.getCard().getCardId(),
                        directPublished.getRevision().getRevisionId(), null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND, offlineDetail.getErrorCode());
    }

    @Test
    @DisplayName("AT-014/AT-016/AT-031：卡片组件与文章流页面发布、手机读取与 keyset 分页")
    void 页面发布与手机读取() {
        List<ExploreArticleView> articles = new ArrayList<>();
        for (int index = 1; index <= 3; index++) {
            articles.add(publishedArticle("文章" + index, "<p>正文" + index + "</p>"));
        }
        ExploreCardView card = publishedCard("页面卡片", articles.subList(0, 2));
        ExploreCardView carouselCard = publishedDirectCard("轮播卡片", articles.get(0));

        savePage(0, List.of(
                cardComponent(carouselCard, "CAROUSEL", 10),
                feedComponent(articles)));

        ExplorePublishResult published = publishPage("req-page-1", null,
                "IMMEDIATE", null, null);
        assertEquals(ExplorePageStatus.PUBLISHED.name(), published.getPage().getStatus().name());

        ExplorePageView page = mobileQueryAppService.currentPage(CHANNEL, 2);
        assertEquals(published.getPage().getPageId(), page.getReleaseId());
        assertEquals(2, page.getComponents().size());
        ExploreComponentView cardComponent = page.getComponents().stream()
                .filter(component -> "CARD_GRID".equals(component.getType()))
                .findFirst().orElseThrow();
        assertEquals("CAROUSEL", cardComponent.getConfig().get("style"));
        assertEquals(5, cardComponent.getConfig().get("intervalSeconds"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cardItem = (Map<String, Object>) cardComponent.getItems().get(0);
        assertEquals("CARD", cardItem.get("itemType"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cardTarget = (Map<String, Object>) cardItem.get("target");
        assertEquals("ARTICLE", cardTarget.get("type"), "轮播卡片必须为直达模式");

        ExploreComponentView feed = page.getComponents().stream()
                .filter(component -> "ARTICLE_FEED".equals(component.getType()))
                .findFirst().orElseThrow();
        assertEquals(2, feed.getItems().size());
        assertTrue(feed.isHasMore());
        assertNotNull(feed.getNextCursor());

        Map<String, Object> next = mobileQueryAppService.articleFeed(CHANNEL,
                feed.getComponentId(), page.getReleaseId(), feed.getNextCursor(), 2);
        assertEquals(1, ((List<?>) next.get("items")).size());
        assertEquals(false, next.get("hasMore"));

        Map<String, Object> articleDetail = mobileQueryAppService.articleDetail(
                articles.get(0).getArticle().getArticleId(),
                articles.get(0).getRevision().getRevisionId());
        assertEquals("<p>正文1</p>", articleDetail.get("body"));

        Map<String, Object> cardDetail = mobileQueryAppService.cardDetail(
                card.getCard().getCardId(), card.getRevision().getRevisionId(), null, 10);
        assertEquals("页面卡片", cardDetail.get("name"));
        assertEquals(2, cardDetail.get("imageCount"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cardItems = (List<Map<String, Object>>) cardDetail.get("items");
        assertEquals(2, cardItems.size());
        assertEquals(articles.get(0).getRevision().getRevisionId(), cardItems.get(0).get("itemId"));
        assertEquals("ARTICLE", cardItems.get(0).get("itemType"));

        ExploreException changed = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.articleFeed(CHANNEL, feed.getComponentId(),
                        "er_missing", null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_RELEASE_CHANGED, changed.getErrorCode());
    }

    @Test
    @DisplayName("AT-031：卡片四种样式、轮播间隔、同卡片不同样式引用")
    void 四种卡片样式与轮播间隔() {
        List<ExploreArticleView> articles = List.of(publishedArticle("样式文章", "<p>正文</p>"));
        ExploreArticleView targetArticle = articles.get(0);
        ExploreCardView detailCard = publishedCard("样式卡片", articles);
        ExploreCardView directCard = publishedDirectCard("直达卡片", targetArticle);

        savePage(0, List.of(
                cardComponent(directCard, "CAROUSEL", 10, Map.of("intervalSeconds", 7)),
                cardComponent(detailCard, "HORIZONTAL_SCROLL", 20),
                cardComponent(detailCard, "IMAGE_TEXT_LIST", 30),
                cardComponent(directCard, "ADAPTIVE_GRID", 40, Map.of("columns", 3))));
        publishPage("req-styles", null, "IMMEDIATE", null, null);

        ExplorePageView page = mobileQueryAppService.currentPage(CHANNEL, 10);
        List<ExploreComponentView> cards = page.getComponents().stream()
                .filter(component -> "CARD_GRID".equals(component.getType())).toList();
        assertEquals(4, cards.size());
        assertEquals("CAROUSEL", cards.get(0).getConfig().get("style"));
        assertEquals(7, cards.get(0).getConfig().get("intervalSeconds"));
        assertEquals("HORIZONTAL_SCROLL", cards.get(1).getConfig().get("style"));
        assertEquals("IMAGE_TEXT_LIST", cards.get(2).getConfig().get("style"));
        assertEquals("ADAPTIVE_GRID", cards.get(3).getConfig().get("style"));
        assertEquals(3, cards.get(3).getConfig().get("columns"));
        assertEquals(4, page.getComponents().size());

        ExploreException invalid = assertThrows(ExploreException.class,
                () -> savePage(1, List.of(cardComponent(directCard, "UNKNOWN_STYLE", 10))));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, invalid.getErrorCode());
    }

    @Test
    @DisplayName("AT-031/AC-079：轮播样式引用详情模式卡片在保存与发布均返回 105009")
    void 轮播样式目标校验() {
        ExploreArticleView article = publishedArticle("轮播目标文章", "<p>正文</p>");
        ExploreCardView detailCard = publishedCard("详情卡片", List.of(article));

        ExploreException saveRejected = assertThrows(ExploreException.class,
                () -> savePage(0, List.of(cardComponent(detailCard, "CAROUSEL", 10))));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, saveRejected.getErrorCode());

        ExploreCardView direct = cardAppService.update(ExploreCardCmd.builder()
                .cardId(detailCard.getCard().getCardId())
                .name("详情卡片")
                .summary("改为直达")
                .images(List.of(testImage("https://assets.example/c1.png", "image/png")))
                .target(articleTarget(article))
                .articleRevisionIds(List.of())
                .lockVersion(detailCard.getCard().getLockVersion())
                .operator(OPERATOR)
                .build());
        ExploreCardView published = cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(direct.getCard().getCardId()).operator(OPERATOR).build());

        savePage(0, List.of(cardComponent(published, "CAROUSEL", 10)));
        ExplorePublishResult release = publishPage("req-carousel", null, "IMMEDIATE", null, null);
        assertEquals(ExplorePageStatus.PUBLISHED.name(), release.getPage().getStatus().name());
    }

    @Test
    @DisplayName("AT-032：卡片目标在页面发布时物化，旧发布快照不被改写")
    void 卡片目标发布物化与旧快照() {
        ExploreArticleView article = publishedArticle("物化文章", "<p>正文</p>");
        ExploreCardView detailCard = publishedCard("物化卡片", List.of(article));

        savePage(0, List.of(cardComponent(detailCard, "ADAPTIVE_GRID", 10)));
        ExplorePublishResult firstRelease = publishPage("req-cr006-1", null, "IMMEDIATE", null, null);
        assertEquals("CARD", jdbcTemplate.queryForObject(
                "SELECT i.target_type FROM cms_explore_page_item i"
                        + " JOIN cms_explore_page_component c ON c.component_id = i.component_id"
                        + " WHERE c.page_id = ? AND i.item_type = 'CARD'",
                String.class, firstRelease.getPage().getPageId()));
        @SuppressWarnings("unchecked")
        Map<String, Object> firstSnapshot = (Map<String, Object>) pageItemSnapshot();
        @SuppressWarnings("unchecked")
        Map<String, Object> firstTarget = (Map<String, Object>) firstSnapshot.get("target");
        assertEquals("CARD", firstTarget.get("type"));
        assertEquals(detailCard.getCard().getCardId(), firstTarget.get("cardId"));

        ExploreCardView direct = cardAppService.update(ExploreCardCmd.builder()
                .cardId(detailCard.getCard().getCardId())
                .name("物化卡片")
                .images(List.of(testImage("https://assets.example/m1.png", "image/png")))
                .target(articleTarget(article))
                .articleRevisionIds(List.of())
                .lockVersion(detailCard.getCard().getLockVersion())
                .operator(OPERATOR)
                .build());
        ExploreCardView directPublished = cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(direct.getCard().getCardId()).operator(OPERATOR).build());

        savePage(pageAppService.getDraft(CHANNEL).getPage().getLockVersion(),
                List.of(cardComponent(directPublished, "ADAPTIVE_GRID", 10)));
        ExplorePublishResult secondRelease = publishPage("req-cr006-2",
                firstRelease.getPage().getPageId(), "IMMEDIATE", null, null);
        assertEquals("ARTICLE", jdbcTemplate.queryForObject(
                "SELECT i.target_type FROM cms_explore_page_item i"
                        + " JOIN cms_explore_page_component c ON c.component_id = i.component_id"
                        + " WHERE c.page_id = ?",
                String.class, secondRelease.getPage().getPageId()));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_page_item i"
                        + " JOIN cms_explore_page_component c ON c.component_id = i.component_id"
                        + " WHERE c.page_id = ? AND i.target_type = 'CARD'",
                Integer.class, firstRelease.getPage().getPageId()));
    }

    @Test
    @DisplayName("AT-032/AT-029：卡片详情图集按 showInDetail 子集，页面快照不被新修订改写")
    void 详情可见子集与页面快照() {
        ExploreArticleView article = publishedArticle("详情图集文章", "<p>正文</p>");
        ExploreImage coverOnly = testImage("https://assets.example/cover.png", "image/png")
                .toBuilder().showInDetail(false).build();
        ExploreImage detail = testImage("https://assets.example/detail.png", "image/png")
                .toBuilder().showInDetail(true).build();
        ExploreCardView created = cardAppService.create(ExploreCardCmd.builder()
                .name("详情子集卡片")
                .summary("摘要")
                .images(List.of(coverOnly, detail))
                .articleRevisionIds(List.of(article.getRevision().getRevisionId()))
                .operator(OPERATOR)
                .build());
        ExploreCardView published = cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(created.getCard().getCardId()).operator(OPERATOR).build());
        String cardId = published.getCard().getCardId();

        savePage(0, List.of(cardComponent(published, "ADAPTIVE_GRID", 10)));
        publishPage("req-card-detail-1", null, "IMMEDIATE", null, null);

        Map<String, Object> snapshot = pageItemSnapshot();
        assertEquals(1, snapshot.get("imageCount"));
        assertEquals("SINGLE", snapshot.get("imageLayout"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cover = (Map<String, Object>) snapshot.get("cover");
        assertEquals("https://assets.example/cover.png", cover.get("url"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> images = (List<Map<String, Object>>) snapshot.get("images");
        assertEquals(1, images.size());
        assertEquals("https://assets.example/detail.png", images.get(0).get("url"));

        ExploreCardView admin = cardAppService.get(cardId);
        assertEquals(2, admin.getRevision().getImages().size());
        assertFalse(admin.getRevision().getImages().get(0).detailVisible());

        ExploreCardView nextDraft = cardAppService.update(ExploreCardCmd.builder()
                .cardId(cardId)
                .name("详情子集卡片")
                .summary("摘要")
                .images(List.of(testImage("https://assets.example/only.png", "image/png")))
                .articleRevisionIds(List.of(article.getRevision().getRevisionId()))
                .lockVersion(published.getCard().getLockVersion())
                .operator(OPERATOR)
                .build());
        ExploreCardView nextPublished = cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(cardId).operator(OPERATOR).build());
        assertEquals(nextDraft.getRevision().getRevisionId(),
                nextPublished.getRevision().getRevisionId());

        Map<String, Object> unchanged = pageItemSnapshot();
        assertEquals(1, unchanged.get("imageCount"), "旧页面发布快照不得被新卡片修订改写");
        @SuppressWarnings("unchecked")
        Map<String, Object> unchangedCover = (Map<String, Object>) unchanged.get("cover");
        assertEquals("https://assets.example/cover.png", unchangedCover.get("url"));

        Map<String, Object> newDetail = mobileQueryAppService.cardDetail(cardId,
                nextPublished.getRevision().getRevisionId(), null, 10);
        assertEquals(1, newDetail.get("imageCount"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> newImages = (List<Map<String, Object>>) newDetail.get("images");
        assertEquals("https://assets.example/only.png", newImages.get(0).get("url"));
    }

    @Test
    @DisplayName("AT-030：卡片图集保存、回显与草稿替换事务")
    void 卡片图集() {
        ExploreArticleView article = publishedArticle("卡片图集文章", "<p>正文</p>");
        ExploreCardView created = cardAppService.create(ExploreCardCmd.builder()
                .name("图集卡片")
                .summary("图集摘要")
                .images(List.of(testImage("https://assets.example/t1.png", "image/png"),
                        testImage("https://assets.example/t2.png", "image/png")))
                .articleRevisionIds(List.of(article.getRevision().getRevisionId()))
                .operator(OPERATOR)
                .build());
        assertEquals(2, created.getRevision().getImages().size());
        assertEquals("https://assets.example/t1.png", created.getRevision().getCover().getUrl());

        ExploreCardView published = cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(created.getCard().getCardId()).operator(OPERATOR).build());
        assertEquals(2, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_card_image WHERE card_revision_id = ?",
                Integer.class, published.getRevision().getRevisionId()));

        Map<String, Object> detail = mobileQueryAppService.cardDetail(
                published.getCard().getCardId(), published.getRevision().getRevisionId(), null, 10);
        assertEquals(2, detail.get("imageCount"));
        assertEquals("TWO_COLUMNS", detail.get("imageLayout"));
        assertEquals(2, ((List<?>) detail.get("images")).size());

        ExploreCardView updated = cardAppService.update(ExploreCardCmd.builder()
                .cardId(published.getCard().getCardId())
                .name("图集卡片")
                .summary("图集摘要")
                .images(List.of(testImage("https://assets.example/t3.png", "image/png")))
                .articleRevisionIds(List.of(article.getRevision().getRevisionId()))
                .lockVersion(published.getCard().getLockVersion())
                .operator(OPERATOR)
                .build());
        assertEquals(1, updated.getRevision().getImages().size());
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_card_image WHERE card_revision_id = ?",
                Integer.class, updated.getRevision().getRevisionId()));

        ExploreException tooMany = assertThrows(ExploreException.class,
                () -> cardAppService.create(ExploreCardCmd.builder()
                        .name("超过九图卡片")
                        .images(java.util.stream.IntStream.rangeClosed(1, 10)
                                .mapToObj(index -> testImage("https://assets.example/t" + index + ".png",
                                        "image/png")).toList())
                        .operator(OPERATOR)
                        .build()));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, tooMany.getErrorCode());
    }

    @Test
    @DisplayName("AT-015：同 requestId 幂等、不同命令冲突、旧 expectedReleaseId 拒绝")
    void 发布幂等与前提冲突() {
        ExploreArticleView article = publishedArticle("文章", "<p>正文</p>");
        savePage(0, List.of(feedComponent(List.of(article))));
        ExplorePublishResult first = publishPage("req-1", null, "IMMEDIATE", null, null);

        ExplorePublishResult replay = publishPage("req-1", null, "IMMEDIATE", null, null);
        assertEquals(first.getPage().getPageId(), replay.getPage().getPageId());

        ExploreException idempotency = assertThrows(ExploreException.class,
                () -> publishPage("req-1", null, "IMMEDIATE", null,
                        Instant.now().plus(3600, ChronoUnit.SECONDS)));
        assertEquals(ExploreErrorCode.EXPLORE_IDEMPOTENCY_CONFLICT, idempotency.getErrorCode());

        ExploreException stale = assertThrows(ExploreException.class,
                () -> publishPage("req-2", "er_old", "IMMEDIATE", null, null));
        assertEquals(ExploreErrorCode.EXPLORE_PUBLISH_CONFLICT, stale.getErrorCode());

        ExploreException futureImmediate = assertThrows(ExploreException.class,
                () -> publishPage("req-3", first.getPage().getPageId(), "IMMEDIATE",
                        Instant.now().plus(600, ChronoUnit.SECONDS), null));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, futureImmediate.getErrorCode());
    }

    @Test
    @DisplayName("AT-015：定时发布唯一待生效、激活切换、到期清空不回退")
    void 定时生效与到期() {
        ExploreArticleView article = publishedArticle("文章", "<p>正文</p>");
        savePage(0, List.of(feedComponent(List.of(article))));
        ExplorePublishResult immediate = publishPage("req-immediate", null, "IMMEDIATE", null, null);

        ExplorePagePublishCmd scheduledCmd = ExplorePagePublishCmd.builder()
                .channelCode(CHANNEL)
                .requestId("req-scheduled")
                .expectedReleaseId(immediate.getPage().getPageId())
                .publishType("SCHEDULED")
                .effectiveAt(Instant.now().plus(3600, ChronoUnit.SECONDS))
                .operator(OPERATOR)
                .build();
        ExplorePublishResult scheduled = publishAppService.publish(scheduledCmd);
        assertEquals(ExplorePageStatus.SCHEDULED.name(), scheduled.getPage().getStatus().name());

        ExploreException secondSchedule = assertThrows(ExploreException.class,
                () -> publishPage("req-scheduled-2", immediate.getPage().getPageId(), "SCHEDULED",
                        Instant.now().plus(7200, ChronoUnit.SECONDS), null));
        assertEquals(ExploreErrorCode.EXPLORE_SCHEDULE_CONFLICT, secondSchedule.getErrorCode());

        assertEquals(immediate.getPage().getPageId(),
                mobileQueryAppService.currentPage(CHANNEL, 10).getReleaseId());

        jdbcTemplate.update("UPDATE cms_explore_page SET effective_at = DATE_SUB(UTC_TIMESTAMP(3),"
                + " INTERVAL 1 MINUTE) WHERE page_id = ?", scheduled.getPage().getPageId());
        scheduleTxService.activate(scheduled.getPage().getPageId());
        assertEquals(scheduled.getPage().getPageId(),
                mobileQueryAppService.currentPage(CHANNEL, 10).getReleaseId());

        jdbcTemplate.update("UPDATE cms_explore_page SET expire_at = DATE_SUB(UTC_TIMESTAMP(3),"
                + " INTERVAL 1 SECOND) WHERE page_id = ?", scheduled.getPage().getPageId());
        scheduleTxService.expire(scheduled.getPage().getPageId());
        ExploreException noPage = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.currentPage(CHANNEL, 10));
        assertEquals(ExploreErrorCode.EXPLORE_PAGE_NOT_FOUND, noPage.getErrorCode());
    }

    @Test
    @DisplayName("AT-015/AT-016：内容下线实时过滤、页面立即下线取消待生效版本")
    void 下线与实时过滤() {
        List<ExploreArticleView> articles = new ArrayList<>();
        for (int index = 1; index <= 2; index++) {
            articles.add(publishedArticle("文章" + index, "<p>正文" + index + "</p>"));
        }
        savePage(0, List.of(feedComponent(articles)));
        ExplorePublishResult first = publishPage("req-offline-1", null, "IMMEDIATE", null, null);

        ExplorePagePublishCmd scheduled = ExplorePagePublishCmd.builder()
                .channelCode(CHANNEL)
                .requestId("req-offline-scheduled")
                .expectedReleaseId(first.getPage().getPageId())
                .publishType("SCHEDULED")
                .effectiveAt(Instant.now().plus(3600, ChronoUnit.SECONDS))
                .operator(OPERATOR)
                .build();
        ExplorePublishResult pending = publishAppService.publish(scheduled);

        articleAppService.offline(ExploreContentPublishCmd.builder()
                .objectId(articles.get(0).getArticle().getArticleId()).operator(OPERATOR).build());
        ExplorePageView page = mobileQueryAppService.currentPage(CHANNEL, 10);
        ExploreComponentView feed = page.getComponents().get(0);
        assertEquals(1, feed.getItems().size());
        assertNotEquals(articles.get(0).getArticle().getArticleId(),
                feed.getItems().get(0).get("articleId"));

        publishAppService.offline(CHANNEL, OPERATOR);
        ExploreException noPage = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.currentPage(CHANNEL, 10));
        assertEquals(ExploreErrorCode.EXPLORE_PAGE_NOT_FOUND, noPage.getErrorCode());
        assertEquals(ExplorePageStatus.CANCELED.name(), jdbcTemplate.queryForObject(
                "SELECT status FROM cms_explore_page WHERE page_id = ?", String.class,
                pending.getPage().getPageId()));
    }

    @Test
    @DisplayName("AT-015：历史版本复制为新草稿，不修改历史与当前版本")
    void 历史复制为新草稿() {
        ExploreArticleView article = publishedArticle("文章", "<p>正文</p>");
        savePage(0, List.of(feedComponent(List.of(article))));
        ExplorePublishResult release = publishPage("req-copy", null, "IMMEDIATE", null, null);
        int componentCountBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_page_component", Integer.class);

        ExplorePageData copied = pageAppService.copyToDraft(release.getPage().getPageId(), OPERATOR);
        assertNotNull(copied.getPage());
        assertEquals(ExplorePageStatus.DRAFT, copied.getPage().getStatus());
        assertNotEquals(release.getPage().getPageId(), copied.getPage().getPageId());
        assertEquals(componentCountBefore, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_page_component", Integer.class));
        assertEquals(release.getPage().getPageId(),
                mobileQueryAppService.currentPage(CHANNEL, 10).getReleaseId());
        assertEquals(ExplorePageStatus.PUBLISHED.name(), jdbcTemplate.queryForObject(
                "SELECT status FROM cms_explore_page WHERE page_id = ?", String.class,
                release.getPage().getPageId()));
    }

    @Test
    @DisplayName("AT-017：管理列表数据库物理分页并保留总数")
    void 管理检索物理分页() {
        for (int index = 1; index <= 3; index++) {
            publishedArticle("分页文章" + index, "<p>正文" + index + "</p>");
        }
        PageHelper.startPage(1, 2);
        List<ExploreArticleView> rows = articleAppService.search(
                net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleSearchCriteria.builder().build());
        try {
            assertTrue(rows instanceof Page);
            assertEquals(2, rows.size());
            assertEquals(3, ((Page<?>) rows).getTotal());
        } finally {
            PageHelper.clearPage();
        }
    }

    @Test
    @DisplayName("文章多图：最多 9 张、返回数量与布局建议")
    void 文章多图() {
        ExploreArticleView article = articleAppService.create(ExploreArticleCmd.builder()
                .sourceType("OFFICIAL")
                .title("多图文章")
                .summary("多图摘要")
                .images(List.of(testImage("https://assets.example/1.jpg", "image/jpeg"),
                        testImage("https://assets.example/2.jpg", "image/jpeg")))
                .body("<p>多图正文</p>")
                .operator(OPERATOR)
                .build());
        ExploreArticleView published = articleAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(article.getArticle().getArticleId()).operator(OPERATOR).build());

        Map<String, Object> detail = mobileQueryAppService.articleDetail(
                article.getArticle().getArticleId(), published.getRevision().getRevisionId());
        assertEquals(2, detail.get("imageCount"));
        assertEquals("TWO_COLUMNS", detail.get("imageLayout"));
        assertEquals(2, ((List<?>) detail.get("images")).size());
        assertEquals(2, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article_image WHERE article_revision_id = ?",
                Integer.class, published.getRevision().getRevisionId()));

        ExploreException tooMany = assertThrows(ExploreException.class,
                () -> articleAppService.create(ExploreArticleCmd.builder()
                        .sourceType("OFFICIAL")
                        .title("超过九图")
                        .body("<p>正文</p>")
                        .images(java.util.stream.IntStream.range(1, 11)
                                .mapToObj(index -> testImage("https://assets.example/" + index + ".jpg",
                                        "image/jpeg"))
                                .toList())
                        .operator(OPERATOR)
                        .build()));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, tooMany.getErrorCode());
    }

    @Test
    @DisplayName("AT-043：文章下线后可恢复上线，未被引用的已下线文章可删除，被引用文章只可下线")
    void 文章恢复上线与删除门禁() {
        ExploreArticleView created = articleAppService.create(ExploreArticleCmd.builder()
                .sourceType("OFFICIAL")
                .title("可恢复上线文章")
                .summary("摘要")
                .body("<p>正文</p>")
                .operator(OPERATOR)
                .build());
        ExploreArticleView published = articleAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(created.getArticle().getArticleId()).operator(OPERATOR).build());
        assertEquals(ExploreArticleView.PUBLISH_STATE_PUBLISHED, published.getPublishState());

        ExploreArticleView offline = articleAppService.offline(ExploreContentPublishCmd.builder()
                .objectId(created.getArticle().getArticleId()).operator(OPERATOR).build());
        assertEquals(ExploreContentStatus.OFFLINE, offline.getArticle().getStatus());
        assertEquals(ExploreArticleView.PUBLISH_STATE_OFFLINE, offline.getPublishState());

        // 恢复上线：携带当前发布修订，不新建修订、不改写历史
        ExploreArticleView restored = articleAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(created.getArticle().getArticleId())
                .revisionId(published.getRevision().getRevisionId())
                .operator(OPERATOR)
                .build());
        assertEquals(ExploreContentStatus.PUBLISHED, restored.getArticle().getStatus());
        assertEquals(published.getRevision().getRevisionId(), restored.getArticle().getCurrentRevisionId());
        assertEquals(published.getRevision().getRevisionNo(), restored.getRevision().getRevisionNo());
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article_revision WHERE article_id = ?",
                Integer.class, created.getArticle().getArticleId()));
        assertEquals("PUBLISH", jdbcTemplate.queryForObject(
                "SELECT action FROM cms_explore_operation WHERE object_id = ? ORDER BY id DESC LIMIT 1",
                String.class, created.getArticle().getArticleId()));

        // 未被引用的已下线文章可物理删除（图片、修订、根实体一并清理）
        ExploreArticleView offlineAgain = articleAppService.offline(ExploreContentPublishCmd.builder()
                .objectId(created.getArticle().getArticleId()).operator(OPERATOR).build());
        assertTrue(offlineAgain.isDeletable(), "未被引用的文章可删除");
        articleAppService.delete(created.getArticle().getArticleId(),
                offlineAgain.getArticle().getLockVersion(), OPERATOR);
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article WHERE article_id = ?",
                Integer.class, created.getArticle().getArticleId()));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article_revision WHERE article_id = ?",
                Integer.class, created.getArticle().getArticleId()));
        assertEquals("DELETE_CONTENT", jdbcTemplate.queryForObject(
                "SELECT action FROM cms_explore_operation WHERE object_id = ? ORDER BY id DESC LIMIT 1",
                String.class, created.getArticle().getArticleId()));

        // 被卡片条目引用的文章不可删除，只能下线保留历史
        ExploreArticleView referenced = publishedArticle("被卡片引用文章", "<p>引用正文</p>");
        cardAppService.create(ExploreCardCmd.builder()
                .name("引用卡片")
                .images(List.of(testImage("https://assets.example/ref.png", "image/png")))
                .articleRevisionIds(List.of(referenced.getRevision().getRevisionId()))
                .operator(OPERATOR)
                .build());
        ExploreArticleView referencedOffline = articleAppService.offline(ExploreContentPublishCmd.builder()
                .objectId(referenced.getArticle().getArticleId()).operator(OPERATOR).build());
        assertFalse(referencedOffline.isDeletable(), "被卡片引用的文章不可删除");
        ExploreException refused = assertThrows(ExploreException.class,
                () -> articleAppService.delete(referenced.getArticle().getArticleId(),
                        referencedOffline.getArticle().getLockVersion(), OPERATOR));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, refused.getErrorCode());
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article WHERE article_id = ?",
                Integer.class, referenced.getArticle().getArticleId()));
    }

    @Test
    @DisplayName("AT-044：文章引用明细覆盖四类引用，页面草稿与已发布版本同时引用")
    void 文章引用明细四类覆盖() {
        ExploreArticleView article = publishedArticle("引用明细文章", "<p>正文</p>");
        ExploreArticleView otherArticle = publishedArticle("引用明细其他文章", "<p>其他</p>");
        ExploreCardView itemCard = publishedCard("条目卡片", List.of(article));
        publishedDirectCard("目标卡片", article);

        ExplorePageSaveCmd.Component cardWithTarget = ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.CARD_GRID.name())
                .sortNo(10)
                .config(Map.of("style", "ADAPTIVE_GRID"))
                .items(List.of(ExplorePageSaveCmd.Item.builder()
                        .itemType(ExploreItemType.CARD.name())
                        .refId(itemCard.getCard().getCardId())
                        .refRevisionId(itemCard.getRevision().getRevisionId())
                        .sortNo(10)
                        .target(articleTarget(article))
                        .build()))
                .build();
        ExplorePageSaveCmd.Component feed = feedComponent(List.of(article, otherArticle));
        savePage(0, List.of(cardWithTarget, feed));
        publishPage("req-cr011-refs", null, "IMMEDIATE", null, null);
        // 发布后保留版本 0 草稿：页面草稿与已发布版本同时引用同一文章
        savePage(pageAppService.getDraft(CHANNEL).getPage().getLockVersion(),
                List.of(cardWithTarget, feed));

        String articleId = article.getArticle().getArticleId();
        ExploreArticleView offline = articleAppService.offline(ExploreContentPublishCmd.builder()
                .objectId(articleId).operator(OPERATOR).build());

        ExploreArticleReferenceView view = articleAppService.references(articleId);
        assertEquals(articleId, view.getArticleId());
        assertEquals("OFFLINE", view.getPublishState());
        assertFalse(view.isDeletable());
        assertEquals(view.getReferenceCount(), view.getReferences().size());
        assertEquals(Set.of(ExploreArticleReferenceSourceType.PAGE_ITEM,
                        ExploreArticleReferenceSourceType.PAGE_TARGET,
                        ExploreArticleReferenceSourceType.CARD_ITEM,
                        ExploreArticleReferenceSourceType.CARD_TARGET),
                view.getReferences().stream().map(ExploreArticleReference::getSourceType)
                        .collect(Collectors.toSet()), "四类引用必须逐类命中");
        assertTrue(view.getReferences().stream().anyMatch(reference ->
                        reference.getSourceType() == ExploreArticleReferenceSourceType.PAGE_ITEM
                                && reference.isDraft() && reference.getPageVersion() == 0),
                "草稿页面必须命中并标记 draft=true");
        assertTrue(view.getReferences().stream().anyMatch(reference ->
                        reference.getSourceType() == ExploreArticleReferenceSourceType.PAGE_ITEM
                                && reference.isCurrent() && reference.getPageVersion() >= 1),
                "已发布且生效的页面必须标记 current=true");
        assertTrue(view.getReferences().stream().anyMatch(reference ->
                        reference.getSourceType() == ExploreArticleReferenceSourceType.PAGE_TARGET
                                && reference.getTargetType() == ExploreTargetType.ARTICLE
                                && reference.getChannelCode() != null
                                && reference.getChannelName() != null),
                "页面跳转目标必须携带频道与目标类型");
        assertTrue(view.getReferences().stream().anyMatch(reference ->
                        reference.getSourceType() == ExploreArticleReferenceSourceType.CARD_ITEM
                                && "条目卡片".equals(reference.getCardName())
                                && reference.getRevisionNo() != null
                                && reference.isCardCurrent()),
                "卡片条目必须携带卡片、修订号与当前发布修订标记");
        List<ExploreArticleReferenceSourceType> ordered = view.getReferences().stream()
                .map(ExploreArticleReference::getSourceType).toList();
        assertTrue(ordered.indexOf(ExploreArticleReferenceSourceType.PAGE_ITEM)
                < ordered.indexOf(ExploreArticleReferenceSourceType.PAGE_TARGET));
        assertTrue(ordered.indexOf(ExploreArticleReferenceSourceType.CARD_ITEM)
                < ordered.indexOf(ExploreArticleReferenceSourceType.CARD_TARGET));

        ExploreException refused = assertThrows(ExploreException.class,
                () -> articleAppService.delete(articleId, offline.getArticle().getLockVersion(), OPERATOR));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, refused.getErrorCode());
        assertEquals("105009", refused.getErrorCode().getCode());
        assertTrue(refused.getMessage().startsWith("文章被 " + view.getReferenceCount() + " 处引用："),
                refused.getMessage());
        assertTrue(refused.getMessage().contains("卡片「条目卡片」修订 1"), refused.getMessage());
        assertTrue(refused.getMessage().contains("页面 RECOMMEND"), refused.getMessage());
        assertTrue(refused.getMessage().length() <= 512, "105009 detail 不得超过 512 字符");
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article WHERE article_id = ?",
                Integer.class, articleId), "引用命中不得删除任何数据");
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article_revision WHERE article_id = ?",
                Integer.class, articleId));
    }

    @Test
    @DisplayName("AT-045/AT-046：已发布拒绝删除，FOR UPDATE 并发删除仅一次成功并级联清零")
    void 文章删除状态门禁与并发() throws Exception {
        ExploreArticleView created = articleAppService.create(ExploreArticleCmd.builder()
                .sourceType("OFFICIAL")
                .title("并发删除文章")
                .summary("摘要")
                .body("<p>正文</p>")
                .images(List.of(testImage("https://assets.example/del.png", "image/png")))
                .operator(OPERATOR)
                .build());
        String articleId = created.getArticle().getArticleId();
        ExploreArticleView published = articleAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(articleId).operator(OPERATOR).build());
        String revisionId = published.getRevision().getRevisionId();

        ExploreException blocked = assertThrows(ExploreException.class,
                () -> articleAppService.delete(articleId, published.getArticle().getLockVersion(), OPERATOR));
        assertEquals("105009", blocked.getErrorCode().getCode());
        assertTrue(blocked.getMessage().contains("请先下线后再删除"));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article WHERE article_id = ?",
                Integer.class, articleId), "状态门禁不得删除任何数据");

        ExploreArticleView offline = articleAppService.offline(ExploreContentPublishCmd.builder()
                .objectId(articleId).operator(OPERATOR).build());
        int lockVersion = offline.getArticle().getLockVersion();
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article_image WHERE article_revision_id = ?",
                Integer.class, revisionId));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger refused = new AtomicInteger();
        try {
            List<Future<?>> futures = List.of(
                    pool.submit(() -> attemptDelete(articleId, lockVersion, success, refused)),
                    pool.submit(() -> attemptDelete(articleId, lockVersion, success, refused)));
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, success.get(), "FOR UPDATE 下并发删除仅一次成功");
        assertEquals(1, refused.get(), "另一个并发删除必须被拒绝");
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article WHERE article_id = ?",
                Integer.class, articleId));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article_revision WHERE article_id = ?",
                Integer.class, articleId));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cms_explore_article_image WHERE article_revision_id = ?",
                Integer.class, revisionId));
        assertEquals("DELETE_CONTENT", jdbcTemplate.queryForObject(
                "SELECT action FROM cms_explore_operation WHERE object_id = ? ORDER BY id DESC LIMIT 1",
                String.class, articleId));
    }

    private void attemptDelete(String articleId, int lockVersion, AtomicInteger success, AtomicInteger refused) {
        try {
            articleAppService.delete(articleId, lockVersion, OPERATOR);
            success.incrementAndGet();
        } catch (ExploreException exception) {
            refused.incrementAndGet();
        }
    }

    @Test
    @DisplayName("同类卡片组件可多次添加，同卡片不同样式与多文章流独立翻页生效")
    void 同类组件多次与卡片样式() {
        ExploreArticleView article = publishedArticle("多组件文章", "<p>正文</p>");
        ExploreArticleView secondFeedArticleOne = publishedArticle("第二文章流一", "<p>正文一</p>");
        ExploreArticleView secondFeedArticleTwo = publishedArticle("第二文章流二", "<p>正文二</p>");
        ExploreCardView card = publishedCard("多组件卡片", List.of(article));

        ExplorePageSaveCmd.Component cardScroll = ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.CARD_GRID.name())
                .sortNo(10)
                .config(Map.of("title", "横滑卡片", "style", "HORIZONTAL_SCROLL"))
                .items(List.of(item(ExploreItemType.CARD, card.getCard().getCardId(),
                        card.getRevision().getRevisionId(), 10)))
                .build();
        ExplorePageSaveCmd.Component cardText = ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.CARD_GRID.name())
                .sortNo(20)
                .config(Map.of("title", "图文卡片", "style", "IMAGE_TEXT_LIST"))
                .items(List.of(item(ExploreItemType.CARD, card.getCard().getCardId(),
                        card.getRevision().getRevisionId(), 10)))
                .build();
        ExplorePageSaveCmd.Component feedOne = ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.ARTICLE_FEED.name())
                .sortNo(30)
                .config(Map.of("title", "推荐阅读"))
                .items(List.of(item(ExploreItemType.ARTICLE, article.getArticle().getArticleId(),
                        article.getRevision().getRevisionId(), 10)))
                .build();
        ExplorePageSaveCmd.Component feedTwo = ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.ARTICLE_FEED.name())
                .sortNo(40)
                .config(Map.of("title", "更多内容"))
                .items(List.of(
                        item(ExploreItemType.ARTICLE, secondFeedArticleOne.getArticle().getArticleId(),
                                secondFeedArticleOne.getRevision().getRevisionId(), 10),
                        item(ExploreItemType.ARTICLE, secondFeedArticleTwo.getArticle().getArticleId(),
                                secondFeedArticleTwo.getRevision().getRevisionId(), 20)))
                .build();
        savePage(0, List.of(cardScroll, cardText, feedOne, feedTwo));
        publishPage("req-multi-components", null, "IMMEDIATE", null, null);

        ExplorePageView page = mobileQueryAppService.currentPage(CHANNEL, 1);
        assertEquals(4, page.getComponents().size());
        List<ExploreComponentView> cards = page.getComponents().stream()
                .filter(component -> "CARD_GRID".equals(component.getType())).toList();
        assertEquals(2, cards.size());
        assertEquals("HORIZONTAL_SCROLL", cards.get(0).getConfig().get("style"));
        assertEquals("横滑卡片", cards.get(0).getConfig().get("title"));
        assertEquals("IMAGE_TEXT_LIST", cards.get(1).getConfig().get("style"));
        List<ExploreComponentView> feeds = page.getComponents().stream()
                .filter(component -> "ARTICLE_FEED".equals(component.getType())).toList();
        assertEquals(2, feeds.size());
        ExploreComponentView secondFeed = feeds.get(1);
        assertTrue(secondFeed.isHasMore());
        assertNotNull(secondFeed.getNextCursor());

        Map<String, Object> secondFeedNextPage = mobileQueryAppService.articleFeed(CHANNEL,
                secondFeed.getComponentId(), page.getReleaseId(), secondFeed.getNextCursor(), 1);
        assertEquals(secondFeed.getComponentId(), secondFeedNextPage.get("componentId"));
        assertEquals(1, ((List<?>) secondFeedNextPage.get("items")).size());
        assertFalse((Boolean) secondFeedNextPage.get("hasMore"));

        ExploreException invalidComponent = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.articleFeed(CHANNEL, cards.get(0).getComponentId(),
                        page.getReleaseId(), null, 1));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, invalidComponent.getErrorCode());
        assertEquals(4, pageAppService.getDraft(CHANNEL).getComponents().size());
    }

    @Test
    @DisplayName("AT-014：页面草稿乐观锁冲突不静默覆盖")
    void 页面草稿乐观锁() {
        ExploreArticleView article = publishedArticle("文章", "<p>正文</p>");
        ExplorePageData first = savePage(0, List.of(feedComponent(List.of(article))));
        assertEquals(1, first.getPage().getLockVersion());
        ExploreException conflict = assertThrows(ExploreException.class,
                () -> savePage(0, List.of(feedComponent(List.of(article)))));
        assertEquals(ExploreErrorCode.EXPLORE_VERSION_CONFLICT, conflict.getErrorCode());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> pageItemSnapshot() {
        ExplorePageView page = mobileQueryAppService.currentPage(CHANNEL, 10);
        ExploreComponentView cards = page.getComponents().stream()
                .filter(component -> "CARD_GRID".equals(component.getType())).findFirst().orElseThrow();
        return (Map<String, Object>) cards.getItems().get(0);
    }

    private ExploreImage testImage(String url, String mime) {
        return ExploreImage.builder()
                .url(url)
                .width(1200)
                .height(800)
                .mime(mime)
                .size(1024L)
                .build();
    }

    private ExploreArticleView publishedArticle(String title, String body) {
        ExploreArticleView created = articleAppService.create(ExploreArticleCmd.builder()
                .sourceType("OFFICIAL")
                .title(title)
                .summary(title + "摘要")
                .body(body)
                .operator(OPERATOR)
                .build());
        return articleAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(created.getArticle().getArticleId())
                .operator(OPERATOR)
                .build());
    }

    private ExploreCardView publishedCard(String name, List<ExploreArticleView> articles) {
        List<String> revisionIds = articles.stream()
                .map(article -> article.getRevision().getRevisionId()).toList();
        ExploreCardView created = cardAppService.create(ExploreCardCmd.builder()
                .name(name)
                .summary(name + "摘要")
                .images(List.of(testImage("https://assets.example/card1.png", "image/png"),
                        testImage("https://assets.example/card2.png", "image/png")))
                .articleRevisionIds(revisionIds)
                .operator(OPERATOR)
                .build());
        return cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(created.getCard().getCardId())
                .operator(OPERATOR)
                .build());
    }

    private ExploreCardView publishedDirectCard(String name, ExploreArticleView article) {
        ExploreCardView created = cardAppService.create(ExploreCardCmd.builder()
                .name(name)
                .summary(name + "摘要")
                .images(List.of(testImage("https://assets.example/direct.png", "image/png")))
                .target(articleTarget(article))
                .articleRevisionIds(List.of())
                .operator(OPERATOR)
                .build());
        return cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(created.getCard().getCardId())
                .operator(OPERATOR)
                .build());
    }

    private ExploreTarget articleTarget(ExploreArticleView article) {
        return ExploreTarget.builder()
                .type(ExploreTargetType.ARTICLE)
                .refId(article.getArticle().getArticleId())
                .revisionId(article.getRevision().getRevisionId())
                .build();
    }

    @Test
    @DisplayName("AT-034：社区组件零条目、实时首屏、游标翻页、offset 群组与降级")
    void 社区组件编排与读取() {
        ExploreCardView card = publishedCard("页面卡片",
                List.of(publishedArticle("文章1", "<p>正文1</p>")));
        savePage(0, List.of(
                cardComponent(card, "ADAPTIVE_GRID", 10),
                communityFeedComponent("hot", 20),
                communityGroupComponent("CAR_FRIEND", 30)));

        assertEquals(0, jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM cms_explore_page_item i"
                                + " JOIN cms_explore_page_component c ON c.component_id = i.component_id"
                                + " WHERE c.component_type IN ('COMMUNITY_FEED','COMMUNITY_GROUP')",
                        Integer.class),
                "社区组件必须零条目（INV-027）");

        when(communityGateway.fetchFeed(eq("hot"), isNull(), anyInt()))
                .thenReturn(feedPage(3, "inner-1", true));
        when(communityGateway.fetchGroups(eq("CAR_FRIEND"), eq(0), anyInt()))
                .thenReturn(groupPage(10, 23, 0));

        publishPage("req-community-1", null, "IMMEDIATE", null, null);
        ExplorePageView page = mobileQueryAppService.currentPage(CHANNEL, 10);
        assertEquals(3, page.getComponents().size(), "社区组件与卡片组件可同页混排");

        ExploreComponentView communityFeed = page.getComponents().stream()
                .filter(component -> "COMMUNITY_FEED".equals(component.getType()))
                .findFirst().orElseThrow();
        assertEquals("hot", communityFeed.getConfig().get("sort"));
        assertFalse(communityFeed.isUnavailable());
        assertEquals(3, communityFeed.getItems().size());
        assertNotNull(communityFeed.getNextCursor());
        Map<String, Object> post = communityFeed.getItems().get(0);
        assertEquals("POST", post.get("itemType"));
        assertEquals("POST", ((Map<?, ?>) post.get("target")).get("type"));
        assertEquals(2, post.get("imageCount"));
        assertEquals("作者0", post.get("authorName"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> topicRefs = (List<Map<String, Object>>) post.get("topicRefs");
        assertEquals(2, topicRefs.size());
        assertEquals("t_01", topicRefs.get(0).get("topicId"));
        assertEquals("车友", topicRefs.get(0).get("name"));
        assertEquals("", topicRefs.get(1).get("topicId"));
        assertTrue(topicRefs.get(1).containsKey("name"));
        assertNull(topicRefs.get(1).get("name"));

        ExploreComponentView communityGroup = page.getComponents().stream()
                .filter(component -> "COMMUNITY_GROUP".equals(component.getType()))
                .findFirst().orElseThrow();
        assertEquals(23L, communityGroup.getTotal());
        assertTrue(communityGroup.isHasMore());
        assertEquals("GROUP", ((Map<?, ?>) communityGroup.getItems().get(0).get("target")).get("type"));

        when(communityGateway.fetchFeed(eq("hot"), eq("inner-1"), anyInt()))
                .thenReturn(feedPage(2, "inner-2", false));
        Map<String, Object> nextPage = mobileQueryAppService.communityFeed(CHANNEL,
                communityFeed.getComponentId(), page.getReleaseId(),
                communityFeed.getNextCursor(), 10);
        assertEquals(Boolean.FALSE, nextPage.get("hasMore"));
        assertEquals(2, ((List<?>) nextPage.get("items")).size());

        ExploreException wrongType = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.communityFeed(CHANNEL,
                        communityGroup.getComponentId(), page.getReleaseId(), null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, wrongType.getErrorCode());

        ExploreException releaseChanged = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.communityFeed(CHANNEL,
                        communityFeed.getComponentId(), "er_old", null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_RELEASE_CHANGED, releaseChanged.getErrorCode());

        when(communityGateway.fetchGroups(eq("CAR_FRIEND"), eq(1), anyInt()))
                .thenReturn(groupPage(10, 23, 1));
        Map<String, Object> groups = mobileQueryAppService.communityGroups(CHANNEL,
                communityGroup.getComponentId(), page.getReleaseId(), 1, 10);
        assertEquals(23L, groups.get("total"));
        assertEquals(1, groups.get("page"));

        when(communityGateway.fetchFeed(eq("hot"), any(), anyInt()))
                .thenThrow(new ExploreException(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, "down"));
        when(communityGateway.fetchGroups(eq("CAR_FRIEND"), anyInt(), anyInt()))
                .thenThrow(new ExploreException(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, "down"));

        ExplorePageView degraded = mobileQueryAppService.currentPage(CHANNEL, 10);
        ExploreComponentView degradedFeed = degraded.getComponents().stream()
                .filter(component -> "COMMUNITY_FEED".equals(component.getType()))
                .findFirst().orElseThrow();
        assertTrue(degradedFeed.isUnavailable(), "社区不可用时组件级降级");
        assertEquals(List.of(), degradedFeed.getItems());
        ExploreComponentView cardInDegraded = degraded.getComponents().stream()
                .filter(component -> "CARD_GRID".equals(component.getType()))
                .findFirst().orElseThrow();
        assertFalse(cardInDegraded.getItems().isEmpty(), "社区降级不得影响其余组件");

        ExploreException pageFailure = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.communityFeed(CHANNEL,
                        communityFeed.getComponentId(), page.getReleaseId(), null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, pageFailure.getErrorCode(),
                "翻页失败必须 105016，不得伪造末页");
    }

    @Test
    @DisplayName("AT-041：活动列表组件零条目、首页实时内容、页码物理分页、maxItems 与定位校验")
    void 活动列表组件编排与读取() {
        Instant now = Instant.now();
        String upcoming = publishActivity("未开始活动", now.plusSeconds(3600), now.plusSeconds(7200));
        String ongoing = publishActivity("进行中活动", now.minusSeconds(600), now.plusSeconds(3600));
        String ended = publishActivity("已结束活动", now.minusSeconds(7200), now.minusSeconds(3600));
        String offline = publishActivity("已下线活动", now.minusSeconds(600), now.plusSeconds(3600));
        // 已下线活动：不得出现在活动列表（INV-036）
        activityAppService.offline(offline, activityAppService.view(offline).getLockVersion(), OPERATOR);

        ExploreCardView card = publishedCard("页面卡片",
                List.of(publishedArticle("文章1", "<p>正文1</p>")));
        savePage(0, List.of(
                cardComponent(card, "ADAPTIVE_GRID", 10),
                activityFeedComponent(2, 20)));

        assertEquals(0, jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM cms_explore_page_item i"
                                + " JOIN cms_explore_page_component c ON c.component_id = i.component_id"
                                + " WHERE c.component_type = 'ACTIVITY_FEED'",
                        Integer.class),
                "活动列表组件必须零条目（INV-034）");

        when(interactionService.counts(eq("ACTIVITY"), any()))
                .thenReturn(List.of(new net.hwyz.iov.cloud.mkt.comm.api.vo.response.InteractionCountResponse(
                        ongoing, 9L, 4L)));

        publishPage("req-activity-feed-1", null, "IMMEDIATE", null, null);
        ExplorePageView page = mobileQueryAppService.currentPage(CHANNEL, 10);
        assertEquals(2, page.getComponents().size(), "活动列表与卡片组件可同页混排");

        ExploreComponentView activity = page.getComponents().stream()
                .filter(component -> "ACTIVITY_FEED".equals(component.getType()))
                .findFirst().orElseThrow();
        assertEquals(2, activity.getItems().size(), "首屏受 maxItems 约束");
        assertEquals(2L, activity.getTotal().longValue(), "total 为实时未结束活动数（含未开始）");
        assertFalse(activity.isHasMore(), "首屏条数等于 total 时无更多");
        assertFalse(activity.isUnavailable(), "列表数据源为 CMS 自身，无组件级降级");
        List<String> activityIds = activity.getItems().stream()
                .map(item -> String.valueOf(item.get("activityId"))).toList();
        assertTrue(activityIds.contains(upcoming), "未开始活动必须出现");
        assertTrue(activityIds.contains(ongoing), "进行中活动必须出现");
        assertFalse(activityIds.contains(ended), "已结束活动不得出现（INV-036）");
        assertFalse(activityIds.contains(offline), "已下线活动不得出现");
        assertEquals(ongoing, activityIds.get(0), "按 startAt ASC 稳定排序（进行中在前）");
        assertEquals(upcoming, activityIds.get(1), "按 startAt ASC 稳定排序（未开始在后）");

        Map<String, Object> ongoingItem = activity.getItems().get(0);
        assertEquals("ONGOING", ongoingItem.get("phase"));
        assertEquals(9L, ongoingItem.get("likeCount"));
        assertEquals(4L, ongoingItem.get("commentCount"));
        assertEquals(false, ongoingItem.get("interactionsUnavailable"));
        assertNotNull(((Map<?, ?>) ongoingItem.get("cover")).get("url"));
        assertEquals("ACTIVITY", ((Map<?, ?>) ongoingItem.get("target")).get("type"));
        assertEquals(ongoing, ((Map<?, ?>) ongoingItem.get("target")).get("activityId"));

        Map<String, Object> upcomingItem = activity.getItems().get(1);
        assertEquals("UPCOMING", upcomingItem.get("phase"));
        assertNotNull(upcomingItem.get("startAt"));
        assertNotNull(upcomingItem.get("endAt"));
        assertEquals("上海", upcomingItem.get("regionText"));

        Map<String, Object> firstPage = mobileQueryAppService.activityFeed(CHANNEL,
                activity.getComponentId(), page.getReleaseId(), 0, 1);
        assertEquals(2L, firstPage.get("total"));
        assertEquals(1, ((List<?>) firstPage.get("items")).size());
        assertEquals(Boolean.TRUE, firstPage.get("hasMore"));
        Map<String, Object> secondPage = mobileQueryAppService.activityFeed(CHANNEL,
                activity.getComponentId(), page.getReleaseId(), 1, 1);
        assertEquals(Boolean.FALSE, secondPage.get("hasMore"));
        assertEquals(upcoming, ((List<Map<String, Object>>) secondPage.get("items"))
                .get(0).get("activityId"));

        ExploreException wrongType = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.activityFeed(CHANNEL,
                        page.getComponents().get(0).getComponentId(), page.getReleaseId(), 0, 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, wrongType.getErrorCode());

        ExploreException releaseChanged = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.activityFeed(CHANNEL, activity.getComponentId(),
                        "er_old", 0, 10));
        assertEquals(ExploreErrorCode.EXPLORE_RELEASE_CHANGED, releaseChanged.getErrorCode());

        // 实时生效：下线活动不再需要重新发布页面
        activityAppService.offline(ongoing,
                activityAppService.view(ongoing).getLockVersion(), OPERATOR);
        ExplorePageView refreshed = mobileQueryAppService.currentPage(CHANNEL, 10);
        ExploreComponentView refreshedActivity = refreshed.getComponents().stream()
                .filter(component -> "ACTIVITY_FEED".equals(component.getType()))
                .findFirst().orElseThrow();
        assertEquals(1L, refreshedActivity.getTotal().longValue(), "下线后实时生效，无需重新发布页面（INV-035）");
        assertFalse(refreshedActivity.isHasMore());

        // 计数不可用降级：仍返回完整内容，计数为 null 且显式标记
        when(interactionService.counts(eq("ACTIVITY"), any()))
                .thenThrow(new IllegalStateException("mkt-comm down"));
        ExploreComponentView degraded = mobileQueryAppService.currentPage(CHANNEL, 10).getComponents()
                .stream().filter(component -> "ACTIVITY_FEED".equals(component.getType()))
                .findFirst().orElseThrow();
        assertEquals(1, degraded.getItems().size());
        assertNull(degraded.getItems().get(0).get("likeCount"));
        assertEquals(true, degraded.getItems().get(0).get("interactionsUnavailable"));
        assertFalse(degraded.isUnavailable());

        // 真实空列表：不标记 unavailable，hasMore=false
        activityAppService.offline(upcoming,
                activityAppService.view(upcoming).getLockVersion(), OPERATOR);
        ExploreComponentView empty = mobileQueryAppService.currentPage(CHANNEL, 10).getComponents()
                .stream().filter(component -> "ACTIVITY_FEED".equals(component.getType()))
                .findFirst().orElseThrow();
        assertEquals(List.of(), empty.getItems());
        assertEquals(0L, empty.getTotal().longValue());
        assertFalse(empty.isHasMore());
        assertFalse(empty.isUnavailable());
        assertEquals(false, empty.toView().get("hasMore"));
    }

    private ExplorePageSaveCmd.Component activityFeedComponent(int maxItems, int sortNo) {
        Map<String, Object> config = new java.util.LinkedHashMap<>();
        config.put("style", "ADAPTIVE_GRID");
        config.put("columns", 4);
        config.put("maxItems", maxItems);
        config.put("title", "活动");
        return ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.ACTIVITY_FEED.name())
                .sortNo(sortNo)
                .config(config)
                .items(List.of())
                .build();
    }

    private String publishActivity(String title, Instant startAt, Instant endAt) {
        ActivityCmd cmd = ActivityCmd.builder()
                .title(title)
                .summary(title + "摘要")
                .regionText("上海")
                .startAt(startAt)
                .endAt(endAt)
                .commentable(true)
                .likeable(true)
                .body("<p>正文</p>")
                .images(List.of(ExploreImage.builder().url("https://assets.example/activity.png")
                        .width(1200).height(600).mime("image/png").size(1024L).build()))
                .operator(OPERATOR)
                .build();
        ActivityView draft = activityAppService.create(cmd);
        ActivityView published = activityAppService.publish(ActivityPublishCmd.builder()
                .activityId(draft.getActivityId())
                .requestId("req-" + draft.getActivityId())
                .lockVersion(draft.getLockVersion())
                .operator(OPERATOR)
                .build());
        return published.getActivityId();
    }

    private ExplorePageSaveCmd.Component communityFeedComponent(String sort, int sortNo) {
        Map<String, Object> config = new java.util.LinkedHashMap<>();
        config.put("sort", sort);
        config.put("title", "社区热帖");
        return ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.COMMUNITY_FEED.name())
                .sortNo(sortNo)
                .config(config)
                .items(List.of())
                .build();
    }

    private ExplorePageSaveCmd.Component communityGroupComponent(String groupType, int sortNo) {
        Map<String, Object> config = new java.util.LinkedHashMap<>();
        config.put("groupType", groupType);
        config.put("columns", 3);
        return ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.COMMUNITY_GROUP.name())
                .sortNo(sortNo)
                .config(config)
                .items(List.of())
                .build();
    }

    private ExploreCommunityFeedPage feedPage(int count, String nextCursor, boolean hasMore) {
        List<ExploreCommunityPost> posts = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            posts.add(ExploreCommunityPost.builder()
                    .postId("p_" + index)
                    .userId("u_01")
                    .authorName("作者" + index)
                    .authorAvatarUrl("https://assets.example/u.png")
                    .content("正文")
                    .images(List.of(
                            ExploreImage.builder().url("https://assets.example/1.png").build(),
                            ExploreImage.builder().url("https://assets.example/2.png").build()))
                    .topics(List.of("车友"))
                    .topicRefs(List.of(
                            ExploreTopicRef.builder().topicId("t_01").name("车友").build(),
                            ExploreTopicRef.builder().topicId("").name(null).build()))
                    .groupId("")
                    .createdAt(Instant.parse("2026-12-08T01:00:00Z"))
                    .build());
        }
        return ExploreCommunityFeedPage.builder()
                .items(posts)
                .nextCursor(nextCursor)
                .hasMore(hasMore)
                .build();
    }

    private ExploreCommunityGroupPage groupPage(int count, long total, int page) {
        List<ExploreCommunityGroup> groups = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            groups.add(ExploreCommunityGroup.builder()
                    .groupId("g_" + index)
                    .name("群组" + index)
                    .groupType("CAR_FRIEND")
                    .avatar("https://assets.example/g.png")
                    .memberCount(10)
                    .build());
        }
        return ExploreCommunityGroupPage.builder()
                .items(groups)
                .total(total)
                .page(page)
                .size(10)
                .build();
    }

    private ExplorePageData savePage(int lockVersion, List<ExplorePageSaveCmd.Component> components) {
        return pageAppService.save(ExplorePageSaveCmd.builder()
                .channelCode(CHANNEL)
                .lockVersion(lockVersion)
                .components(components)
                .operator(OPERATOR)
                .build());
    }

    private ExplorePublishResult publishPage(String requestId, String expectedReleaseId,
                                              String publishType, Instant effectiveAt, Instant expireAt) {
        return publishAppService.publish(ExplorePagePublishCmd.builder()
                .channelCode(CHANNEL)
                .requestId(requestId)
                .expectedReleaseId(expectedReleaseId)
                .publishType(publishType)
                .effectiveAt(effectiveAt)
                .expireAt(expireAt)
                .operator(OPERATOR)
                .build());
    }

    private ExplorePageSaveCmd.Component cardComponent(ExploreCardView card, String style, int sortNo) {
        return cardComponent(card, style, sortNo, Map.of());
    }

    private ExplorePageSaveCmd.Component cardComponent(ExploreCardView card, String style, int sortNo,
                                                       Map<String, Object> extraConfig) {
        Map<String, Object> config = new java.util.LinkedHashMap<>(extraConfig);
        config.put("style", style);
        return ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.CARD_GRID.name())
                .sortNo(sortNo)
                .config(config)
                .items(List.of(item(ExploreItemType.CARD, card.getCard().getCardId(),
                        card.getRevision().getRevisionId(), 10)))
                .build();
    }

    private ExplorePageSaveCmd.Component feedComponent(List<ExploreArticleView> articles) {
        List<ExplorePageSaveCmd.Item> items = new ArrayList<>();
        int sortNo = 10;
        for (ExploreArticleView article : articles) {
            items.add(item(ExploreItemType.ARTICLE, article.getArticle().getArticleId(),
                    article.getRevision().getRevisionId(), sortNo));
            sortNo += 10;
        }
        return ExplorePageSaveCmd.Component.builder()
                .type(ExploreComponentType.ARTICLE_FEED.name())
                .sortNo(30)
                .items(items)
                .build();
    }

    private ExplorePageSaveCmd.Item item(ExploreItemType type, String refId, String revisionId, int sortNo) {
        return ExplorePageSaveCmd.Item.builder()
                .itemType(type.name())
                .refId(refId)
                .refRevisionId(revisionId)
                .sortNo(sortNo)
                .build();
    }

    private int countTable(String table) throws Exception {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                             + "AND table_name = ?")) {
            statement.setString(1, table);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                return resultSet.getInt(1);
            }
        }
    }

    private int countIndex(String table, String index) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics"
                        + " WHERE table_schema = DATABASE() AND table_name = ? AND index_name = ?",
                Integer.class, table, index);
        return count == null ? 0 : count;
    }

    @SpringBootConfiguration
    @ImportAutoConfiguration({
            DataSourceAutoConfiguration.class,
            DataSourceTransactionManagerAutoConfiguration.class,
            JdbcTemplateAutoConfiguration.class,
            TransactionAutoConfiguration.class,
            MybatisPlusAutoConfiguration.class,
            MybatisPlusLanguageDriverAutoConfiguration.class,
            FlywayAutoConfiguration.class,
            com.github.pagehelper.autoconfigure.PageHelperAutoConfiguration.class
    })
    @ComponentScan(basePackages = "net.hwyz.iov.cloud.mkt.cms.service",
            excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = CmsApplication.class))
    @Import({MyBatisPlusConfig.class, MyBatisMetaObjectHandler.class})
    @MapperScan("net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper")
    static class TestApplication {
    }
}
