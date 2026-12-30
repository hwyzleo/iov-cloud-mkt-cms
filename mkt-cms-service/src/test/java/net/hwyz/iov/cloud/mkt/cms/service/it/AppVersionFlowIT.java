package net.hwyz.iov.cloud.mkt.cms.service.it;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusLanguageDriverAutoConfiguration;
import com.github.pagehelper.autoconfigure.PageHelperAutoConfiguration;
import net.hwyz.iov.cloud.edd.oss.api.service.ImageService;
import net.hwyz.iov.cloud.framework.mysql.config.MyBatisMetaObjectHandler;
import net.hwyz.iov.cloud.framework.mysql.config.MyBatisPlusConfig;
import net.hwyz.iov.cloud.mkt.cms.service.CmsApplication;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionActionCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionCreateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionPolicySaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionUpdateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.AppVersionAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.AppVersionCheckAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionObjectType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationLog;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreCommunitySearchGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreUserSearchGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ServiceVehicleContextGateway;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * App 版本管理子域真实 MySQL 集成测试（MKT-CMS-DSN-CR-017 §11）。
 * <p>
 * 执行方式（需要本地或 CI MySQL）：
 * <pre>
 * mvn test -Dit.mysql.password=&lt;password&gt; [-Dit.mysql.username=root] \
 *          [-Dit.mysql.host=127.0.0.1] [-Dit.mysql.db=db_cms_app_version_it]
 * </pre>
 * 未提供密码时显式跳过（不伪造通过）；覆盖 Flyway V1.0.0～V1.1.12 全量迁移、
 * 三表唯一键/索引/无 environment 字段、完整发布/策略/日志事务与检查算法。
 *
 * @author hwyz_leo
 */
@EnabledIfSystemProperty(named = "it.mysql.password", matches = ".+")
@SpringBootTest(classes = AppVersionFlowIT.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.cloud.nacos.config.enabled=false",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.datasource.url=jdbc:mysql://${it.mysql.host:127.0.0.1}:3306/${it.mysql.db:db_cms_app_version_it}"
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
                "cms.app-version.allowed-platform-channels=IOS:APP_STORE",
                "cms.app-version.allowed-store-hosts=apps.apple.com,itunes.apple.com"
        })
class AppVersionFlowIT {

    private static final String OPERATOR = "tester";

    @Autowired
    private AppVersionAppService appService;
    @Autowired
    private AppVersionCheckAppService checkService;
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
        jdbcTemplate.update("DELETE FROM cms_app_version_operation_log");
        jdbcTemplate.update("DELETE FROM cms_app_version_policy");
        jdbcTemplate.update("DELETE FROM cms_app_version");
    }

    @Test
    @DisplayName("AT：V1.1.12 三表/唯一键/索引/JSON 列落地，无 environment 字段")
    void 迁移与表结构() {
        for (String table : new String[]{"cms_app_version", "cms_app_version_policy",
                "cms_app_version_operation_log"}) {
            assertEquals(1, count("SELECT COUNT(*) FROM information_schema.tables"
                    + " WHERE table_schema = DATABASE() AND table_name = ?", table), "缺少表: " + table);
        }
        assertEquals(1, countIndex("cms_app_version", "uk_app_version_id"));
        assertEquals(1, countIndex("cms_app_version", "uk_app_version_platform_channel_name"));
        assertEquals(1, countIndex("cms_app_version", "idx_app_version_lookup"));
        assertEquals(1, countIndex("cms_app_version", "idx_app_version_created"));
        assertEquals(1, countIndex("cms_app_version_policy", "uk_app_version_policy_id"));
        assertEquals(1, countIndex("cms_app_version_policy", "uk_app_version_policy_platform_channel"));
        assertEquals(1, countIndex("cms_app_version_operation_log", "uk_app_version_operation_log_id"));
        assertEquals(1, countIndex("cms_app_version_operation_log", "idx_app_version_operation_object"));
        assertEquals(1, countIndex("cms_app_version_operation_log", "idx_app_version_operation_time"));
        assertEquals(1, countIndex("cms_app_version_operation_log", "idx_app_version_operation_action"));
        assertEquals(0, count("SELECT COUNT(*) FROM information_schema.columns"
                + " WHERE table_schema = DATABASE() AND table_name IN ('cms_app_version',"
                + " 'cms_app_version_policy', 'cms_app_version_operation_log')"
                + " AND column_name = 'environment'"));
        assertEquals(1, count("SELECT COUNT(*) FROM information_schema.columns"
                + " WHERE table_schema = DATABASE() AND table_name = 'cms_app_version'"
                + " AND column_name = 'release_notes_json' AND data_type = 'json'"));
    }

    @Test
    @DisplayName("AT：版本生命周期/渠道确认幂等/强制策略校验/检查算法/操作日志事务")
    void 完整流程与检查矩阵() {
        AppVersion created = appService.create(createCmd("1.0.0", "100", "OPTIONAL"));
        assertEquals(AppVersionStatus.DRAFT, created.getStatus());
        assertEquals(0, created.getLockVersion());
        assertFalse(created.isChannelConfirmed());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_app_version WHERE version_id = ?",
                created.getVersionId()));
        assertEquals(1, count("SELECT COUNT(*) FROM cms_app_version_operation_log"
                + " WHERE object_type = 'APP_VERSION' AND object_id = ? AND action = 'CREATE'",
                created.getVersionId()));
        assertCode(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT,
                () -> appService.create(createCmd("1.0.0", "101", "OPTIONAL")));

        AppVersion edited = appService.update(created.getVersionId(), updateCmd(0, "101"));
        assertEquals(1, edited.getLockVersion());
        assertEquals("101", edited.getBuildNumber());
        assertCode(AppVersionErrorCode.APP_VERSION_CONFLICT,
                () -> appService.update(created.getVersionId(), updateCmd(0, "102")));

        AppVersion confirmed = appService.confirmChannel(created.getVersionId(), actionCmd(1));
        assertTrue(confirmed.isChannelConfirmed());
        assertEquals(OPERATOR, confirmed.getChannelConfirmedBy());
        assertNotNull(confirmed.getChannelConfirmedAt());
        assertEquals(2, confirmed.getLockVersion());
        AppVersion idempotent = appService.confirmChannel(created.getVersionId(), actionCmd(2));
        assertEquals(2, idempotent.getLockVersion());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_app_version_operation_log"
                + " WHERE object_id = ? AND action = 'CONFIRM_CHANNEL'", created.getVersionId()));

        AppVersion published = appService.publish(created.getVersionId(), actionCmd(2));
        assertEquals(AppVersionStatus.PUBLISHED, published.getStatus());
        assertEquals(OPERATOR, published.getPublishedBy());
        assertNotNull(published.getPublishedAt());
        assertEquals(3, published.getLockVersion());
        assertCode(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT,
                () -> appService.publish(created.getVersionId(), actionCmd(3)));

        Map<String, Object> check = checkService.check("IOS", "APP_STORE", "0.9.0", "99");
        assertEquals(true, check.get("hasUpdate"));
        assertEquals("OPTIONAL", check.get("updateType"));
        assertEquals(false, check.get("policyEnabled"));

        // 强制策略：存在最高已发布且已确认的 1.0.0，最低 1.0.0 可启用
        AppVersionPolicy policy = appService.savePolicy("IOS", "APP_STORE",
                policyCmd("1.0.0", true, 0));
        assertTrue(policy.isEnabled());
        assertEquals(0, policy.getLockVersion());
        assertEquals(1, count("SELECT COUNT(*) FROM cms_app_version_operation_log"
                + " WHERE object_type = 'POLICY' AND object_id = ? AND action = 'POLICY_UPDATE'",
                policy.getPolicyId()));

        // 强制策略生效期间发布未确认版本拒绝
        AppVersion next = appService.create(createCmd("1.1.0", "110", "OPTIONAL"));
        assertCode(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                () -> appService.publish(next.getVersionId(), actionCmd(0)));
        appService.confirmChannel(next.getVersionId(), actionCmd(0));
        appService.publish(next.getVersionId(), actionCmd(1));

        // 更新策略最低版本到 1.1.0（最高已发布 1.1.0 已确认）
        AppVersionPolicy policy2 = appService.savePolicy("IOS", "APP_STORE",
                policyCmd("1.1.0", true, 0));
        assertEquals(1, policy2.getLockVersion());
        Map<String, Object> force = checkService.check("IOS", "APP_STORE", "1.0.0", "101");
        assertEquals("FORCE", force.get("updateType"));
        assertEquals("1.1.0", force.get("minSupportedVersion"));
        assertEquals(true, force.get("policyEnabled"));
        @SuppressWarnings("unchecked")
        Map<String, Object> latest = (Map<String, Object>) force.get("latestVersion");
        assertEquals("1.1.0", latest.get("versionName"));

        // 停用最高版本后不再被检查返回；策略仍启用但异常无候选 -> 无更新 NONE 不报错
        AppVersion latestVersion = appService.detail(next.getVersionId());
        appService.disable(next.getVersionId(), actionCmd(latestVersion.getLockVersion()));
        Map<String, Object> afterDisable = checkService.check("IOS", "APP_STORE", "1.0.0", "101");
        assertEquals(false, afterDisable.get("hasUpdate"));
        assertEquals("NONE", afterDisable.get("updateType"));
        assertNull(afterDisable.get("latestVersion"));
        assertEquals(true, afterDisable.get("policyEnabled"));

        // 停用策略后不再因最低版本强制
        appService.savePolicy("IOS", "APP_STORE", policyCmd("1.1.0", false, 1));
        Map<String, Object> policyOff = checkService.check("IOS", "APP_STORE", "1.0.0", "101");
        assertEquals(false, policyOff.get("hasUpdate"));
        assertEquals(false, policyOff.get("policyEnabled"));
        assertNull(policyOff.get("minSupportedVersion"));

        // 操作日志过滤与排序
        List<AppVersionOperationLog> logs = appService.operationLogs(
                AppVersionOperationSearchCriteria.builder()
                        .objectType(AppVersionObjectType.APP_VERSION)
                        .objectId(created.getVersionId())
                        .operator(OPERATOR).build());
        assertTrue(logs.stream().anyMatch(item -> item.getAction() == AppVersionAction.PUBLISH));
        assertTrue(logs.stream().allMatch(item -> item.getOperatedAt() != null));
        List<AppVersionOperationLog> publishes = appService.operationLogs(
                AppVersionOperationSearchCriteria.builder()
                        .objectType(AppVersionObjectType.APP_VERSION)
                        .action(AppVersionAction.PUBLISH).build());
        assertEquals(2, publishes.size());
        assertTrue(publishes.get(0).getOperatedAt().compareTo(publishes.get(1).getOperatedAt()) >= 0);
        Instant start = publishes.get(1).getOperatedAt();
        Instant end = publishes.get(0).getOperatedAt();
        assertEquals(2, appService.operationLogs(AppVersionOperationSearchCriteria.builder()
                .objectType(AppVersionObjectType.APP_VERSION)
                .action(AppVersionAction.PUBLISH).startTime(start).endTime(end).build()).size());
    }

    @Test
    @DisplayName("AT：多已发布版本按三段数值取最高，buildNumber 不影响判定，停用版本不返回")
    void 数值比较与可见性() {
        publishVersion("1.9.0", "900", "OPTIONAL");
        publishVersion("1.10.0", "1000", "OPTIONAL");
        AppVersion disabled = publishVersion("1.12.0", "1200", "FORCE");
        appService.disable(disabled.getVersionId(), actionCmd(2));
        // 未发布草稿不返回
        appService.create(createCmd("2.0.0", "2000", "FORCE"));

        Map<String, Object> result = checkService.check("IOS", "APP_STORE", "1.0.0", "999");
        assertEquals(true, result.get("hasUpdate"));
        assertEquals("OPTIONAL", result.get("updateType"));
        @SuppressWarnings("unchecked")
        Map<String, Object> latest = (Map<String, Object>) result.get("latestVersion");
        assertEquals("1.10.0", latest.get("versionName"));
        assertEquals("1000", latest.get("buildNumber"));

        Map<String, Object> equal = checkService.check("IOS", "APP_STORE", "1.10.0", "1");
        assertEquals(false, equal.get("hasUpdate"));
        assertEquals("NONE", equal.get("updateType"));
        Map<String, Object> higher = checkService.check("IOS", "APP_STORE", "1.11.0", "1");
        assertEquals(false, higher.get("hasUpdate"));
        assertEquals("NONE", higher.get("updateType"));
    }

    private AppVersion publishVersion(String name, String build, String updateType) {
        AppVersion version = appService.create(createCmd(name, build, updateType));
        appService.confirmChannel(version.getVersionId(), actionCmd(0));
        return appService.publish(version.getVersionId(), actionCmd(1));
    }

    private AppVersionCreateCmd createCmd(String versionName, String build, String updateType) {
        Map<String, Object> notes = new LinkedHashMap<>();
        notes.put("zh-CN", "修复已知问题并优化体验");
        notes.put("en", "Bug fixes and performance improvements");
        return AppVersionCreateCmd.builder()
                .platform("IOS").channel("APP_STORE").versionName(versionName)
                .buildNumber(build).updateType(updateType).releaseNotes(notes)
                .storeUrl("https://apps.apple.com/app/id123456789")
                .ext(Map.of("channelNote", "test"))
                .operator(OPERATOR).build();
    }

    private AppVersionUpdateCmd updateCmd(int lockVersion, String build) {
        Map<String, Object> notes = new LinkedHashMap<>();
        notes.put("zh-CN", "更新说明");
        return AppVersionUpdateCmd.builder()
                .lockVersion(lockVersion).buildNumber(build).updateType("OPTIONAL")
                .releaseNotes(notes).storeUrl("https://apps.apple.com/app/id123456789")
                .operator(OPERATOR).build();
    }

    private AppVersionActionCmd actionCmd(int lockVersion) {
        return AppVersionActionCmd.builder().lockVersion(lockVersion).operator(OPERATOR).build();
    }

    private AppVersionPolicySaveCmd policyCmd(String min, boolean enabled, int lockVersion) {
        return AppVersionPolicySaveCmd.builder()
                .minSupportedVersion(min).enabled(enabled).lockVersion(lockVersion)
                .operator(OPERATOR).build();
    }

    private void assertCode(AppVersionErrorCode expected, Runnable action) {
        AppVersionException exception = assertThrows(AppVersionException.class, action::run);
        assertEquals(expected.getCode(), exception.getErrorCode().getCode());
    }

    private int count(String sql, Object... args) {
        Integer value = jdbcTemplate.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    private int countIndex(String table, String index) {
        return count("SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics"
                + " WHERE table_schema = DATABASE() AND table_name = ? AND index_name = ?", table, index);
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
