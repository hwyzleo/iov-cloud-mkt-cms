package net.hwyz.iov.cloud.mkt.cms.service.it;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusLanguageDriverAutoConfiguration;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.autoconfigure.PageHelperAutoConfiguration;
import net.hwyz.iov.cloud.edd.oss.api.service.ImageService;
import net.hwyz.iov.cloud.framework.mysql.config.MyBatisMetaObjectHandler;
import net.hwyz.iov.cloud.framework.mysql.config.MyBatisPlusConfig;
import net.hwyz.iov.cloud.mkt.cms.service.CmsApplication;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mobile.MobileServiceController;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePagePublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePageData;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePublishResult;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServiceMobileQueryAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServicePageAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServicePageContentService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServicePublishAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServiceScheduleTxService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceJson;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceVehicleContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunitySearchGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreUserSearchGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ServiceVehicleContextGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceContentHash;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import net.hwyz.iov.cloud.mkt.cms.service.support.JsonTestSupport;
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
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 服务页编排子域真实 MySQL 集成测试（MKT-CMS-DSN-CR-013 §27.9 / AT-051～AT-055）。
 * <p>
 * 执行方式（需要本地或 CI MySQL）：
 * <pre>
 * mvn test -Dit.mysql.password=&lt;password&gt; [-Dit.mysql.username=root] \
 *          [-Dit.mysql.host=127.0.0.1] [-Dit.mysql.db=db_cms_service_it]
 * </pre>
 * 未提供密码时显式跳过（不伪造通过）；覆盖 Flyway V1.0.0～V1.1.11 全量迁移、
 * V1.1.11 默认编排 seed 防重与哈希一致、发布事务原子性/并发、目标定向与默认兜底、
 * 调度与下线、ETag/304/105025 与探索页数据隔离。
 *
 * @author hwyz_leo
 */
@EnabledIfSystemProperty(named = "it.mysql.password", matches = ".+")
@SpringBootTest(classes = ServicePageFlowIT.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.cloud.nacos.config.enabled=false",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.datasource.url=jdbc:mysql://${it.mysql.host:127.0.0.1}:3306/${it.mysql.db:db_cms_service_it}"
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
                "cms.service.scheduler-enabled=false",
                "cms.explore.allowed-asset-hosts=assets.example",
                "cms.explore.allowed-h5-origins=https://h5.example",
                "cms.explore.native-route-codes=articleDetail",
                "cms.explore.native-param-keys=id",
                "cms.service.allowed-asset-hosts=assets.example",
                "cms.service.allowed-h5-origins=https://h5.example",
                "cms.service.native-route-codes=service.route,service.aftersales.store,service.aftersales.storeList,service.aftersales.booking",
                "cms.service.native-param-keys=id,stationId,from,dealershipCode",
                "cms.service.region-codes=440000",
                "cms.service.grid-prop-keys=gap",
                "cms.service.targeting.cache-ttl-seconds=45",
                "cms.service.targeting.context-timeout-ms=200",
                "cms.service.targeting.bucket-count=100"
        })
class ServicePageFlowIT {

    private static final String OPERATOR = "tester";
    private static final String PAGE_CODE = "SERVICE";
    private static final String SEED_RELEASE_ID = "sr_default_service_v1";

    @Autowired
    private ServicePageAppService pageAppService;
    @Autowired
    private ServicePublishAppService publishAppService;
    @Autowired
    private ServiceScheduleTxService scheduleTxService;
    @Autowired
    private ServiceMobileQueryAppService mobileQueryAppService;
    @Autowired
    private ServicePageContentService contentService;
    @Autowired
    private ServicePageRepository pageRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private ImageService imageService;
    @MockBean
    private net.hwyz.iov.cloud.mkt.comm.api.service.CommunityFeedService communityFeedService;
    @MockBean
    private net.hwyz.iov.cloud.mkt.comm.api.service.InteractionService interactionService;
    @MockBean
    private ExploreCommunitySearchGateway communitySearchGateway;
    @MockBean
    private ExploreUserSearchGateway userSearchGateway;
    @MockBean
    private ServiceVehicleContextGateway vehicleContextGateway;

    @BeforeEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM cms_service_page_operation");
        jdbcTemplate.update("DELETE FROM cms_service_page_item");
        jdbcTemplate.update("DELETE FROM cms_service_page_component");
        jdbcTemplate.update("DELETE FROM cms_service_page_current");
        jdbcTemplate.update("DELETE FROM cms_service_page");
    }

    @Test
    @DisplayName("AT-051/AT-052/AT-055：迁移 V1.1.10～V1.1.11、seed 默认编排、哈希一致与防重幂等")
    void 迁移与默认编排seed() throws Exception {
        // Flyway 已执行到 V1.1.11，V1.1.10 建 5 张服务表与关键唯一键
        for (String table : new String[]{"cms_service_page", "cms_service_page_component",
                "cms_service_page_item", "cms_service_page_current", "cms_service_page_operation"}) {
            assertEquals(1, count("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema ="
                    + " DATABASE() AND table_name = ?", table), "缺少表: " + table);
        }
        assertEquals(1, countIndex("cms_service_page", "uk_service_page_code_version"));
        assertEquals(1, countIndex("cms_service_page", "uk_service_page_request_id"));
        assertEquals(1, countIndex("cms_service_page_component", "uk_service_component_page_sort"));
        assertEquals(1, countIndex("cms_service_page_item", "uk_service_item_component_sort"));
        assertEquals(1, count("SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1.1.10'"
                + " AND success = 1"));
        assertEquals(1, count("SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1.1.11'"
                + " AND success = 1"));

        // 模拟全新部署：执行 V1.1.11 默认编排 seed
        runSeedScript();
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"
                + " AND page_version = 1 AND status = 'PUBLISHED'"));
        assertEquals(3, count("SELECT COUNT(*) FROM cms_service_page_component"));
        assertEquals(13, count("SELECT COUNT(*) FROM cms_service_page_item"));
        assertEquals(12, count("SELECT COUNT(DISTINCT entry_key) FROM cms_service_page_item"));
        assertEquals(2, count("SELECT COUNT(*) FROM cms_service_page_item WHERE entry_key ="
                + " 'roadside_assistance'"));
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_current WHERE page_code = 'SERVICE'"
                + " AND release_id = ?", SEED_RELEASE_ID));
        // 不含假数据
        assertEquals(0, count("SELECT COUNT(*) FROM cms_service_page_item WHERE entry_key IN"
                + " ('energy_service', 'after_sales')"));
        // titleKey 对齐 iOS 现有本地化 key，entryKey/图标资源 key 保持稳定入口 key
        assertEquals("pick_up_and_drop_off", jdbcTemplate.queryForObject(
                "SELECT title_key FROM cms_service_page_item WHERE item_id ="
                        + " 'si_default_convenient_pickup_delivery'", String.class));
        assertEquals("pickup_delivery", jdbcTemplate.queryForObject(
                "SELECT entry_key FROM cms_service_page_item WHERE item_id ="
                        + " 'si_default_convenient_pickup_delivery'", String.class));
        assertEquals("pick_up_service", jdbcTemplate.queryForObject(
                "SELECT title_key FROM cms_service_page_item WHERE item_id ="
                        + " 'si_default_vehicle_pickup_service'", String.class));
        assertEquals("pickup_service", jdbcTemplate.queryForObject(
                "SELECT entry_key FROM cms_service_page_item WHERE item_id ="
                        + " 'si_default_vehicle_pickup_service'", String.class));

        // content_hash 与代码规范化规则一致
        ServicePage seedPage = pageRepository.findById(SEED_RELEASE_ID).orElseThrow();
        List<ServiceComponentData> content = contentService.load(seedPage.getPageId());
        assertEquals(3, content.size());
        for (ServiceComponentData data : content) {
            for (var item : data.getItems()) {
                assertEquals(ServiceContentHash.itemHash(item), item.getContentHash(),
                        "条目哈希不一致: " + item.getItemId());
            }
            assertEquals(ServiceContentHash.componentHash(data.getComponent(), data.getItems()),
                    data.getComponent().getContentHash(), "组件哈希不一致: "
                            + data.getComponent().getComponentId());
        }
        List<String> componentHashes = content.stream()
                .map(data -> data.getComponent().getContentHash()).toList();
        assertEquals(ServiceContentHash.pageHash(seedPage, componentHashes), seedPage.getContentHash());
        assertEquals("1e29566229cad4998182f2168ccee25d81ee1265568e1bab37ffa2b623263b4d",
                seedPage.getContentHash());

        // 全新部署后手机端即可返回默认服务页
        ServicePageView defaultView = mobileQueryAppService.current(Map.of());
        assertEquals(SEED_RELEASE_ID, defaultView.getReleaseId());
        assertEquals("SERVICE", defaultView.toView().get("pageCode"));
        assertEquals(1, defaultView.toView().get("schemaVersion"));
        List<?> components = (List<?>) defaultView.toView().get("components");
        assertEquals(3, components.size());
        int itemCount = 0;
        for (Object componentObj : components) {
            @SuppressWarnings("unchecked")
            Map<String, Object> component = (Map<String, Object>) componentObj;
            assertEquals("SERVICE_GRID", component.get("type"));
            assertEquals(4, component.get("columns"));
            assertEquals(true, component.get("visible"));
            List<?> items = (List<?>) component.get("items");
            itemCount += items.size();
            for (Object itemObj : items) {
                @SuppressWarnings("unchecked")
                Map<String, Object> item = (Map<String, Object>) itemObj;
                assertEquals(Map.of("type", "NONE"), item.get("target"));
                assertFalse(item.containsKey("conditions"));
            }
        }
        assertEquals(13, itemCount);
        String defaultJson = ServiceJson.write(defaultView.toView());
        assertTrue(defaultJson.contains("pick_up_and_drop_off"));
        assertTrue(defaultJson.contains("pick_up_service"));
        assertFalse(defaultJson.contains("\"titleKey\":\"pickup_delivery\""));
        assertFalse(defaultJson.contains("\"titleKey\":\"pickup_service\""));
        assertFalse(defaultJson.contains("conditions"));
        assertFalse(defaultJson.contains("targeting"));
        assertFalse(defaultJson.contains("能源服务"));
        assertFalse(defaultJson.contains("售后服务"));

        // 重复执行 seed 防重且不覆盖当前指针（幂等）
        runSeedScript();
        runSeedScript();
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"
                + " AND page_version = 1"));
        assertEquals(3, count("SELECT COUNT(*) FROM cms_service_page_component"));
        assertEquals(13, count("SELECT COUNT(*) FROM cms_service_page_item"));
        jdbcTemplate.update("UPDATE cms_service_page_current SET release_id = NULL WHERE page_code ="
                + " 'SERVICE'");
        runSeedScript();
        assertNull(jdbcTemplate.queryForObject("SELECT release_id FROM cms_service_page_current"
                + " WHERE page_code = 'SERVICE'", String.class));
    }

    @Test
    @DisplayName("AT-052：发布事务、幂等重放、旧前提/乐观锁冲突与历史非法草稿门禁")
    void 发布幂等与冲突() {
        ServicePageData draft = saveDraft(0, List.of(), defaultComponents());
        assertEquals(1, draft.getPage().getLockVersion());
        String draftPageId = draft.getPage().getPageId();

        ServicePage v1 = publish("req-1", null, 1, "IMMEDIATE", null, null);
        assertEquals(1, v1.getPageVersion());
        assertEquals(ServicePageStatus.PUBLISHED, v1.getStatus());
        assertEquals(v1.getPageId(), publishAppService.publish(publishCmd(
                "req-1", null, 1, "IMMEDIATE", null, null)).getPage().getPageId());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page WHERE request_id = 'req-1'"));
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_operation WHERE action = 'PUBLISH'"
                + " AND object_id = ?", v1.getPageId()));
        assertEquals(v1.getPageId(), mobileQueryAppService.current(Map.of()).getReleaseId());

        // 同 requestId 异命令 -> 105028
        ServiceException idempotency = assertThrows(ServiceException.class, () ->
                publish("req-1", null, 1, "IMMEDIATE", null, Instant.now().plus(3600, ChronoUnit.SECONDS)));
        assertEquals(ServiceErrorCode.SERVICE_IDEMPOTENCY_CONFLICT, idempotency.getErrorCode());

        // 修改草稿并发布 v2
        ServicePageData draft2 = saveDraft(1, List.of(), defaultComponents(3));
        assertEquals(2, draft2.getPage().getLockVersion());
        ServicePage v2 = publish("req-2", v1.getPageId(), 2, "IMMEDIATE", null, null);
        assertEquals(2, v2.getPageVersion());
        assertEquals(v2.getPageId(), mobileQueryAppService.current(Map.of()).getReleaseId());

        // 同 requestId 重放返回原结果（即使当前指针已变化）
        ServicePublishResult replay = publishAppService.publish(publishCmd(
                "req-1", null, 1, "IMMEDIATE", null, null));
        assertEquals(v1.getPageId(), replay.getPage().getPageId());
        assertEquals(v2.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());

        // 旧 expectedReleaseId -> 105027
        ServiceException stale = assertThrows(ServiceException.class, () ->
                publish("req-3", v1.getPageId(), 2, "IMMEDIATE", null, null));
        assertEquals(ServiceErrorCode.SERVICE_PUBLISH_CONFLICT, stale.getErrorCode());

        // 发布 lockVersion 冲突 -> 105026
        ServiceException publishLock = assertThrows(ServiceException.class, () ->
                publish("req-4", v2.getPageId(), 1, "IMMEDIATE", null, null));
        assertEquals(ServiceErrorCode.SERVICE_VERSION_CONFLICT, publishLock.getErrorCode());

        // 草稿保存乐观锁冲突 -> 105026
        ServiceException draftLock = assertThrows(ServiceException.class, () ->
                saveDraft(1, List.of(), defaultComponents()));
        assertEquals(ServiceErrorCode.SERVICE_VERSION_CONFLICT, draftLock.getErrorCode());

        // 历史非法草稿（缺少强兜底 roadside_assistance）发布被门禁拦截且整体回滚
        jdbcTemplate.update("DELETE FROM cms_service_page_item WHERE component_id IN"
                + " (SELECT component_id FROM cms_service_page_component WHERE page_id = ?)"
                + " AND entry_key = 'roadside_assistance'", draftPageId);
        ServiceException invalidDraft = assertThrows(ServiceException.class, () ->
                publish("req-illegal", v2.getPageId(), 2, "IMMEDIATE", null, null));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, invalidDraft.getErrorCode());
        assertTrue(invalidDraft.getMessage().contains("roadside_assistance"));
        assertEquals(2, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"
                + " AND page_version > 0"));
        assertEquals(v2.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());

        // 重新保存合法草稿，验证发布事务内容与审计
        saveDraft(2, List.of(), defaultComponents());
        ServicePage v3 = publish("req-5", v2.getPageId(), 3, "IMMEDIATE", null, null);
        assertEquals(3, v3.getPageVersion());
        assertEquals(3, count("SELECT COUNT(*) FROM cms_service_page_component WHERE page_id = ?",
                v3.getPageId()));
        assertEquals(13, count("SELECT COUNT(*) FROM cms_service_page_item WHERE component_id IN"
                + " (SELECT component_id FROM cms_service_page_component WHERE page_id = ?)",
                v3.getPageId()));
        assertEquals(3, count("SELECT COUNT(*) FROM cms_service_page_operation WHERE action = 'PUBLISH'"));
    }

    @Test
    @DisplayName("AT-052：并发发布同 requestId 幂等与不同 requestId 旧前提仅一个成功")
    void 并发发布() throws Exception {
        saveDraft(0, List.of(), defaultComponents());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<ServicePublishResult>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(pool.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    return publishAppService.publish(publishCmd(
                            "req-concurrent-same", null, 1, "IMMEDIATE", null, null));
                }));
            }
            start.countDown();
            String first = futures.get(0).get(15, TimeUnit.SECONDS).getPage().getPageId();
            String second = futures.get(1).get(15, TimeUnit.SECONDS).getPage().getPageId();
            assertEquals(first, second);
            assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page WHERE request_id ="
                    + " 'req-concurrent-same'"));
            assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_operation WHERE action ="
                    + " 'PUBLISH' AND request_id = 'req-concurrent-same'"));
        } finally {
            pool.shutdownNow();
        }

        // 不同 requestId 并发基于同一 expectedReleaseId 与 lockVersion：仅一个成功
        String currentReleaseId = pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId();
        ExecutorService pool2 = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Object>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                int index = i;
                futures.add(pool2.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        return publishAppService.publish(publishCmd("req-concurrent-diff-" + index,
                                currentReleaseId, 1, "IMMEDIATE", null, null));
                    } catch (ServiceException e) {
                        return e;
                    }
                }));
            }
            start.countDown();
            Object result0 = futures.get(0).get(15, TimeUnit.SECONDS);
            Object result1 = futures.get(1).get(15, TimeUnit.SECONDS);
            int successes = (result0 instanceof ServicePublishResult ? 1 : 0)
                    + (result1 instanceof ServicePublishResult ? 1 : 0);
            int conflicts = (result0 instanceof ServiceException e
                    && e.getErrorCode() == ServiceErrorCode.SERVICE_PUBLISH_CONFLICT ? 1 : 0)
                    + (result1 instanceof ServiceException e
                    && e.getErrorCode() == ServiceErrorCode.SERVICE_PUBLISH_CONFLICT ? 1 : 0);
            assertEquals(1, successes, "仅一个并发发布应成功");
            assertEquals(1, conflicts, "另一个并发发布应返回 105027");
            assertEquals(2, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"
                    + " AND page_version > 0"));
        } finally {
            pool2.shutdownNow();
        }
    }

    @Test
    @DisplayName("AT-052：定时发布唯一待生效、取消、激活幂等、到期清空不回退、立即下线")
    void 调度与下线() {
        saveDraft(0, List.of(), defaultComponents());
        ServicePage v1 = publish("req-1", null, 1, "IMMEDIATE", null, null);
        ServicePage scheduled = publish("req-sched", v1.getPageId(), 1, "SCHEDULED",
                Instant.now().plus(3600, ChronoUnit.SECONDS), null);
        assertEquals(ServicePageStatus.SCHEDULED, scheduled.getStatus());
        assertEquals(v1.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());

        ServiceException secondSchedule = assertThrows(ServiceException.class, () ->
                publish("req-sched-2", v1.getPageId(), 1, "SCHEDULED",
                        Instant.now().plus(7200, ChronoUnit.SECONDS), null));
        assertEquals(ServiceErrorCode.SERVICE_SCHEDULE_CONFLICT, secondSchedule.getErrorCode());

        ServicePage canceled = publishAppService.cancelSchedule(PAGE_CODE, OPERATOR);
        assertEquals(ServicePageStatus.CANCELED, canceled.getStatus());
        assertEquals(v1.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());
        ServiceException cancelAgain = assertThrows(ServiceException.class, () ->
                publishAppService.cancelSchedule(PAGE_CODE, OPERATOR));
        assertEquals(ServiceErrorCode.SERVICE_SCHEDULE_CONFLICT, cancelAgain.getErrorCode());

        // 激活：修改 DB effective_at 为过去，调用调度事务；重复激活不重复切换/审计
        ServicePage scheduled2 = publish("req-sched-3", v1.getPageId(), 1, "SCHEDULED",
                Instant.now().plus(3600, ChronoUnit.SECONDS), null);
        jdbcTemplate.update("UPDATE cms_service_page SET effective_at = DATE_SUB(UTC_TIMESTAMP(3),"
                + " INTERVAL 1 SECOND) WHERE page_id = ?", scheduled2.getPageId());
        scheduleTxService.activate(scheduled2.getPageId());
        ServicePage activated = pageRepository.findById(scheduled2.getPageId()).orElseThrow();
        assertEquals(ServicePageStatus.PUBLISHED, activated.getStatus());
        assertEquals(scheduled2.getPageId(),
                pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());
        scheduleTxService.activate(scheduled2.getPageId());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_operation WHERE action ="
                + " 'SCHEDULE_ACTIVATE' AND object_id = ?", scheduled2.getPageId()));
        assertEquals("system-scheduler", jdbcTemplate.queryForObject(
                "SELECT operator FROM cms_service_page_operation WHERE action = 'SCHEDULE_ACTIVATE'"
                        + " AND object_id = ?", String.class, scheduled2.getPageId()));

        // 到期：清空当前指针，不回退旧版本；重复到期不重复写审计
        jdbcTemplate.update("UPDATE cms_service_page SET expire_at = DATE_SUB(UTC_TIMESTAMP(3),"
                + " INTERVAL 1 SECOND) WHERE page_id = ?", scheduled2.getPageId());
        scheduleTxService.expire(scheduled2.getPageId());
        assertEquals(ServicePageStatus.EXPIRED,
                pageRepository.findById(scheduled2.getPageId()).orElseThrow().getStatus());
        assertNull(pageRepository.findCurrentPage(PAGE_CODE).orElse(null));
        ServiceException expiredMobile = assertThrows(ServiceException.class,
                () -> mobileQueryAppService.current(Map.of()));
        assertEquals(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, expiredMobile.getErrorCode());
        scheduleTxService.expire(scheduled2.getPageId());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_operation WHERE action ="
                + " 'SCHEDULE_EXPIRE' AND object_id = ?", scheduled2.getPageId()));
        // 旧版本仍在历史中但不得回退为当前
        assertEquals(ServicePageStatus.PUBLISHED,
                pageRepository.findById(v1.getPageId()).orElseThrow().getStatus());
        assertNull(pageRepository.findCurrentPage(PAGE_CODE).orElse(null));

        // 立即下线：取消待生效、清空指针、保留历史并写审计
        ServicePage current = publish("req-imm-2", null, 1, "IMMEDIATE", null, null);
        ServicePage pending = publish("req-pending", current.getPageId(), 1, "SCHEDULED",
                Instant.now().plus(3600, ChronoUnit.SECONDS), null);
        long pointerLock = jdbcTemplate.queryForObject("SELECT lock_version FROM"
                + " cms_service_page_current WHERE page_code = 'SERVICE'", Long.class).longValue();
        ServiceException offlineLock = assertThrows(ServiceException.class, () ->
                publishAppService.offline(PAGE_CODE, OPERATOR, (int) pointerLock + 1, "req-off"));
        assertEquals(ServiceErrorCode.SERVICE_VERSION_CONFLICT, offlineLock.getErrorCode());
        ServicePage offline = publishAppService.offline(PAGE_CODE, OPERATOR, (int) pointerLock, "req-off");
        assertEquals(current.getPageId(), offline.getPageId());
        assertEquals(ServicePageStatus.OFFLINE, offline.getStatus());
        assertEquals(ServicePageStatus.CANCELED,
                pageRepository.findById(pending.getPageId()).orElseThrow().getStatus());
        assertNull(pageRepository.findCurrentPage(PAGE_CODE).orElse(null));
        ServiceException offlineMobile = assertThrows(ServiceException.class,
                () -> mobileQueryAppService.current(Map.of()));
        assertEquals(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, offlineMobile.getErrorCode());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_operation WHERE action = 'OFFLINE'"
                + " AND request_id = 'req-off' AND operator = ?", OPERATOR));
        assertEquals(ServicePageStatus.OFFLINE,
                pageRepository.findById(current.getPageId()).orElseThrow().getStatus());
        ServiceException offlineAgain = assertThrows(ServiceException.class, () ->
                publishAppService.offline(PAGE_CODE, OPERATOR, null, null));
        assertEquals(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, offlineAgain.getErrorCode());
    }

    @Test
    @DisplayName("AT-054：定向/灰度命中、默认版本兜底、组件/条目 visible 求值与数据源失败 fail-open")
    void 定向灰度与默认兜底() {
        String bucketGray = stableBucket("account:acct_gray");
        String altAccount = accountWithDifferentBucket(bucketGray);
        String failAccount = accountWithDifferentBucketFrom(bucketGray, "acct_fail_");
        when(vehicleContextGateway.fetch("acct_owner")).thenReturn(Optional.of(
                ServiceVehicleContext.builder().ownerBound(true).vehicleModel("M1").build()));
        when(vehicleContextGateway.fetch(failAccount)).thenThrow(new IllegalStateException("tsp down"));

        List<Map<String, Object>> itemOwnerCondition = List.of(Map.of(
                "dimension", "OWNER_BOUND", "operator", "EQ", "values", List.of("true")));
        List<Map<String, Object>> itemBucketCondition = List.of(Map.of(
                "dimension", "AB_BUCKET", "operator", "EQ", "values", List.of(bucketGray)));
        List<Map<String, Object>> loginCondition = List.of(Map.of(
                "dimension", "LOGIN", "operator", "EQ", "values", List.of("true")));
        List<ServicePageSaveCmd.Component> v1Components = List.of(
                ServicePageSaveCmd.Component.builder().type("SERVICE_GRID").sortNo(10)
                        .config(Map.of("titleKey", "convenient_service", "columns", 4))
                        .items(List.of(
                                item("roadside_assistance", 10, null),
                                item("edit", 20, itemOwnerCondition),
                                item("pickup_delivery", 30, itemBucketCondition))).build(),
                ServicePageSaveCmd.Component.builder().type("SERVICE_GRID").sortNo(20)
                        .config(Map.of("titleKey", "vehicle_service", "columns", 4))
                        .conditions(loginCondition)
                        .items(List.of(item("about_vehicle", 10, null))).build(),
                ServicePageSaveCmd.Component.builder().type("SERVICE_NOTICE").sortNo(30)
                        .config(Map.of("titleKey", "service_notice_title", "bodyKey", "service_notice_body"))
                        .conditions(loginCondition).build());

        saveDraft(0, List.of(), v1Components);
        ServicePage v1 = publish("req-target-v1", null, 1, "IMMEDIATE", null, null);

        // v2 定向版本：命中才返回，不命中回退默认 v1
        List<ServicePageSaveCmd.Component> v2Components = new ArrayList<>(v1Components);
        v2Components.set(0, ServicePageSaveCmd.Component.builder().type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 3))
                .items(v1Components.get(0).getItems()).build());
        saveDraft(1, List.of(Map.of("dimension", "AB_BUCKET", "operator", "EQ",
                "values", List.of(bucketGray))), v2Components);
        ServicePage v2 = publish("req-target-v2", v1.getPageId(), 2, "IMMEDIATE", null, null);

        // 匿名无上下文：命中失败回退默认版本 v1
        ServicePageView anonymous = mobileQueryAppService.current(Map.of());
        assertEquals(v1.getPageId(), anonymous.getReleaseId());
        Map<String, Object> anonymousView = anonymous.toView();
        List<Map<String, Object>> anonymousComponents = components(anonymousView);
        assertEquals(true, anonymousComponents.get(0).get("visible"));
        assertEquals(List.of("roadside_assistance"), itemEntries(anonymousComponents.get(0)));
        assertEquals(false, anonymousComponents.get(1).get("visible"), "LOGIN 条件未命中组件 visible=false");
        assertEquals(false, anonymousComponents.get(2).get("visible"));

        // 命中定向账号：返回 v2，且条目按上下文过滤
        ServicePageView gray = mobileQueryAppService.current(Map.of("X-Account-Id", "acct_gray"));
        assertEquals(v2.getPageId(), gray.getReleaseId());
        List<Map<String, Object>> grayComponents = components(gray.toView());
        assertEquals(3, grayComponents.get(0).get("columns"));
        assertEquals(List.of("roadside_assistance", "pickup_delivery"),
                itemEntries(grayComponents.get(0)));
        assertEquals(true, grayComponents.get(1).get("visible"));
        assertEquals(true, grayComponents.get(2).get("visible"));

        // 不同账号不同上下文：回退默认 v1，不串用 gray 命中版本；车主维度命中 edit
        when(vehicleContextGateway.fetch(altAccount)).thenReturn(Optional.of(
                ServiceVehicleContext.builder().ownerBound(true).vehicleModel("M1").build()));
        ServicePageView alt = mobileQueryAppService.current(Map.of("X-Account-Id", altAccount));
        assertEquals(v1.getPageId(), alt.getReleaseId());
        List<Map<String, Object>> altComponents = components(alt.toView());
        assertEquals(List.of("roadside_assistance", "edit"), itemEntries(altComponents.get(0)));
        assertEquals(true, altComponents.get(1).get("visible"));

        // 数据源异常/超时 fail-open：返回 200 默认版本，不阻断、不伪造 ownerBound
        ServicePageView fail = mobileQueryAppService.current(Map.of("X-Account-Id", failAccount));
        assertEquals(v1.getPageId(), fail.getReleaseId());
        List<Map<String, Object>> failComponents = components(fail.toView());
        assertEquals(List.of("roadside_assistance"), itemEntries(failComponents.get(0)));
        String json = ServiceJson.write(fail.toView());
        assertFalse(json.contains("conditions"));
        assertFalse(json.contains("targeting"));

        // 复用缓存：同一账号重复调用不再触发第二次查询（不抛错即为缓存生效）
        assertEquals(v1.getPageId(),
                mobileQueryAppService.current(Map.of("X-Account-Id", failAccount)).getReleaseId());

        // 默认版本不可用时无法安全回退 -> 105030
        jdbcTemplate.update("UPDATE cms_service_page SET status = 'OFFLINE' WHERE page_id = ?",
                v1.getPageId());
        ServiceException noFallback = assertThrows(ServiceException.class,
                () -> mobileQueryAppService.current(Map.of()));
        assertEquals(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE, noFallback.getErrorCode());

        // 定向版本发布前必须存在生效中的默认版本（无条件）
        cleanUp();
        saveDraft(0, List.of(Map.of("dimension", "AB_BUCKET", "operator", "EQ",
                "values", List.of(bucketGray))), v1Components);
        ServiceException noDefault = assertThrows(ServiceException.class, () ->
                publish("req-no-default", null, 1, "IMMEDIATE", null, null));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, noDefault.getErrorCode());
        assertEquals(0, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"
                + " AND page_version > 0"));
        assertNull(pageRepository.findCurrentPage(PAGE_CODE).orElse(null));
    }

    @Test
    @DisplayName("AT-051/AT-053：管理视图/预览/历史/复制、手机契约、ETag/304、105025 与探索页隔离")
    void 管理预览历史与手机契约() throws Exception {
        long explorePagesBefore = count("SELECT COUNT(*) FROM cms_explore_page");
        long exploreCurrentBefore = count("SELECT COUNT(*) FROM cms_explore_page_current");
        long exploreOperationsBefore = count("SELECT COUNT(*) FROM cms_explore_operation");

        List<ServicePageSaveCmd.Component> components = fullComponents(4, 7);
        ServicePageData draft = saveDraft(0, List.of(), components);
        assertEquals(1, draft.getPage().getLockVersion());
        assertEquals("SERVICE", draft.getPage().getPageCode());
        String draftPageId = draft.getPage().getPageId();
        ServicePage v1 = publish("req-full-1", null, 1, "IMMEDIATE", null, null);

        // 手机 MockMvc 真实链路：ETag/304/Vary/Cache-Control 与契约字段
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new MobileServiceController(mobileQueryAppService))
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new JsonConverter())
                .build();
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().string("ETag", "\"" + v1.getPageId() + "\""))
                .andExpect(header().string("Vary", org.hamcrest.Matchers.containsString("X-Account-Id")))
                .andExpect(jsonPath("$.data.schemaVersion").value(1))
                .andExpect(jsonPath("$.data.pageCode").value("SERVICE"))
                .andExpect(jsonPath("$.data.releaseId").value(v1.getPageId()))
                .andExpect(jsonPath("$.data.components[0].type").value("SERVICE_GRID"))
                .andExpect(jsonPath("$.data.components[0].columns").value(4))
                .andExpect(jsonPath("$.data.components[0].visible").value(true))
                .andExpect(jsonPath("$.data.components[0].items[0].entryKey")
                        .value("roadside_assistance"))
                .andExpect(jsonPath("$.data.components[0].items[0].target.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[1].type").value("SERVICE_BANNER"))
                .andExpect(jsonPath("$.data.components[1].intervalSeconds").value(7))
                .andExpect(jsonPath("$.data.components[1].items[0].imageUrl")
                        .value("https://assets.example/banner.png"))
                .andExpect(jsonPath("$.data.components[2].type").value("SERVICE_NOTICE"))
                .andExpect(jsonPath("$.data.components[2].bodyKey").value("service_notice_body"))
                .andExpect(jsonPath("$.data.components[2].items").isEmpty())
                .andExpect(jsonPath("$.data.components[0].conditions").doesNotExist())
                .andExpect(jsonPath("$.data.targeting").doesNotExist());
        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("If-None-Match", "\"" + v1.getPageId() + "\""))
                .andExpect(status().isNotModified())
                .andExpect(header().string("ETag", "\"" + v1.getPageId() + "\""))
                .andExpect(header().string("Cache-Control", "no-cache"));

        // 管理草稿保存与预览不影响线上指针
        ServicePageData draft2 = saveDraft(1, List.of(), fullComponents(2, 7));
        ServicePageView preview = pageAppService.preview(draft2.getPage().getPageId(), Map.of(), Map.of());
        assertEquals(true, preview.toView().get("preview"));
        assertEquals(draft2.getPage().getPageId(), preview.getReleaseId());
        assertEquals(2, components(preview.toView()).get(0).get("columns"));
        assertEquals(v1.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());

        // 发布 v2，历史保留 v1 快照；物理分页 total 保留
        ServicePage v2 = publish("req-full-2", v1.getPageId(), 2, "IMMEDIATE", null, null);
        ServicePageData releaseV1 = pageAppService.releaseDetail(v1.getPageId());
        assertEquals(4, releaseV1.getComponents().get(0).getComponent().getConfig().get("columns"));
        assertEquals(2, pageAppService.releaseDetail(v2.getPageId()).getComponents().get(0)
                .getComponent().getConfig().get("columns"));
        PageHelper.startPage(1, 1);
        List<ServicePage> releasePage = pageAppService.searchReleases(
                net.hwyz.iov.cloud.mkt.cms.service.application.dto.query.ServicePageSearchCriteria.builder()
                        .pageCode(PAGE_CODE).build());
        assertEquals(2, ((com.github.pagehelper.Page<?>) releasePage).getTotal());
        assertEquals(1, releasePage.size());
        assertEquals(v2.getPageId(), releasePage.get(0).getPageId());
        PageHelper.clearPage();

        // 历史版本复制为新草稿（不改历史与当前指针）
        ServicePageData copied = pageAppService.copyToDraft(v1.getPageId(), OPERATOR);
        assertEquals(4, contentService.load(copied.getPage().getPageId()).get(0)
                .getComponent().getConfig().get("columns"));
        assertEquals(v2.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());
        assertEquals(4, pageAppService.releaseDetail(v1.getPageId()).getComponents().get(0)
                .getComponent().getConfig().get("columns"));
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_operation WHERE action ="
                + " 'COPY_TO_DRAFT' AND object_id = ?", v1.getPageId()));

        // 服务域操作不影响探索页表/数据
        assertEquals(explorePagesBefore, count("SELECT COUNT(*) FROM cms_explore_page"));
        assertEquals(exploreCurrentBefore, count("SELECT COUNT(*) FROM cms_explore_page_current"));
        assertEquals(exploreOperationsBefore, count("SELECT COUNT(*) FROM cms_explore_operation"));
        assertEquals(3, count("SELECT COUNT(*) FROM cms_explore_channel WHERE channel_code IN"
                + " ('RECOMMEND', 'ACTIVITY', 'LOCAL')"));

        // 立即下线后手机 105025（不返回旧版本），操作留痕与探索页隔离保持
        publishAppService.offline(PAGE_CODE, OPERATOR, null, "req-full-off");
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value(105025));
        assertEquals(explorePagesBefore, count("SELECT COUNT(*) FROM cms_explore_page"));
        assertEquals(exploreCurrentBefore, count("SELECT COUNT(*) FROM cms_explore_page_current"));
        assertEquals(ServicePageStatus.OFFLINE,
                pageRepository.findById(v2.getPageId()).orElseThrow().getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_operation WHERE action = 'OFFLINE'"
                + " AND request_id = 'req-full-off'"));
        assertTrue(count("SELECT COUNT(*) FROM cms_service_page_operation WHERE detail IS NOT NULL"
                + " AND detail LIKE '%<p%'") == 0, "操作留痕不得包含正文");
    }

    @Test
    @DisplayName("MKT-CMS-DSN-CR-014：SERVICE_ENERGY 端到端（保存/缺省补齐/校验/预览/发布/手机无ETag/历史复制/回滚/定时/下线）")
    void 能源组件端到端() throws Exception {
        // 非法配置：radius 越界 / sourceScope 非法 / items 非空均 105024 且不静默纠正或清空
        List<ServicePageSaveCmd.Component> badRadius = List.of(energyGrid(),
                energyComponent(40, Map.of("radiusMeters", 99)));
        ServiceException radiusError = assertThrows(ServiceException.class,
                () -> saveDraft(0, List.of(), badRadius));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, radiusError.getErrorCode());
        assertTrue(radiusError.getMessage().contains("radiusMeters"));

        List<ServicePageSaveCmd.Component> badScope = List.of(energyGrid(),
                energyComponent(40, Map.of("sourceScope", "MIXED")));
        ServiceException scopeError = assertThrows(ServiceException.class,
                () -> saveDraft(0, List.of(), badScope));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, scopeError.getErrorCode());

        List<ServicePageSaveCmd.Component> badItems = List.of(energyGrid(),
                ServicePageSaveCmd.Component.builder().type("SERVICE_ENERGY").sortNo(40)
                        .config(Map.of("radiusMeters", 5000))
                        .items(List.of(item("edit", 10, null))).build());
        ServiceException itemsError = assertThrows(ServiceException.class,
                () -> saveDraft(0, List.of(), badItems));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, itemsError.getErrorCode());
        assertTrue(itemsError.getMessage().contains("items"));
        assertEquals(0, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"));

        // 草稿保存：显式边界值 + 缺省补齐（两个能源组件）
        ServicePageData draft = saveDraft(0, List.of(), energyComponents());
        assertEquals(1, draft.getPage().getLockVersion());
        String draftPageId = draft.getPage().getPageId();
        List<ServiceComponentData> saved = contentService.load(draftPageId);
        assertEquals(3, saved.size());
        Map<String, Object> explicit = saved.get(1).getComponent().getConfig();
        assertEquals("service_energy_title", explicit.get("titleKey"));
        assertEquals(true, explicit.get("visible"));
        assertEquals(50000, explicit.get("radiusMeters"));
        assertEquals(true, explicit.get("onlyAvailable"));
        assertEquals("REAL", explicit.get("sourceScope"));
        assertTrue(saved.get(1).getItems().isEmpty());
        Map<String, Object> defaults = saved.get(2).getComponent().getConfig();
        assertFalse(defaults.containsKey("titleKey"));
        assertEquals(true, defaults.get("visible"));
        assertEquals(5000, defaults.get("radiusMeters"));
        assertEquals(false, defaults.get("onlyAvailable"));
        assertEquals("ALL", defaults.get("sourceScope"));
        assertTrue(saved.get(2).getItems().isEmpty());

        // 已有草稿再保存非法 items -> 105024，既有草稿不被静默清空/改写
        ServiceException existingBadItems = assertThrows(ServiceException.class,
                () -> saveDraft(1, List.of(), badItems));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, existingBadItems.getErrorCode());
        assertEquals(3, count("SELECT COUNT(*) FROM cms_service_page_component"));
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_item"));

        // 草稿预览：与手机契约同构、preview=true、不物化、不影响线上指针
        ServicePageView preview = pageAppService.preview(draftPageId, Map.of(), Map.of());
        assertEquals(true, preview.toView().get("preview"));
        List<Map<String, Object>> previewComponents = components(preview.toView());
        assertEquals("SERVICE_ENERGY", previewComponents.get(1).get("type"));
        assertEquals(50000, previewComponents.get(1).get("radiusMeters"));
        assertEquals("REAL", previewComponents.get(1).get("sourceScope"));
        assertFalse(previewComponents.get(1).containsKey("items"));
        assertEquals(0, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"
                + " AND page_version > 0"));
        assertNull(pageRepository.findCurrentPage(PAGE_CODE).orElse(null));
        assertFalse(ServiceJson.write(preview.toView()).contains("conditions"));

        // 发布 v1 后手机可见：含 SERVICE_ENERGY 无 ETag、If-None-Match 仍 200、Cache-Control no-cache
        ServicePage v1 = publish("req-energy-1", null, 1, "IMMEDIATE", null, null);
        assertEquals(v1.getPageId(), mobileQueryAppService.current(Map.of()).getReleaseId());
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                        new MobileServiceController(mobileQueryAppService))
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new JsonConverter())
                .build();
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(header().string("Vary", org.hamcrest.Matchers.containsString("X-Account-Id")))
                .andExpect(jsonPath("$.data.releaseId").value(v1.getPageId()))
                .andExpect(jsonPath("$.data.components[0].type").value("SERVICE_GRID"))
                .andExpect(jsonPath("$.data.components[1].type").value("SERVICE_ENERGY"))
                .andExpect(jsonPath("$.data.components[1].titleKey").value("service_energy_title"))
                .andExpect(jsonPath("$.data.components[1].radiusMeters").value(50000))
                .andExpect(jsonPath("$.data.components[1].onlyAvailable").value(true))
                .andExpect(jsonPath("$.data.components[1].sourceScope").value("REAL"))
                .andExpect(jsonPath("$.data.components[1].visible").value(true))
                .andExpect(jsonPath("$.data.components[1].sortNo").value(40))
                .andExpect(jsonPath("$.data.components[1].items").doesNotExist())
                .andExpect(jsonPath("$.data.components[1].conditions").doesNotExist())
                .andExpect(jsonPath("$.data.components[2].type").value("SERVICE_ENERGY"))
                .andExpect(jsonPath("$.data.components[2].radiusMeters").value(5000))
                .andExpect(jsonPath("$.data.components[2].onlyAvailable").value(false))
                .andExpect(jsonPath("$.data.components[2].sourceScope").value("ALL"))
                .andExpect(jsonPath("$.data.components[2].items").doesNotExist());
        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("If-None-Match", "\"" + v1.getPageId() + "\""))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(jsonPath("$.data.releaseId").value(v1.getPageId()))
                .andExpect(jsonPath("$.data.components[1].radiusMeters").value(50000));

        // 历史快照详情 + 复制为草稿（新 componentId、仅复制配置与空条目、不改历史/当前指针）
        ServicePageData releaseDetail = pageAppService.releaseDetail(v1.getPageId());
        assertEquals("SERVICE_ENERGY", releaseDetail.getComponents().get(1).getComponent()
                .getComponentType().name());
        List<String> releaseComponentIds = contentService.load(v1.getPageId()).stream()
                .map(data -> data.getComponent().getComponentId()).toList();
        ServicePageData copied = pageAppService.copyToDraft(v1.getPageId(), OPERATOR);
        List<ServiceComponentData> copiedContent = contentService.load(copied.getPage().getPageId());
        assertEquals(3, copiedContent.size());
        assertEquals(50000, copiedContent.get(1).getComponent().getConfig().get("radiusMeters"));
        assertEquals("REAL", copiedContent.get(1).getComponent().getConfig().get("sourceScope"));
        assertTrue(copiedContent.get(1).getItems().isEmpty());
        assertTrue(copiedContent.get(2).getItems().isEmpty());
        assertEquals(5000, copiedContent.get(2).getComponent().getConfig().get("radiusMeters"));
        assertFalse(releaseComponentIds.contains(copiedContent.get(1).getComponent().getComponentId()));
        assertEquals(v1.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_operation WHERE action ="
                + " 'COPY_TO_DRAFT' AND object_id = ?", v1.getPageId()));

        // 历史非法草稿（能源组件被塞入条目）发布二次校验 105024，不得静默清空且整体回滚
        String copiedEnergyId = copiedContent.get(1).getComponent().getComponentId();
        jdbcTemplate.update("INSERT INTO cms_service_page_item (item_id, component_id, entry_key, title_key,"
                + " target_type, login_required, sort_no, display_snapshot, create_time, modify_time)"
                + " VALUES ('si_corrupt_energy', ?, 'edit', 'edit', 'NONE', 0, 10,"
                + " JSON_OBJECT('entryKey', 'edit'), UTC_TIMESTAMP(3), UTC_TIMESTAMP(3))", copiedEnergyId);
        ServiceException publishBad = assertThrows(ServiceException.class, () -> publish(
                "req-energy-bad", v1.getPageId(), copied.getPage().getLockVersion(),
                "IMMEDIATE", null, null));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, publishBad.getErrorCode());
        assertTrue(publishBad.getMessage().contains("items"));
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"
                + " AND page_version > 0"));
        assertEquals(v1.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_item WHERE item_id ="
                + " 'si_corrupt_energy'"));
        jdbcTemplate.update("DELETE FROM cms_service_page_item WHERE item_id = 'si_corrupt_energy'");

        // 发布 v2，再回滚：复制 v1 为新草稿并发布 v3，线上恢复 v1 能源配置
        ServicePage v2 = publish("req-energy-2", v1.getPageId(), copied.getPage().getLockVersion(),
                "IMMEDIATE", null, null);
        assertEquals(2, v2.getPageVersion());
        ServicePageData rollbackDraft = pageAppService.copyToDraft(v1.getPageId(), OPERATOR);
        ServicePage v3 = publish("req-energy-rollback", v2.getPageId(),
                rollbackDraft.getPage().getLockVersion(), "IMMEDIATE", null, null);
        assertEquals(3, v3.getPageVersion());
        ServicePageView afterRollback = mobileQueryAppService.current(Map.of());
        assertEquals(v3.getPageId(), afterRollback.getReleaseId());
        assertEquals(50000, components(afterRollback.toView()).get(1).get("radiusMeters"));

        // 定时发布与取消沿用既有治理（唯一待生效、当前不变）
        ServicePage scheduled = publish("req-energy-sched", v3.getPageId(),
                rollbackDraft.getPage().getLockVersion(), "SCHEDULED",
                Instant.now().plus(3600, ChronoUnit.SECONDS), null);
        assertEquals(ServicePageStatus.SCHEDULED, scheduled.getStatus());
        assertEquals(v3.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());
        ServicePage canceled = publishAppService.cancelSchedule(PAGE_CODE, OPERATOR);
        assertEquals(ServicePageStatus.CANCELED, canceled.getStatus());
        assertEquals(v3.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());

        // 立即下线：手机 105025，历史保留
        ServicePage offline = publishAppService.offline(PAGE_CODE, OPERATOR, null, "req-energy-off");
        assertEquals(v3.getPageId(), offline.getPageId());
        assertEquals(ServicePageStatus.OFFLINE, offline.getStatus());
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value(105025));
    }

    @Test
    @DisplayName("MKT-CMS-DSN-CR-014 v0.3：SERVICE_ENERGY 三跳转位端到端（校验/保存/发布/手机平铺/复制/回滚/下线/恢复）")
    void 能源三跳转位端到端() throws Exception {
        String h5Url = "https://h5.example/energy/station?from=service&tab=map";
        // 保存非法目标：H5 非白名单 / NATIVE 非白名单路由 / NATIVE 非白名单参数 / 敏感参数均 105024
        ServiceException badH5 = assertThrows(ServiceException.class, () -> saveDraft(0, List.of(),
                List.of(energyGrid(), energyComponent(40, Map.of("mapTarget",
                        Map.of("type", "H5", "url", "https://evil.example/x"))))));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, badH5.getErrorCode());
        assertTrue(badH5.getMessage().contains("mapTarget"));

        ServiceException badNativeRoute = assertThrows(ServiceException.class, () -> saveDraft(0, List.of(),
                List.of(energyGrid(), energyComponent(40, Map.of("stationTarget",
                        Map.of("type", "NATIVE", "routeCode", "unknown.route"))))));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, badNativeRoute.getErrorCode());

        ServiceException badNativeParam = assertThrows(ServiceException.class, () -> saveDraft(0, List.of(),
                List.of(energyGrid(), energyComponent(40, Map.of("moreTarget",
                        Map.of("type", "NATIVE", "routeCode", "service.route",
                                "params", Map.of("unknown", "1")))))));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, badNativeParam.getErrorCode());

        ServiceException sensitiveParam = assertThrows(ServiceException.class, () -> saveDraft(0, List.of(),
                List.of(energyGrid(), energyComponent(40, Map.of("mapTarget",
                        Map.of("type", "NATIVE", "routeCode", "service.route",
                                "params", Map.of("token", "abc")))))));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, sensitiveParam.getErrorCode());
        assertEquals(0, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"));

        // 保存合法三目标（H5 / NATIVE 含配置 stationId / NONE）+ 默认缺省组件
        Map<String, Object> configured = new LinkedHashMap<>();
        configured.put("titleKey", "service_energy_title");
        configured.put("visible", true);
        configured.put("radiusMeters", 5000);
        configured.put("onlyAvailable", true);
        configured.put("sourceScope", "REAL");
        configured.put("mapTarget", Map.of("type", "H5", "url", h5Url));
        configured.put("stationTarget", Map.of("type", "NATIVE", "routeCode", "service.route",
                "params", Map.of("stationId", "configured-station", "id", "100")));
        configured.put("moreTarget", Map.of("type", "NONE"));
        ServicePageData draft = saveDraft(0, List.of(), List.of(
                energyGrid(), energyComponent(40, configured), energyComponent(50, Map.of())));
        assertEquals(1, draft.getPage().getLockVersion());
        List<ServiceComponentData> saved = contentService.load(draft.getPage().getPageId());
        assertEquals(3, saved.size());
        Map<String, Object> savedConfig = saved.get(1).getComponent().getConfig();
        assertEquals(Map.of("type", "H5", "url", h5Url), savedConfig.get("mapTarget"));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.route",
                "params", Map.of("stationId", "configured-station", "id", "100")),
                savedConfig.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), savedConfig.get("moreTarget"));
        Map<String, Object> defaultsConfig = saved.get(2).getComponent().getConfig();
        assertEquals(Map.of("type", "NONE"), defaultsConfig.get("mapTarget"));
        assertEquals(Map.of("type", "NONE"), defaultsConfig.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), defaultsConfig.get("moreTarget"));

        // 发布 v1 后手机平铺下发三目标、无 ETag、忽略 If-None-Match 始终 200
        ServicePage v1 = publish("req-energy-targets-1", null, 1, "IMMEDIATE", null, null);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                        new MobileServiceController(mobileQueryAppService))
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new JsonConverter())
                .build();
        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("If-None-Match", "\"" + v1.getPageId() + "\""))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(jsonPath("$.data.releaseId").value(v1.getPageId()))
                .andExpect(jsonPath("$.data.components[1].type").value("SERVICE_ENERGY"))
                .andExpect(jsonPath("$.data.components[1].mapTarget.type").value("H5"))
                .andExpect(jsonPath("$.data.components[1].mapTarget.url").value(h5Url))
                .andExpect(jsonPath("$.data.components[1].stationTarget.type").value("NATIVE"))
                .andExpect(jsonPath("$.data.components[1].stationTarget.routeCode").value("service.route"))
                .andExpect(jsonPath("$.data.components[1].stationTarget.params.stationId")
                        .value("configured-station"))
                .andExpect(jsonPath("$.data.components[1].stationTarget.params.id").value("100"))
                .andExpect(jsonPath("$.data.components[1].moreTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[1].moreTarget.url").doesNotExist())
                .andExpect(jsonPath("$.data.components[1].items").doesNotExist())
                .andExpect(jsonPath("$.data.components[1].conditions").doesNotExist())
                .andExpect(jsonPath("$.data.components[2].mapTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[2].stationTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[2].moreTarget.type").value("NONE"));

        // 复制草稿保留三目标配置（新 componentId）
        ServicePageData copied = pageAppService.copyToDraft(v1.getPageId(), OPERATOR);
        List<ServiceComponentData> copiedContent = contentService.load(copied.getPage().getPageId());
        assertEquals(Map.of("type", "H5", "url", h5Url),
                copiedContent.get(1).getComponent().getConfig().get("mapTarget"));
        assertEquals(savedConfig.get("stationTarget"),
                copiedContent.get(1).getComponent().getConfig().get("stationTarget"));
        assertEquals(Map.of("type", "NONE"),
                copiedContent.get(1).getComponent().getConfig().get("moreTarget"));
        assertEquals(Map.of("type", "NONE"),
                copiedContent.get(2).getComponent().getConfig().get("mapTarget"));

        // 发布 v2，再回滚到 v1 发布 v3：线上三目标保持/恢复
        ServicePage v2 = publish("req-energy-targets-2", v1.getPageId(),
                copied.getPage().getLockVersion(), "IMMEDIATE", null, null);
        assertEquals(2, v2.getPageVersion());
        ServicePageData rollbackDraft = pageAppService.copyToDraft(v1.getPageId(), OPERATOR);
        ServicePage v3 = publish("req-energy-targets-rollback", v2.getPageId(),
                rollbackDraft.getPage().getLockVersion(), "IMMEDIATE", null, null);
        assertEquals(3, v3.getPageVersion());
        Map<String, Object> rollbackEnergy = components(
                mobileQueryAppService.current(Map.of()).toView()).get(1);
        assertEquals(Map.of("type", "H5", "url", h5Url), rollbackEnergy.get("mapTarget"));
        assertEquals(savedConfig.get("stationTarget"), rollbackEnergy.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), rollbackEnergy.get("moreTarget"));

        // 下线：手机 105025；历史保留；重新从历史复制并发布恢复三目标
        ServicePage offline = publishAppService.offline(PAGE_CODE, OPERATOR, null, "req-energy-targets-off");
        assertEquals(v3.getPageId(), offline.getPageId());
        assertEquals(ServicePageStatus.OFFLINE, pageRepository.findById(v3.getPageId())
                .orElseThrow().getStatus());
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(105025));

        ServicePageData restoreDraft = pageAppService.copyToDraft(v3.getPageId(), OPERATOR);
        ServicePage restored = publish("req-energy-targets-restore", null,
                restoreDraft.getPage().getLockVersion(), "IMMEDIATE", null, null);
        assertEquals(4, restored.getPageVersion());
        Map<String, Object> restoredEnergy = components(
                mobileQueryAppService.current(Map.of()).toView()).get(1);
        assertEquals(Map.of("type", "H5", "url", h5Url), restoredEnergy.get("mapTarget"));
        assertEquals(savedConfig.get("stationTarget"), restoredEnergy.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), restoredEnergy.get("moreTarget"));
    }

    @Test
    @DisplayName("MKT-CMS-DSN-CR-016：SERVICE_AFTER_SALES 端到端（校验/保存/预览/发布/二次校验/无ETag/哈希/复制/回滚/定时/下线）")
    void 售后服务组件端到端() throws Exception {
        String h5Url = "https://h5.example/after-sales/image?from=service";
        // 非法配置：缺 imageUrl / 未知字段含 sortNo / items 非空 / radius 空串与越界 / 目标非法 均 105024
        List<Map<String, Object>> invalidConfigs = new ArrayList<>();
        invalidConfigs.add(new LinkedHashMap<>());
        Map<String, Object> unknown = new LinkedHashMap<>();
        unknown.put("imageUrl", "https://assets.example/after-sales.png");
        unknown.put("sortNo", 40);
        invalidConfigs.add(unknown);
        Map<String, Object> badRadius = new LinkedHashMap<>();
        badRadius.put("imageUrl", "https://assets.example/after-sales.png");
        badRadius.put("radiusMeters", 99);
        invalidConfigs.add(badRadius);
        Map<String, Object> emptyRadius = new LinkedHashMap<>();
        emptyRadius.put("imageUrl", "https://assets.example/after-sales.png");
        emptyRadius.put("radiusMeters", "");
        invalidConfigs.add(emptyRadius);
        Map<String, Object> badH5 = new LinkedHashMap<>();
        badH5.put("imageUrl", "https://assets.example/after-sales.png");
        badH5.put("imageTarget", Map.of("type", "H5", "url", "https://evil.example/x"));
        invalidConfigs.add(badH5);
        Map<String, Object> badNative = new LinkedHashMap<>();
        badNative.put("imageUrl", "https://assets.example/after-sales.png");
        badNative.put("storeTarget", Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", Map.of("dealershipcode", "D001")));
        invalidConfigs.add(badNative);
        Map<String, Object> badTitleKey = new LinkedHashMap<>();
        badTitleKey.put("imageUrl", "https://assets.example/after-sales.png");
        badTitleKey.put("titleKey", "foo");
        invalidConfigs.add(badTitleKey);
        Map<String, Object> badTitleType = new LinkedHashMap<>();
        badTitleType.put("imageUrl", "https://assets.example/after-sales.png");
        badTitleType.put("titleKey", 123);
        invalidConfigs.add(badTitleType);
        for (Map<String, Object> config : invalidConfigs) {
            ServiceException error = assertThrows(ServiceException.class, () -> saveDraft(0, List.of(),
                    List.of(afterSalesGrid(), afterSalesComponent(40, config))));
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, error.getErrorCode());
        }
        ServiceException badItems = assertThrows(ServiceException.class, () -> saveDraft(0, List.of(),
                List.of(afterSalesGrid(), ServicePageSaveCmd.Component.builder()
                        .type("SERVICE_AFTER_SALES").sortNo(40)
                        .config(Map.of("imageUrl", "https://assets.example/after-sales.png"))
                        .items(List.of(item("edit", 10, null))).build())));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, badItems.getErrorCode());
        assertTrue(badItems.getMessage().contains("items"));
        assertEquals(0, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"));

        // 草稿保存：显式四目标 + 默认缺省组件；配置不含 sortNo，items 空
        Map<String, Object> configured = new LinkedHashMap<>();
        configured.put("titleKey", "");
        configured.put("imageUrl", "https://assets.example/after-sales.png");
        configured.put("visible", true);
        configured.put("radiusMeters", 8000);
        configured.put("imageTarget", Map.of("type", "H5", "url", h5Url));
        configured.put("storeTarget", Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", Map.of("dealershipCode", "D001")));
        configured.put("bookingTarget", Map.of("type", "NATIVE",
                "routeCode", "service.aftersales.booking", "params", Map.of("dealershipCode", "D001")));
        configured.put("moreTarget", Map.of("type", "NONE"));
        ServicePageData draft = saveDraft(0, List.of(), List.of(
                afterSalesGrid(), afterSalesComponent(40, configured),
                afterSalesComponent(50, Map.of("imageUrl", "https://assets.example/after-sales-2.png"))));
        assertEquals(1, draft.getPage().getLockVersion());
        String draftPageId = draft.getPage().getPageId();
        List<ServiceComponentData> saved = contentService.load(draftPageId);
        assertEquals(3, saved.size());
        ServiceComponentData configuredData = saved.get(1);
        Map<String, Object> savedConfig = configuredData.getComponent().getConfig();
        assertEquals(List.of("titleKey", "imageUrl", "visible", "radiusMeters", "imageTarget",
                "storeTarget", "bookingTarget", "moreTarget"), List.copyOf(savedConfig.keySet()));
        assertEquals("", savedConfig.get("titleKey"));
        assertEquals(8000, savedConfig.get("radiusMeters"));
        assertEquals(Map.of("type", "H5", "url", h5Url), savedConfig.get("imageTarget"));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", Map.of("dealershipCode", "D001")), savedConfig.get("storeTarget"));
        assertEquals(Map.of("type", "NONE"), savedConfig.get("moreTarget"));
        assertFalse(savedConfig.containsKey("sortNo"));
        assertTrue(configuredData.getItems().isEmpty());
        Map<String, Object> defaults = saved.get(2).getComponent().getConfig();
        assertEquals("service_after_sales_title", defaults.get("titleKey"));
        assertEquals(true, defaults.get("visible"));
        assertEquals(5000, defaults.get("radiusMeters"));
        assertEquals(Map.of("type", "NONE"), defaults.get("imageTarget"));
        assertEquals(Map.of("type", "NONE"), defaults.get("storeTarget"));
        assertEquals(Map.of("type", "NONE"), defaults.get("bookingTarget"));
        assertEquals(Map.of("type", "NONE"), defaults.get("moreTarget"));
        assertTrue(saved.get(2).getItems().isEmpty());

        // 草稿预览：与手机契约同构、preview=true、无 titleKey/items/conditions/targeting、不物化不改指针
        ServicePageView preview = pageAppService.preview(draftPageId, Map.of(), Map.of());
        assertEquals(true, preview.toView().get("preview"));
        List<Map<String, Object>> previewComponents = components(preview.toView());
        assertEquals("SERVICE_AFTER_SALES", previewComponents.get(1).get("type"));
        assertEquals(8000, previewComponents.get(1).get("radiusMeters"));
        assertEquals("https://assets.example/after-sales.png", previewComponents.get(1).get("imageUrl"));
        assertEquals("", previewComponents.get(1).get("titleKey"));
        assertEquals("service_after_sales_title", previewComponents.get(2).get("titleKey"));
        assertFalse(previewComponents.get(1).containsKey("items"));
        assertFalse(previewComponents.get(1).containsKey("conditions"));
        assertFalse(previewComponents.get(1).containsKey("targeting"));
        assertEquals(0, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"
                + " AND page_version > 0"));
        assertNull(pageRepository.findCurrentPage(PAGE_CODE).orElse(null));

        // 发布 v1：物化配置/空 items、哈希自洽；手机读取平铺字段、无 ETag、忽略 If-None-Match 始终 200
        ServicePage v1 = publish("req-after-sales-1", null, 1, "IMMEDIATE", null, null);
        List<ServiceComponentData> releaseContent = contentService.load(v1.getPageId());
        assertEquals(3, releaseContent.size());
        assertTrue(releaseContent.get(1).getItems().isEmpty());
        assertTrue(releaseContent.get(2).getItems().isEmpty());
        assertEquals(configuredData.getComponent().getConfig(), releaseContent.get(1)
                .getComponent().getConfig());
        assertEquals(ServiceContentHash.componentHash(releaseContent.get(1).getComponent(),
                releaseContent.get(1).getItems()),
                releaseContent.get(1).getComponent().getContentHash());
        List<String> releaseHashes = releaseContent.stream()
                .map(data -> data.getComponent().getContentHash()).toList();
        assertEquals(ServiceContentHash.pageHash(v1, releaseHashes), v1.getContentHash());

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                        new MobileServiceController(mobileQueryAppService))
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new JsonConverter())
                .build();
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(jsonPath("$.data.releaseId").value(v1.getPageId()))
                .andExpect(jsonPath("$.data.components[0].type").value("SERVICE_GRID"))
                .andExpect(jsonPath("$.data.components[1].type").value("SERVICE_AFTER_SALES"))
                .andExpect(jsonPath("$.data.components[1].imageUrl")
                        .value("https://assets.example/after-sales.png"))
                .andExpect(jsonPath("$.data.components[1].visible").value(true))
                .andExpect(jsonPath("$.data.components[1].radiusMeters").value(8000))
                .andExpect(jsonPath("$.data.components[1].sortNo").value(40))
                .andExpect(jsonPath("$.data.components[1].imageTarget.type").value("H5"))
                .andExpect(jsonPath("$.data.components[1].imageTarget.url").value(h5Url))
                .andExpect(jsonPath("$.data.components[1].storeTarget.type").value("NATIVE"))
                .andExpect(jsonPath("$.data.components[1].storeTarget.routeCode")
                        .value("service.aftersales.store"))
                .andExpect(jsonPath("$.data.components[1].storeTarget.params.dealershipCode")
                        .value("D001"))
                .andExpect(jsonPath("$.data.components[1].bookingTarget.type").value("NATIVE"))
                .andExpect(jsonPath("$.data.components[1].moreTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[1].titleKey").value(""))
                .andExpect(jsonPath("$.data.components[1].items").doesNotExist())
                .andExpect(jsonPath("$.data.components[1].conditions").doesNotExist())
                .andExpect(jsonPath("$.data.targeting").doesNotExist())
                .andExpect(jsonPath("$.data.components[2].titleKey")
                        .value("service_after_sales_title"))
                .andExpect(jsonPath("$.data.components[2].radiusMeters").value(5000))
                .andExpect(jsonPath("$.data.components[2].imageTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[2].imageUrl")
                        .value("https://assets.example/after-sales-2.png"));
        // 旧发布版本兼容：模拟库中历史 config_json 缺 titleKey，无需迁移/重新发布仍默认下发
        jdbcTemplate.update("UPDATE cms_service_page_component SET config_json ="
                + " JSON_REMOVE(config_json, '$.titleKey') WHERE page_id = ? AND sort_no = 50",
                v1.getPageId());
        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("If-None-Match", "\"" + v1.getPageId() + "\""))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(jsonPath("$.data.releaseId").value(v1.getPageId()))
                .andExpect(jsonPath("$.data.components[1].radiusMeters").value(8000))
                .andExpect(jsonPath("$.data.components[1].titleKey").value(""))
                .andExpect(jsonPath("$.data.components[2].titleKey")
                        .value("service_after_sales_title"));

        // 历史快照详情 + 复制为草稿（新 componentId、保留配置与空条目、不改历史/当前指针）
        ServicePageData releaseDetail = pageAppService.releaseDetail(v1.getPageId());
        assertEquals("SERVICE_AFTER_SALES", releaseDetail.getComponents().get(1).getComponent()
                .getComponentType().name());
        List<String> releaseComponentIds = contentService.load(v1.getPageId()).stream()
                .map(data -> data.getComponent().getComponentId()).toList();
        ServicePageData copied = pageAppService.copyToDraft(v1.getPageId(), OPERATOR);
        List<ServiceComponentData> copiedContent = contentService.load(copied.getPage().getPageId());
        assertEquals(3, copiedContent.size());
        assertEquals(8000, copiedContent.get(1).getComponent().getConfig().get("radiusMeters"));
        assertEquals("", copiedContent.get(1).getComponent().getConfig().get("titleKey"));
        assertEquals(Map.of("type", "H5", "url", h5Url),
                copiedContent.get(1).getComponent().getConfig().get("imageTarget"));
        assertTrue(copiedContent.get(1).getItems().isEmpty());
        assertTrue(copiedContent.get(2).getItems().isEmpty());
        assertFalse(releaseComponentIds.contains(copiedContent.get(1).getComponent().getComponentId()));
        assertEquals(v1.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());

        // 历史非法草稿（售后组件被塞入条目）发布二次校验 105024，不静默清空且整体回滚
        String copiedAfterSalesId = copiedContent.get(1).getComponent().getComponentId();
        jdbcTemplate.update("INSERT INTO cms_service_page_item (item_id, component_id, entry_key, title_key,"
                + " target_type, login_required, sort_no, display_snapshot, create_time, modify_time)"
                + " VALUES ('si_corrupt_after_sales', ?, 'edit', 'edit', 'NONE', 0, 10,"
                + " JSON_OBJECT('entryKey', 'edit'), UTC_TIMESTAMP(3), UTC_TIMESTAMP(3))",
                copiedAfterSalesId);
        ServiceException publishBad = assertThrows(ServiceException.class, () -> publish(
                "req-after-sales-bad", v1.getPageId(), copied.getPage().getLockVersion(),
                "IMMEDIATE", null, null));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, publishBad.getErrorCode());
        assertTrue(publishBad.getMessage().contains("items"));
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page WHERE page_code = 'SERVICE'"
                + " AND page_version > 0"));
        assertEquals(v1.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_service_page_item WHERE item_id ="
                + " 'si_corrupt_after_sales'"));
        jdbcTemplate.update("DELETE FROM cms_service_page_item WHERE item_id = 'si_corrupt_after_sales'");

        // 发布 v2，再回滚：复制 v1 为新草稿并发布 v3，线上恢复 v1 配置
        ServicePage v2 = publish("req-after-sales-2", v1.getPageId(),
                copied.getPage().getLockVersion(), "IMMEDIATE", null, null);
        assertEquals(2, v2.getPageVersion());
        ServicePageData rollbackDraft = pageAppService.copyToDraft(v1.getPageId(), OPERATOR);
        ServicePage v3 = publish("req-after-sales-rollback", v2.getPageId(),
                rollbackDraft.getPage().getLockVersion(), "IMMEDIATE", null, null);
        assertEquals(3, v3.getPageVersion());
        ServicePageView afterRollback = mobileQueryAppService.current(Map.of());
        assertEquals(v3.getPageId(), afterRollback.getReleaseId());
        Map<String, Object> rollbackAfterSales = components(afterRollback.toView()).get(1);
        assertEquals("", rollbackAfterSales.get("titleKey"));
        assertEquals(8000, rollbackAfterSales.get("radiusMeters"));
        assertEquals(Map.of("type", "H5", "url", h5Url), rollbackAfterSales.get("imageTarget"));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", Map.of("dealershipCode", "D001")), rollbackAfterSales.get("storeTarget"));

        // 定时发布与取消沿用既有治理（唯一待生效、当前不变）
        ServicePage scheduled = publish("req-after-sales-sched", v3.getPageId(),
                rollbackDraft.getPage().getLockVersion(), "SCHEDULED",
                Instant.now().plus(3600, ChronoUnit.SECONDS), null);
        assertEquals(ServicePageStatus.SCHEDULED, scheduled.getStatus());
        assertEquals(v3.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());
        ServicePage canceled = publishAppService.cancelSchedule(PAGE_CODE, OPERATOR);
        assertEquals(ServicePageStatus.CANCELED, canceled.getStatus());
        assertEquals(v3.getPageId(), pageRepository.findCurrentPage(PAGE_CODE).orElseThrow().getPageId());

        // 立即下线：手机 105025，历史保留
        ServicePage offline = publishAppService.offline(PAGE_CODE, OPERATOR, null,
                "req-after-sales-off");
        assertEquals(v3.getPageId(), offline.getPageId());
        assertEquals(ServicePageStatus.OFFLINE, offline.getStatus());
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value(105025));
    }

    private ServicePageSaveCmd.Component afterSalesGrid() {
        return grid(10, "convenient_service", 4, List.of(item("roadside_assistance", 10, null)));
    }

    private ServicePageSaveCmd.Component afterSalesComponent(int sortNo, Map<String, Object> config) {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_AFTER_SALES").sortNo(sortNo).config(config).build();
    }

    private ServicePageSaveCmd.Component energyGrid() {
        return grid(10, "convenient_service", 4, List.of(item("roadside_assistance", 10, null)));
    }

    private ServicePageSaveCmd.Component energyComponent(int sortNo, Map<String, Object> config) {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_ENERGY").sortNo(sortNo).config(config).build();
    }

    private List<ServicePageSaveCmd.Component> energyComponents() {
        return List.of(
                energyGrid(),
                energyComponent(40, Map.of("titleKey", "service_energy_title", "visible", true,
                        "radiusMeters", 50000, "onlyAvailable", true, "sourceScope", "REAL")),
                energyComponent(50, Map.of()));
    }

    private ServicePageData saveDraft(int lockVersion, List<Map<String, Object>> targeting,
                                      List<ServicePageSaveCmd.Component> components) {
        return pageAppService.save(ServicePageSaveCmd.builder()
                .pageCode(PAGE_CODE)
                .lockVersion(lockVersion)
                .targeting(targeting)
                .components(components)
                .operator(OPERATOR)
                .build());
    }

    private ServicePagePublishCmd publishCmd(String requestId, String expectedReleaseId, int lockVersion,
                                             String publishType, Instant effectiveAt, Instant expireAt) {
        return ServicePagePublishCmd.builder()
                .pageCode(PAGE_CODE).requestId(requestId).expectedReleaseId(expectedReleaseId)
                .lockVersion(lockVersion).publishType(publishType)
                .effectiveAt(effectiveAt).expireAt(expireAt).operator(OPERATOR).build();
    }

    private ServicePage publish(String requestId, String expectedReleaseId, int lockVersion,
                                String publishType, Instant effectiveAt, Instant expireAt) {
        return publishAppService.publish(publishCmd(requestId, expectedReleaseId, lockVersion,
                publishType, effectiveAt, expireAt)).getPage();
    }

    private List<ServicePageSaveCmd.Component> defaultComponents() {
        return defaultComponents(4);
    }

    private List<ServicePageSaveCmd.Component> defaultComponents(int columns) {
        return List.of(
                grid(10, "convenient_service", columns, List.of(
                        item("pickup_delivery", 10, null), item("data_service", 20, null),
                        item("roadside_assistance", 30, null), item("edit", 40, null))),
                grid(20, "vehicle_service", columns, List.of(
                        item("service_booking", 10, null), item("roadside_assistance", 20, null),
                        item("pickup_service", 30, null), item("vehicle_damage_report", 40, null),
                        item("maintenance_report", 50, null))),
                grid(30, "vehicle_tools", columns, List.of(
                        item("user_manual", 10, null), item("warranty_policy", 20, null),
                        item("indicator_lights_explanation", 30, null),
                        item("about_vehicle", 40, null))));
    }

    private List<ServicePageSaveCmd.Component> fullComponents(int gridColumns, int intervalSeconds) {
        return List.of(
                grid(10, "convenient_service", gridColumns, List.of(
                        item("roadside_assistance", 10, null), item("pickup_delivery", 20, null))),
                ServicePageSaveCmd.Component.builder().type("SERVICE_BANNER").sortNo(20)
                        .config(Map.of("titleKey", "vehicle_service", "intervalSeconds", intervalSeconds))
                        .items(List.of(ServicePageSaveCmd.Item.builder()
                                .entryKey("edit").titleKey("edit").sortNo(10)
                                .imageUrl("https://assets.example/banner.png")
                                .target(ServiceTarget.none()).build())).build(),
                ServicePageSaveCmd.Component.builder().type("SERVICE_NOTICE").sortNo(30)
                        .config(Map.of("titleKey", "service_notice_title", "bodyKey", "service_notice_body"))
                        .build());
    }

    private ServicePageSaveCmd.Component grid(int sortNo, String titleKey, int columns,
                                              List<ServicePageSaveCmd.Item> items) {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(sortNo)
                .config(Map.of("titleKey", titleKey, "columns", columns))
                .items(items).build();
    }

    private ServicePageSaveCmd.Item item(String entryKey, int sortNo,
                                         List<Map<String, Object>> conditions) {
        return ServicePageSaveCmd.Item.builder()
                .entryKey(entryKey).titleKey(titleKeyFor(entryKey)).sortNo(sortNo)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY).value(entryKey).build())
                .target(ServiceTarget.none())
                .conditions(conditions == null ? List.of() : conditions)
                .build();
    }

    private String titleKeyFor(String entryKey) {
        if ("pickup_delivery".equals(entryKey)) {
            return "pick_up_and_drop_off";
        }
        if ("pickup_service".equals(entryKey)) {
            return "pick_up_service";
        }
        return entryKey;
    }

    private void runSeedScript() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V1.1.11__seed_service_default_page.sql");
        String sql = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        StringBuilder cleaned = new StringBuilder();
        for (String line : sql.split("\\n")) {
            if (!line.trim().startsWith("#")) {
                cleaned.append(line).append('\n');
            }
        }
        for (String statement : cleaned.toString().split(";")) {
            if (!statement.trim().isEmpty()) {
                jdbcTemplate.execute(statement.trim());
            }
        }
    }

    private String stableBucket(String seed) {
        int bucketCount = 100;
        long value = Long.parseLong(HexSha256.ofUtf8(seed).substring(0, 8), 16);
        return String.valueOf(value % bucketCount);
    }

    private String accountWithDifferentBucket(String bucket) {
        return accountWithDifferentBucketFrom(bucket, "acct_other_");
    }

    private String accountWithDifferentBucketFrom(String bucket, String prefix) {
        for (int i = 0; i < 100; i++) {
            String candidate = prefix + i;
            if (!stableBucket("account:" + candidate).equals(bucket)) {
                return candidate;
            }
        }
        throw new IllegalStateException("无法找到不同分桶账号");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> components(Map<String, Object> view) {
        return (List<Map<String, Object>>) view.get("components");
    }

    @SuppressWarnings("unchecked")
    private List<String> itemEntries(Map<String, Object> component) {
        List<Map<String, Object>> items = (List<Map<String, Object>>) component.get("items");
        return items.stream().map(item -> String.valueOf(item.get("entryKey"))).toList();
    }

    private int count(String sql, Object... args) {
        Integer value = jdbcTemplate.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    private int countIndex(String table, String index) {
        return count("SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics"
                + " WHERE table_schema = DATABASE() AND table_name = ? AND index_name = ?", table, index);
    }

    private static final class JsonConverter extends MappingJackson2HttpMessageConverter {
        private JsonConverter() {
            super(JsonTestSupport.objectMapper());
        }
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
    @ComponentScan(basePackages = "net.hwyz.iov.cloud.mkt.cms.service",
            excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = CmsApplication.class))
    @Import({MyBatisPlusConfig.class, MyBatisMetaObjectHandler.class})
    @MapperScan("net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper")
    static class TestApplication {
    }
}
