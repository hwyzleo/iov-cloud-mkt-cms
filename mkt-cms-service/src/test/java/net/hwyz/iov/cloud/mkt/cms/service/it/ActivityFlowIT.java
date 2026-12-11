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
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreTargetAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityException;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ActivityInteractionGateway;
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
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 活动内容子域真实 MySQL 集成测试（MKT-CMS-DSN-CR-008 / AT-036～AT-039）。
 * <p>
 * 执行方式（需要本地或 CI MySQL）：
 * <pre>
 * mvn test -Dit.mysql.password=&lt;password&gt; [-Dit.mysql.username=root] \
 *          [-Dit.mysql.host=127.0.0.1] [-Dit.mysql.db=db_cms_activity_it]
 * </pre>
 * 未提供密码时显式跳过（不伪造通过）。
 *
 * @author hwyz_leo
 */
@EnabledIfSystemProperty(named = "it.mysql.password", matches = ".+")
@SpringBootTest(classes = ActivityFlowIT.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.cloud.nacos.config.enabled=false",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.datasource.url=jdbc:mysql://${it.mysql.host:127.0.0.1}:3306/${it.mysql.db:db_cms_activity_it}"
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
class ActivityFlowIT {

    private static final String OPERATOR = "tester";

    @Autowired
    private ActivityAppService activityAppService;

    @Autowired
    private ExploreTargetAppService targetAppService;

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
    private net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunitySearchGateway communitySearchGateway;
    @MockBean
    private net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreUserSearchGateway userSearchGateway;

    @BeforeEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM cms_activity_operation");
        jdbcTemplate.update("DELETE FROM cms_activity_image");
        jdbcTemplate.update("DELETE FROM cms_activity_revision");
        jdbcTemplate.update("DELETE FROM cms_activity");
        when(interactionGateway.counts(any()))
                .thenReturn(ActivityInteractionCountsResult.available(Map.of()));
    }

    @Test
    @DisplayName("AT-036：V1.1.8 建表/唯一键/索引落地，草稿保存正文、图集与内容哈希")
    void 迁移与草稿保存() {
        assertEquals(1, countTable("cms_activity"));
        assertEquals(1, countTable("cms_activity_revision"));
        assertEquals(1, countTable("cms_activity_image"));
        assertEquals(1, countTable("cms_activity_operation"));
        assertEquals(1, countIndex("cms_activity_revision", "uk_activity_revision_request_id"));
        assertEquals(1, countIndex("cms_activity_image", "uk_activity_image_sort"));
        assertEquals(1, countColumn("cms_activity_revision", "summary"));
        assertEquals("YES", jdbcTemplate.queryForObject(
                "SELECT is_nullable FROM information_schema.columns WHERE table_schema = DATABASE()"
                        + " AND table_name = 'cms_activity' AND column_name = 'status'", String.class));

        ActivityView view = activityAppService.create(cmd("上海", Instant.now().plusSeconds(3600),
                Instant.now().plusSeconds(7200), 2, "12/20 上海站"));
        assertNotNull(view.getDraft());
        assertNull(view.getPublished());
        assertEquals("UNPUBLISHED", view.getPublishState());
        assertEquals("上海", view.getDraft().getRegionText());
        assertEquals("12/20 上海站", view.getDraft().getSummary());
        assertEquals(2, view.getDraft().getImages().size());
        assertEquals(64, view.getDraft().getContentHash().length());
        assertEquals(2, count("SELECT COUNT(*) FROM cms_activity_image WHERE activity_revision_id = ?",
                view.getDraft().getRevisionId()));
        assertEquals(1, count("SELECT COUNT(*) FROM cms_activity_operation WHERE activity_id = ?",
                view.getActivityId()));

        ActivityCmd invalid = cmd("上海", Instant.now().plusSeconds(7200),
                Instant.now().plusSeconds(3600), 1, null);
        ActivityException exception = assertThrows(ActivityException.class,
                () -> activityAppService.create(invalid));
        assertEquals(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT.getCode(),
                exception.getErrorCode().getCode());
    }

    @Test
    @DisplayName("AT-037：发布切换当前指针并写审计，重复 requestId 幂等，旧前提与乐观锁冲突")
    void 发布与幂等并发() {
        ActivityView draft = activityAppService.create(cmd("上海", Instant.now().plusSeconds(3600),
                Instant.now().plusSeconds(7200), 1, null));
        ActivityView published = activityAppService.publish(ActivityPublishCmd.builder()
                .activityId(draft.getActivityId())
                .requestId("req-1")
                .lockVersion(draft.getLockVersion())
                .operator(OPERATOR)
                .build());
        assertEquals(ExploreContentStatus.PUBLISHED, published.getStatus());
        assertEquals("PUBLISHED", published.getPublishState());
        assertNotNull(published.getPublished());
        assertNull(published.getDraft());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_activity_operation"
                + " WHERE activity_id = ? AND action = 'PUBLISH_ACTIVITY'", draft.getActivityId()));

        ActivityView replay = activityAppService.publish(ActivityPublishCmd.builder()
                .activityId(draft.getActivityId())
                .requestId("req-1")
                .lockVersion(draft.getLockVersion())
                .operator(OPERATOR)
                .build());
        assertEquals(published.getPublished().getRevisionId(), replay.getPublished().getRevisionId());

        ActivityView second = activityAppService.update(cmdFor(draft.getActivityId(), "上海",
                Instant.now().plusSeconds(3600), Instant.now().plusSeconds(7200), 1, null,
                replay.getLockVersion()));
        ActivityException stale = assertThrows(ActivityException.class,
                () -> activityAppService.publish(ActivityPublishCmd.builder()
                        .activityId(second.getActivityId())
                        .requestId("req-2")
                        .lockVersion(second.getLockVersion())
                        .expectedCurrentRevisionId(null)
                        .operator(OPERATOR)
                        .build()));
        assertEquals(ActivityErrorCode.ACTIVITY_PUBLISH_CONFLICT.getCode(),
                stale.getErrorCode().getCode());

        ActivityException lock = assertThrows(ActivityException.class,
                () -> activityAppService.offline(second.getActivityId(), second.getLockVersion() + 5, OPERATOR));
        assertEquals(ActivityErrorCode.ACTIVITY_VERSION_CONFLICT.getCode(),
                lock.getErrorCode().getCode());
    }

    @Test
    @DisplayName("AT-038：列表含未开始不含已结束，详情对已结束可读，下线后不可读，计数降级 null")
    void 手机读取与降级() {
        Instant now = Instant.now();
        ActivityView upcoming = publishNew(cmd("上海", now.plusSeconds(3600), now.plusSeconds(7200), 1, null));
        ActivityView ongoing = publishNew(cmd("北京", now.minusSeconds(600), now.plusSeconds(3600), 1, null));
        ActivityView ended = publishNew(cmd("广州", now.minusSeconds(7200), now.minusSeconds(3600), 1, null));

        List<ActivityView> list = activityAppService.mobileList(null);
        List<String> ids = list.stream().map(ActivityView::getActivityId).toList();
        assertTrue(ids.contains(upcoming.getActivityId()));
        assertTrue(ids.contains(ongoing.getActivityId()));
        assertFalse(ids.contains(ended.getActivityId()));
        assertEquals(ActivityPhase.UPCOMING, activityAppService.mobileDetail(upcoming.getActivityId()).getPhase());
        assertEquals(ActivityPhase.ENDED, activityAppService.mobileDetail(ended.getActivityId()).getPhase());
        assertEquals("北京", list.get(0).getPublished().getRegionText());

        when(interactionGateway.counts(any())).thenReturn(ActivityInteractionCountsResult.unavailable());
        ActivityView degraded = activityAppService.mobileDetail(ongoing.getActivityId());
        assertNull(degraded.getLikeCount());
        assertNull(degraded.getCommentCount());
        assertTrue(degraded.isInteractionsUnavailable());

        when(interactionGateway.counts(any())).thenReturn(ActivityInteractionCountsResult.available(
                Map.of(ongoing.getActivityId(), new ActivityInteractionCounts(ongoing.getActivityId(), 9, 4))));
        ActivityView counted = activityAppService.mobileDetail(ongoing.getActivityId());
        assertEquals(9L, counted.getLikeCount());
        assertEquals(4L, counted.getCommentCount());

        activityAppService.offline(ongoing.getActivityId(),
                activityAppService.view(ongoing.getActivityId()).getLockVersion(), OPERATOR);
        assertEquals("OFFLINE",
                activityAppService.view(ongoing.getActivityId()).getPublishState());
        ActivityException offline = assertThrows(ActivityException.class,
                () -> activityAppService.mobileDetail(ongoing.getActivityId()));
        assertEquals(ActivityErrorCode.ACTIVITY_NOT_FOUND.getCode(), offline.getErrorCode().getCode());
        assertFalse(activityAppService.mobileList(null).stream()
                .anyMatch(view -> view.getActivityId().equals(ongoing.getActivityId())));
    }

    @Test
    @DisplayName("AT-039：目标状态仅看已发布+未下线+开关；卡片 ACTIVITY 目标校验与下线后拒绝")
    void 互动目标状态与卡片目标() {
        Instant now = Instant.now();
        ActivityView draft = activityAppService.update(cmdFor(
                activityAppService.create(cmd("上海", now.plusSeconds(3600), now.plusSeconds(7200), 1, null))
                        .getActivityId(), "上海", now.plusSeconds(3600), now.plusSeconds(7200), 1, false,
                0));
        assertFalse(draft.getDraft().isCommentable());
        ActivityView published = activityAppService.publish(ActivityPublishCmd.builder()
                .activityId(draft.getActivityId())
                .requestId("req-target")
                .lockVersion(draft.getLockVersion())
                .operator(OPERATOR)
                .build());

        ActivityAppService.ActivityTargetStatus status = activityAppService.targetStatus(
                published.getActivityId());
        assertTrue(status.isExists());
        assertTrue(status.isInteractable());
        assertFalse(status.isCommentable());
        assertTrue(status.isLikeable());
        assertFalse(activityAppService.targetStatus("act_missing").isExists());

        ExploreTarget target = ExploreTarget.builder()
                .type(ExploreTargetType.ACTIVITY).refId(published.getActivityId()).build();
        targetAppService.validate(target);
        assertEquals(published.getActivityId(), target.toView().get("activityId"));

        activityAppService.offline(published.getActivityId(),
                activityAppService.view(published.getActivityId()).getLockVersion(), OPERATOR);
        assertThrows(ExploreException.class, () -> targetAppService.validate(target));
    }

    private ActivityView publishNew(ActivityCmd cmd) {
        ActivityView draft = activityAppService.create(cmd);
        return activityAppService.publish(ActivityPublishCmd.builder()
                .activityId(draft.getActivityId())
                .requestId("req-" + draft.getActivityId())
                .lockVersion(draft.getLockVersion())
                .operator(OPERATOR)
                .build());
    }

    private ActivityCmd cmd(String region, Instant startAt, Instant endAt, int imageCount, String summary) {
        ActivityCmd cmd = cmdFor(null, region, startAt, endAt, imageCount, true, null);
        cmd.setSummary(summary);
        return cmd;
    }

    private ActivityCmd cmdFor(String activityId, String region, Instant startAt, Instant endAt,
                               int imageCount, Boolean commentable, Integer lockVersion) {
        return ActivityCmd.builder()
                .activityId(activityId)
                .title("冬季车主开放日")
                .summary("12/20 上海站")
                .regionText(region)
                .startAt(startAt)
                .endAt(endAt)
                .commentable(commentable)
                .likeable(true)
                .body("<p>活动正文</p>")
                .images(images(imageCount))
                .lockVersion(lockVersion)
                .operator(OPERATOR)
                .build();
    }

    private List<ExploreImage> images(int count) {
        List<ExploreImage> images = new java.util.ArrayList<>();
        for (int index = 0; index < count; index++) {
            images.add(ExploreImage.builder()
                    .url("https://assets.example/activity-" + index + ".png")
                    .width(100)
                    .height(100)
                    .mime("image/png")
                    .size(1024L)
                    .build());
        }
        return images;
    }

    private int countTable(String tableName) {
        return count("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()"
                + " AND table_name = ?", tableName);
    }

    private int countColumn(String tableName, String columnName) {
        return count("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE()"
                + " AND table_name = ? AND column_name = ?", tableName, columnName);
    }

    private int countIndex(String tableName, String indexName) {
        return count("SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics"
                + " WHERE table_schema = DATABASE() AND table_name = ? AND index_name = ?",
                tableName, indexName);
    }

    private int count(String sql, Object... args) {
        Integer value = jdbcTemplate.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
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
