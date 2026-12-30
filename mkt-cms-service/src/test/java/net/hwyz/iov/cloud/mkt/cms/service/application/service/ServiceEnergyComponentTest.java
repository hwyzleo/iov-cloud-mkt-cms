package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceConditionValidator;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceEnergyRules;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceMediaValidator;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.NativeRouteProperties;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 能源服务组件 SERVICE_ENERGY 配置矩阵、缺省补齐、零条目与发布二次校验单元测试
 * （MKT-CMS-DSN-CR-014 §2 / §9）。
 *
 * @author hwyz_leo
 */
@DisplayName("SERVICE_ENERGY 配置矩阵/缺省补齐/零条目")
class ServiceEnergyComponentTest {

    private static final String OPERATOR = "tester";
    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");

    private ServiceProperties properties;
    private ServicePageValidator validator;

    @BeforeEach
    void setUp() {
        properties = new ServiceProperties();
        properties.setAllowedAssetHosts(List.of("assets.example"));
        properties.setAllowedH5Origins(List.of("https://h5.example"));
        NativeRouteProperties nativeProperties = new NativeRouteProperties();
        nativeProperties.setRouteCodes(List.of("service.route", "energy.location"));
        nativeProperties.setParamKeys(List.of("id", "stationId", "from"));
        ServiceMediaValidator media = new ServiceMediaValidator(
                new HashSet<>(properties.getAllowedAssetHosts()),
                new HashSet<>(properties.getAllowedH5Origins()),
                new HashSet<>(nativeProperties.getRouteCodes()),
                new HashSet<>(nativeProperties.getParamKeys()),
                new HashSet<>(properties.getAllowedResourceKeys()));
        ServiceConditionValidator conditions = new ServiceConditionValidator(
                new HashSet<>(properties.getRegionCodes()), properties.getTargeting().getBucketCount());
        validator = new ServicePageValidator(properties, media, conditions);
    }

    @Test
    @DisplayName("缺省补齐：radiusMeters→5000、sourceScope→ALL、onlyAvailable→false、visible→true、titleKey 为空")
    void 缺省补齐() {
        Map<String, Object> config = configOf(null, null, null, null, null);
        ServicePageValidator.ValidatedContent content = validator.validateAndBuild(
                "sp_1", "SERVICE", null, List.of(gridComponent(), energyComponent(40, config)),
                OPERATOR, NOW);
        Map<String, Object> normalized = content.components().get(1).getComponent().getConfig();
        assertFalse(normalized.containsKey("titleKey"));
        assertEquals(true, normalized.get("visible"));
        assertEquals(5000, normalized.get("radiusMeters"));
        assertEquals(false, normalized.get("onlyAvailable"));
        assertEquals("ALL", normalized.get("sourceScope"));
        assertEquals(Map.of("type", "NONE"), normalized.get("mapTarget"));
        assertEquals(Map.of("type", "NONE"), normalized.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), normalized.get("moreTarget"));
        assertTrue(content.components().get(1).getItems().isEmpty());

        // 空 config / null config 同样补齐缺省
        ServicePageValidator.ValidatedContent empty = validator.validateAndBuild(
                "sp_1", "SERVICE", null, List.of(gridComponent(),
                        energyComponent(40, new LinkedHashMap<>())), OPERATOR, NOW);
        Map<String, Object> emptyConfig = empty.components().get(1).getComponent().getConfig();
        assertEquals(5000, emptyConfig.get("radiusMeters"));
        assertEquals("ALL", emptyConfig.get("sourceScope"));
        assertEquals(false, emptyConfig.get("onlyAvailable"));
        assertEquals(true, emptyConfig.get("visible"));
        assertEquals(Map.of("type", "NONE"), emptyConfig.get("mapTarget"));
        assertEquals(Map.of("type", "NONE"), emptyConfig.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), emptyConfig.get("moreTarget"));
    }

    @Test
    @DisplayName("radiusMeters 取值矩阵：99/100/5000/50000/50001、非整数与缺省")
    void 半径边界矩阵() {
        for (int valid : new int[]{100, 5000, 50000}) {
            Map<String, Object> config = new LinkedHashMap<>();
            config.put("radiusMeters", valid);
            ServicePageValidator.ValidatedContent content = validate(config);
            assertEquals(valid, energyConfig(content).get("radiusMeters"));
        }
        for (Object invalid : new Object[]{99, 50001, 100.5, "abc", "", true,
                List.of(100)}) {
            Map<String, Object> config = new LinkedHashMap<>();
            config.put("radiusMeters", invalid);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(config));
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("radiusMeters"),
                    "错误信息应指出 radiusMeters: " + exception.getMessage());
        }
        // 仅缺失/null 才补齐默认，非法值不被纠正为 5000
        Map<String, Object> nullRadius = new LinkedHashMap<>();
        nullRadius.put("radiusMeters", null);
        assertEquals(5000, energyConfig(validate(nullRadius)).get("radiusMeters"));
    }

    @Test
    @DisplayName("sourceScope 枚举矩阵：ALL/REAL/SIMULATED/非法/缺省")
    void 数据来源范围矩阵() {
        for (String scope : List.of("ALL", "REAL", "SIMULATED")) {
            Map<String, Object> config = new LinkedHashMap<>();
            config.put("sourceScope", scope);
            assertEquals(scope, energyConfig(validate(config)).get("sourceScope"));
        }
        for (Object invalid : new Object[]{"MIXED", "", "REAL_SIMULATED", 1, true}) {
            Map<String, Object> config = new LinkedHashMap<>();
            config.put("sourceScope", invalid);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(config));
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("sourceScope"));
        }
        Map<String, Object> missing = new LinkedHashMap<>();
        assertEquals("ALL", energyConfig(validate(missing)).get("sourceScope"));
    }

    @Test
    @DisplayName("onlyAvailable/visible 布尔矩阵：true/false/缺省，非布尔 105024")
    void 布尔配置矩阵() {
        for (boolean flag : new boolean[]{true, false}) {
            Map<String, Object> config = new LinkedHashMap<>();
            config.put("onlyAvailable", flag);
            config.put("visible", flag);
            Map<String, Object> normalized = energyConfig(validate(config));
            assertEquals(flag, normalized.get("onlyAvailable"));
            assertEquals(flag, normalized.get("visible"));
        }
        for (Object invalid : new Object[]{"true", "false", 1, 0, List.of(true)}) {
            Map<String, Object> only = new LinkedHashMap<>();
            only.put("onlyAvailable", invalid);
            ServiceException e1 = assertThrows(ServiceException.class, () -> validate(only));
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, e1.getErrorCode());
            assertTrue(e1.getMessage().contains("onlyAvailable"));

            Map<String, Object> visible = new LinkedHashMap<>();
            visible.put("visible", invalid);
            ServiceException e2 = assertThrows(ServiceException.class, () -> validate(visible));
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, e2.getErrorCode());
            assertTrue(e2.getMessage().contains("visible"));
        }
    }

    @Test
    @DisplayName("titleKey 白名单：空 / service_energy_title 通过，固定文案 key 与未知 key 拒绝")
    void 标题文案白名单() {
        ServicePageValidator.ValidatedContent empty = validate(new LinkedHashMap<>());
        assertNull(energyConfig(empty).get("titleKey"));
        Map<String, Object> nullTitle = new LinkedHashMap<>();
        nullTitle.put("titleKey", null);
        assertNull(energyConfig(validate(nullTitle)).get("titleKey"));
        Map<String, Object> blankTitle = new LinkedHashMap<>();
        blankTitle.put("titleKey", "  ");
        assertNull(energyConfig(validate(blankTitle)).get("titleKey"));

        Map<String, Object> title = new LinkedHashMap<>();
        title.put("titleKey", ServiceEnergyRules.TITLE_KEY);
        assertEquals("service_energy_title", energyConfig(validate(title)).get("titleKey"));

        for (String fixedKey : ServiceEnergyRules.FIXED_TEXT_KEYS) {
            Map<String, Object> fixed = new LinkedHashMap<>();
            fixed.put("titleKey", fixedKey);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(fixed),
                    "固定文案 key 不可作为标题: " + fixedKey);
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
        }
        Map<String, Object> otherWhitelisted = new LinkedHashMap<>();
        otherWhitelisted.put("titleKey", "convenient_service");
        assertThrows(ServiceException.class, () -> validate(otherWhitelisted));
    }

    @Test
    @DisplayName("visible/sortNo 规则：sortNo 必填且页内唯一，非法配置项拒绝")
    void 排序与配置白名单() {
        ServicePageSaveCmd.Component duplicateSort = energyComponent(10,
                configOf(null, 5000, false, "ALL", true));
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), duplicateSort), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, duplicate.getErrorCode());
        assertTrue(duplicate.getMessage().contains("sortNo"));

        ServicePageSaveCmd.Component negativeSort = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_ENERGY").sortNo(-1)
                .config(configOf(null, 5000, false, "ALL", true)).build();
        assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), negativeSort), OPERATOR, NOW));

        Map<String, Object> unknown = configOf(null, 5000, false, "ALL", true);
        unknown.put("columns", 4);
        ServiceException unknownKey = assertThrows(ServiceException.class,
                () -> validate(unknown));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, unknownKey.getErrorCode());
        assertTrue(unknownKey.getMessage().contains("columns"));
    }

    @Test
    @DisplayName("items 非空：保存与发布二次校验均 105024 且不静默清空；既有组件不回归")
    void 零条目拒绝保存与发布() {
        Map<String, Object> config = configOf(ServiceEnergyRules.TITLE_KEY, 5000, false, "ALL", true);
        ServicePageSaveCmd.Component withItem = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_ENERGY").sortNo(40).config(config)
                .items(List.of(gridItem("edit", 10))).build();
        ServiceException save = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), withItem), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, save.getErrorCode());
        assertTrue(save.getMessage().contains("items"));

        // 模拟历史非法草稿（绕过保存直接带条目）在发布前二次校验被拦截
        ServicePageComponent storedEnergy = ServicePageComponent.builder()
                .componentId("sc_energy").pageId("sp_1")
                .componentType(net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType.SERVICE_ENERGY)
                .sortNo(40).config(config).conditions(List.of()).build();
        ServicePageItem storedItem = ServicePageItem.builder().itemId("si_bad").componentId("sc_energy")
                .entryKey("edit").titleKey("edit").sortNo(10)
                .iconKind(ServiceIconKind.RESOURCE_KEY).iconValue("edit")
                .target(ServiceTarget.none()).conditions(List.of()).build();
        ServicePageSaveCmd corrupted = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(storedEnergy, List.of(storedItem))));
        ServiceException publishCheck = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sr_1", "SERVICE", corrupted.getTargeting(),
                        List.of(gridComponent(), corrupted.getComponents().get(0)), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, publishCheck.getErrorCode());
        assertTrue(publishCheck.getMessage().contains("items"));

        // SERVICE_NOTICE 仍零条目；SERVICE_GRID/SERVICE_BANNER 既有条目行为不回归
        ServicePageSaveCmd.Component noticeWithItem = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_NOTICE").sortNo(50)
                .config(Map.of("titleKey", "service_notice_title", "bodyKey", "service_notice_body"))
                .items(List.of(gridItem("edit", 10))).build();
        assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), noticeWithItem), OPERATOR, NOW));
        ServicePageSaveCmd.Component banner = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_BANNER").sortNo(60)
                .config(Map.of("intervalSeconds", 5))
                .items(List.of(ServicePageSaveCmd.Item.builder()
                        .entryKey("edit").titleKey("edit").sortNo(10)
                        .imageUrl("https://assets.example/b.png")
                        .target(ServiceTarget.none()).build())).build();
        ServicePageSaveCmd.Component notice = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_NOTICE").sortNo(50)
                .config(Map.of("titleKey", "service_notice_title", "bodyKey", "service_notice_body"))
                .build();
        ServicePageValidator.ValidatedContent mixed = validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridComponent(), energyComponent(40, config), notice, banner), OPERATOR, NOW);
        assertEquals(4, mixed.components().size());
        assertEquals(1, mixed.components().get(0).getItems().size());
        assertTrue(mixed.components().get(1).getItems().isEmpty());
        assertTrue(mixed.components().get(2).getItems().isEmpty());
        assertEquals(1, mixed.components().get(3).getItems().size());
    }

    @Test
    @DisplayName("能源组件可与其他组件同页并参与内容哈希；配置变化（含三个跳转位）改变哈希")
    void 能量组件哈希() {
        String hash1 = validate(configOf("service_energy_title", 5000, false, "ALL", true)).contentHash();
        String hash2 = validate(configOf("service_energy_title", 5000, true, "REAL", true)).contentHash();
        assertEquals(64, hash1.length());
        assertFalse(hash1.equals(hash2));

        // 缺失与显式 NONE 归一后同哈希
        Map<String, Object> explicitNone = configOf("service_energy_title", 5000, false, "ALL", true);
        explicitNone.put("mapTarget", Map.of("type", "NONE"));
        explicitNone.put("stationTarget", Map.of("type", "NONE"));
        explicitNone.put("moreTarget", Map.of("type", "NONE"));
        assertEquals(hash1, validate(explicitNone).contentHash());

        Map<String, Object> h5 = configOf("service_energy_title", 5000, false, "ALL", true);
        h5.put("mapTarget", target("H5", "https://h5.example/map?from=energy"));
        String hashH5 = validate(h5).contentHash();
        assertFalse(hash1.equals(hashH5));

        Map<String, Object> nativeTarget = configOf("service_energy_title", 5000, false, "ALL", true);
        nativeTarget.put("stationTarget", nativeTarget("service.route", Map.of("stationId", "S1")));
        String hashNative = validate(nativeTarget).contentHash();
        assertFalse(hash1.equals(hashNative));
        assertFalse(hashH5.equals(hashNative));
    }

    @Test
    @DisplayName("三个跳转位缺省/null/{type:NONE} 归一 NONE；保存与发布二次校验幂等且旧配置容错")
    void 三个跳转位缺省归一与发布二次校验() {
        Map<String, Object> missing = configOf(null, 5000, false, "ALL", true);
        assertAllNone(energyConfig(validate(missing)));

        Map<String, Object> nulls = configOf(null, 5000, false, "ALL", true);
        nulls.put("mapTarget", null);
        nulls.put("stationTarget", null);
        nulls.put("moreTarget", null);
        assertAllNone(energyConfig(validate(nulls)));

        Map<String, Object> explicit = configOf(null, 5000, false, "ALL", true);
        explicit.put("mapTarget", Map.of("type", "NONE"));
        explicit.put("stationTarget", Map.of("type", "NONE"));
        explicit.put("moreTarget", Map.of("type", "NONE"));
        Map<String, Object> explicitNormalized = energyConfig(validate(explicit));
        assertAllNone(explicitNormalized);
        assertEquals(List.of("type"), List.copyOf(((Map<?, ?>) explicitNormalized.get("mapTarget")).keySet()));

        // 发布二次校验：归一后的持久化配置再次解析幂等，目标原样保留
        Map<String, Object> configured = configOf("service_energy_title", 5000, false, "ALL", true);
        configured.put("mapTarget", target("H5", "https://h5.example/map"));
        configured.put("stationTarget", nativeTarget("service.route",
                Map.of("stationId", "configured-station", "from", "energy")));
        configured.put("moreTarget", target("NONE", null));
        ServicePageValidator.ValidatedContent saved = validate(configured);
        Map<String, Object> savedConfig = energyConfig(saved);
        ServicePageComponent stored = saved.components().stream()
                .filter(c -> c.getComponent().getComponentType()
                        == net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType.SERVICE_ENERGY)
                .findFirst().orElseThrow().getComponent();
        ServicePageSaveCmd publishCmd = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(stored, List.of())));
        ServicePageValidator.ValidatedContent republished = validator.validateAndBuild("sr_1", "SERVICE",
                publishCmd.getTargeting(), List.of(gridComponent(), publishCmd.getComponents().get(0)),
                OPERATOR, NOW);
        Map<String, Object> republishedConfig = energyConfig(republished);
        assertEquals(savedConfig.get("mapTarget"), republishedConfig.get("mapTarget"));
        assertEquals(savedConfig.get("stationTarget"), republishedConfig.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), republishedConfig.get("moreTarget"));

        // 旧持久化配置缺失三个跳转位：发布二次校验容错归一 NONE
        ServicePageComponent legacy = stored.toBuilder()
                .config(configOf("service_energy_title", 5000, false, "ALL", true)).build();
        ServicePageSaveCmd legacyCmd = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(legacy, List.of())));
        ServicePageValidator.ValidatedContent legacyPublished = validator.validateAndBuild("sr_2", "SERVICE",
                legacyCmd.getTargeting(), List.of(gridComponent(), legacyCmd.getComponents().get(0)),
                OPERATOR, NOW);
        assertAllNone(energyConfig(legacyPublished));

        // 历史非法持久化目标：发布二次校验 105024
        Map<String, Object> badStoredConfig = configOf("service_energy_title", 5000, false, "ALL", true);
        badStoredConfig.put("mapTarget", target("H5", "https://evil.example/x"));
        ServicePageComponent corrupt = stored.toBuilder().config(badStoredConfig).build();
        ServicePageSaveCmd corruptCmd = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(corrupt, List.of())));
        ServiceException publishError = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sr_3", "SERVICE", corruptCmd.getTargeting(),
                        List.of(gridComponent(), corruptCmd.getComponents().get(0)), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, publishError.getErrorCode());
        assertTrue(publishError.getMessage().contains("mapTarget"));
    }

    @Test
    @DisplayName("跳转位非法结构：非对象/非法 type/未知字段/字段类型错误均 105024 且指出字段")
    void 跳转位非法结构() {
        List<Object> invalids = new ArrayList<>();
        invalids.add("not-an-object");
        invalids.add(List.of("NONE"));
        invalids.add(1);
        invalids.add(Map.of());
        invalids.add(Map.of("type", "UNKNOWN"));
        invalids.add(Map.of("type", ""));
        invalids.add(Map.of("type", 1));
        invalids.add(Map.of("type", "NONE", "url", "https://h5.example/x"));
        invalids.add(Map.of("type", "H5", "url", "https://h5.example/x", "extra", "1"));
        invalids.add(Map.of("type", "NATIVE", "routeCode", "service.route", "extra", "1"));
        for (String field : List.of("mapTarget", "stationTarget", "moreTarget")) {
            for (Object invalid : invalids) {
                Map<String, Object> config = configOf(null, 5000, false, "ALL", true);
                config.put(field, invalid);
                ServiceException exception = assertThrows(ServiceException.class, () -> validate(config),
                        field + " 非法结构应拒绝: " + invalid);
                assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
                assertTrue(exception.getMessage().contains(field),
                        "错误信息应指出 " + field + ": " + exception.getMessage());
            }
        }
    }

    @Test
    @DisplayName("H5 目标：白名单 origin HTTPS 通过；非 https/缺 url/超 1024/非白名单/userinfo 均 105024")
    void H5目标白名单矩阵() {
        String validUrl = "https://h5.example/station/detail?from=energy&tab=map";
        Map<String, Object> config = configOf(null, 5000, false, "ALL", true);
        config.put("mapTarget", target("H5", validUrl));
        Map<String, Object> normalized = energyConfig(validate(config));
        Map<String, Object> view = targetMap(normalized.get("mapTarget"));
        assertEquals(Map.of("type", "H5", "url", validUrl), view);
        assertEquals(List.of("type", "url"), List.copyOf(view.keySet()));

        List<Object> invalids = new ArrayList<>();
        invalids.add(Map.of("type", "H5"));
        invalids.add(target("H5", ""));
        invalids.add(target("H5", "   "));
        invalids.add(target("H5", "http://h5.example/x"));
        invalids.add(target("H5", "https://evil.example/x"));
        invalids.add(target("H5", "https://user:pass@h5.example/x"));
        invalids.add(target("H5", "https://h5.example.evil/x"));
        invalids.add(target("H5", "h5.example/x"));
        invalids.add(target("H5", "https://h5.example/" + "a".repeat(1100)));
        invalids.add(Map.of("type", "H5", "url", 1024));
        for (Object invalid : invalids) {
            Map<String, Object> cfg = configOf(null, 5000, false, "ALL", true);
            cfg.put("mapTarget", invalid);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(cfg),
                    "非法 H5 应拒绝: " + invalid);
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("mapTarget"));
        }
    }

    @Test
    @DisplayName("NATIVE 目标：白名单 routeCode+params 通过；缺 routeCode/非白名单/敏感键/值超 256 等均 105024")
    void NATIVE目标白名单矩阵() {
        Map<String, Object> config = configOf(null, 5000, false, "ALL", true);
        config.put("mapTarget", nativeTarget("service.route",
                Map.of("id", "123", "stationId", "S1", "from", "energy")));
        Map<String, Object> normalized = energyConfig(validate(config));
        Map<String, Object> view = targetMap(normalized.get("mapTarget"));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.route",
                "params", Map.of("id", "123", "stationId", "S1", "from", "energy")), view);
        assertEquals(List.of("type", "routeCode", "params"), List.copyOf(view.keySet()));

        Map<String, Object> noParams = configOf(null, 5000, false, "ALL", true);
        noParams.put("moreTarget", Map.of("type", "NATIVE", "routeCode", "energy.location"));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "energy.location", "params", Map.of()),
                energyConfig(validate(noParams)).get("moreTarget"));

        List<Object> invalids = new ArrayList<>();
        invalids.add(Map.of("type", "NATIVE"));
        invalids.add(Map.of("type", "NATIVE", "routeCode", ""));
        invalids.add(Map.of("type", "NATIVE", "routeCode", "unknown.route"));
        invalids.add(Map.of("type", "NATIVE", "routeCode", 123));
        invalids.add(nativeTarget("service.route", Map.of("unknown", "1")));
        invalids.add(nativeTarget("service.route", Map.of("token", "abc")));
        invalids.add(nativeTarget("service.route", Map.of("session", "abc")));
        invalids.add(nativeTarget("service.route", Map.of("id", "a".repeat(257))));
        invalids.add(Map.of("type", "NATIVE", "routeCode", "service.route", "params", List.of("id")));
        invalids.add(Map.of("type", "NATIVE", "routeCode", "service.route",
                "params", Map.of("id", 123)));
        Map<String, Object> nullValue = new LinkedHashMap<>();
        nullValue.put("id", null);
        invalids.add(Map.of("type", "NATIVE", "routeCode", "service.route", "params", nullValue));
        for (Object invalid : invalids) {
            Map<String, Object> cfg = configOf(null, 5000, false, "ALL", true);
            cfg.put("stationTarget", invalid);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(cfg),
                    "非法 NATIVE 应拒绝: " + invalid);
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("stationTarget"));
        }
    }

    @Test
    @DisplayName("stationTarget 配置自带 stationId 时 CMS 原样保留/下发，不注入也不覆盖")
    void stationTarget保留配置值不注入站点id() {
        Map<String, Object> config = configOf(null, 5000, false, "ALL", true);
        config.put("stationTarget", nativeTarget("service.route",
                Map.of("stationId", "configured-station-id", "id", "100")));
        Map<String, Object> normalized = energyConfig(validate(config));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.route",
                "params", Map.of("stationId", "configured-station-id", "id", "100")),
                normalized.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), normalized.get("mapTarget"));
        assertEquals(Map.of("type", "NONE"), normalized.get("moreTarget"));

        String h5Url = "https://h5.example/station?stationId=configured-h5&from=energy";
        Map<String, Object> h5Config = configOf(null, 5000, false, "ALL", true);
        h5Config.put("stationTarget", target("H5", h5Url));
        Map<String, Object> h5Normalized = energyConfig(validate(h5Config));
        assertEquals(Map.of("type", "H5", "url", h5Url), h5Normalized.get("stationTarget"));

        String h5WithoutStation = "https://h5.example/station?from=energy";
        Map<String, Object> noStationConfig = configOf(null, 5000, false, "ALL", true);
        noStationConfig.put("stationTarget", target("H5", h5WithoutStation));
        assertEquals(Map.of("type", "H5", "url", h5WithoutStation),
                energyConfig(validate(noStationConfig)).get("stationTarget"));
    }

    private void assertAllNone(Map<String, Object> config) {
        assertEquals(Map.of("type", "NONE"), config.get("mapTarget"));
        assertEquals(Map.of("type", "NONE"), config.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), config.get("moreTarget"));
    }

    private Map<String, Object> target(String type, String url) {
        Map<String, Object> target = new LinkedHashMap<>();
        target.put("type", type);
        if (url != null) {
            target.put("url", url);
        }
        return target;
    }

    private Map<String, Object> nativeTarget(String routeCode, Map<String, String> params) {
        Map<String, Object> target = new LinkedHashMap<>();
        target.put("type", "NATIVE");
        target.put("routeCode", routeCode);
        target.put("params", new LinkedHashMap<>(params));
        return target;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> targetMap(Object value) {
        return (Map<String, Object>) value;
    }

    private ServicePageValidator.ValidatedContent validate(Map<String, Object> config) {
        return validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridComponent(), energyComponent(40, config)), OPERATOR, NOW);
    }

    private Map<String, Object> energyConfig(ServicePageValidator.ValidatedContent content) {
        ServiceComponentData data = content.components().stream()
                .filter(c -> c.getComponent().getComponentType()
                        == net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType.SERVICE_ENERGY)
                .findFirst().orElseThrow();
        return data.getComponent().getConfig();
    }

    private ServicePageSaveCmd.Component energyComponent(int sortNo, Map<String, Object> config) {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_ENERGY").sortNo(sortNo).config(config).build();
    }

    private Map<String, Object> configOf(String titleKey, Integer radiusMeters,
                                         Boolean onlyAvailable, String sourceScope, Boolean visible) {
        Map<String, Object> config = new LinkedHashMap<>();
        if (titleKey != null) {
            config.put("titleKey", titleKey);
        }
        if (visible != null) {
            config.put("visible", visible);
        }
        if (radiusMeters != null) {
            config.put("radiusMeters", radiusMeters);
        }
        if (onlyAvailable != null) {
            config.put("onlyAvailable", onlyAvailable);
        }
        if (sourceScope != null) {
            config.put("sourceScope", sourceScope);
        }
        return config;
    }

    private ServicePageSaveCmd.Component gridComponent() {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 4))
                .items(List.of(gridItem("roadside_assistance", 10))).build();
    }

    private ServicePageSaveCmd.Item gridItem(String entryKey, int sortNo) {
        return ServicePageSaveCmd.Item.builder()
                .entryKey(entryKey).titleKey(entryKey).sortNo(sortNo)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY).value(entryKey).build())
                .target(ServiceTarget.none()).build();
    }
}
