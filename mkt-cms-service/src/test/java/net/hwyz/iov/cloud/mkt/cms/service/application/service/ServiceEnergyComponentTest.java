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
        ServiceMediaValidator media = new ServiceMediaValidator(
                new HashSet<>(properties.getAllowedAssetHosts()),
                new HashSet<>(properties.getAllowedH5Origins()),
                new HashSet<>(properties.getNativeRouteCodes()),
                new HashSet<>(properties.getNativeParamKeys()),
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
    @DisplayName("能源组件可与其他组件同页并参与内容哈希；配置变化改变哈希")
    void 能量组件哈希() {
        String hash1 = validate(configOf("service_energy_title", 5000, false, "ALL", true)).contentHash();
        String hash2 = validate(configOf("service_energy_title", 5000, true, "REAL", true)).contentHash();
        assertEquals(64, hash1.length());
        assertFalse(hash1.equals(hash2));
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
