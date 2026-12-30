package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceAfterSalesRules;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceConditionValidator;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 售后服务组件 SERVICE_AFTER_SALES 配置矩阵、缺省补齐、零条目、目标白名单与哈希测试
 * （MKT-CMS-DSN-CR-016 §3 / §9 / AT-056）。
 *
 * @author hwyz_leo
 */
@DisplayName("SERVICE_AFTER_SALES 配置矩阵/缺省补齐/零条目/目标/哈希")
class ServiceAfterSalesComponentTest {

    private static final String OPERATOR = "tester";
    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final String IMAGE_URL = "https://assets.example/after-sales.png";

    private ServiceProperties properties;
    private ServicePageValidator validator;

    @BeforeEach
    void setUp() {
        properties = new ServiceProperties();
        properties.setAllowedAssetHosts(List.of("assets.example"));
        properties.setAllowedH5Origins(List.of("https://h5.example"));
        NativeRouteProperties nativeProperties = new NativeRouteProperties();
        nativeProperties.setRouteCodes(List.of(
                "service.aftersales.store", "service.aftersales.storeList", "service.aftersales.booking"));
        nativeProperties.setParamKeys(List.of("dealershipCode", "id"));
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
    @DisplayName("组件类型注册：SERVICE_AFTER_SALES 为零条目动态组件")
    void 组件类型注册() {
        assertEquals(true, ServiceComponentType.SERVICE_AFTER_SALES.zeroItem());
        assertEquals(true, ServiceComponentType.SERVICE_AFTER_SALES.dynamic());
        assertEquals(ServiceComponentType.SERVICE_AFTER_SALES,
                ServiceComponentType.parse("service_after_sales"));
        // 既有组件行为不变
        assertEquals(true, ServiceComponentType.SERVICE_ENERGY.zeroItem());
        assertEquals(true, ServiceComponentType.SERVICE_ENERGY.dynamic());
        assertEquals(true, ServiceComponentType.SERVICE_NOTICE.zeroItem());
        assertEquals(false, ServiceComponentType.SERVICE_NOTICE.dynamic());
        assertEquals(false, ServiceComponentType.SERVICE_GRID.zeroItem());
        assertEquals(false, ServiceComponentType.SERVICE_GRID.dynamic());
    }

    @Test
    @DisplayName("固定文案 key 共 10 个且顺序/内容符合需求，与能源 key 独立")
    void 固定文案key() {
        List<String> expected = List.of(
                "service_after_sales_booking",
                "service_after_sales_paused",
                "service_after_sales_more",
                "service_after_sales_empty",
                "service_after_sales_error",
                "service_after_sales_login_required",
                "service_after_sales_unbound",
                "service_after_sales_location_unauthorized",
                "service_after_sales_location_unavailable",
                "service_after_sales_location_last_known");
        assertEquals(expected, ServiceAfterSalesRules.FIXED_TEXT_KEYS);
        assertEquals(10, new HashSet<>(ServiceAfterSalesRules.FIXED_TEXT_KEYS).size());
        assertFalse(ServiceAfterSalesRules.FIXED_TEXT_KEYS.contains(ServiceAfterSalesRules.TITLE_KEY));
        assertEquals("service_after_sales_title", ServiceAfterSalesRules.TITLE_KEY);
        assertEquals(List.of("service_after_sales_title"), ServiceAfterSalesRules.TITLE_KEYS);
        assertEquals(List.of("imageTarget", "storeTarget", "bookingTarget", "moreTarget"),
                ServiceAfterSalesRules.TARGET_FIELDS);
        assertEquals(List.of("NATIVE", "H5", "NONE"), ServiceAfterSalesRules.TARGET_TYPES);
        assertEquals(100, ServiceAfterSalesRules.RADIUS_MIN);
        assertEquals(50000, ServiceAfterSalesRules.RADIUS_MAX);
        assertEquals(5000, ServiceAfterSalesRules.RADIUS_DEFAULT);
        assertEquals(true, ServiceAfterSalesRules.VISIBLE_DEFAULT);
    }

    @Test
    @DisplayName("缺省补齐：visible→true、radiusMeters→5000、四目标→NONE；sortNo 仅组件层不含 config")
    void 缺省补齐与sortNo组件层() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("imageUrl", IMAGE_URL);
        ServicePageValidator.ValidatedContent content = validate(config);
        ServiceComponentData data = afterSalesData(content);
        Map<String, Object> normalized = data.getComponent().getConfig();
        assertEquals(List.of("titleKey", "imageUrl", "visible", "radiusMeters", "imageTarget",
                "storeTarget", "bookingTarget", "moreTarget"), List.copyOf(normalized.keySet()));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, normalized.get("titleKey"));
        assertEquals(IMAGE_URL, normalized.get("imageUrl"));
        assertEquals(true, normalized.get("visible"));
        assertEquals(5000, normalized.get("radiusMeters"));
        assertAllNone(normalized);
        assertFalse(normalized.containsKey("sortNo"));
        assertEquals(40, data.getComponent().getSortNo());
        assertTrue(data.getItems().isEmpty());

        // 缺省字段为 null 时同样补齐；但 null imageUrl 必填校验失败
        Map<String, Object> nulls = new LinkedHashMap<>();
        nulls.put("imageUrl", IMAGE_URL);
        nulls.put("visible", null);
        nulls.put("radiusMeters", null);
        nulls.put("imageTarget", null);
        nulls.put("storeTarget", null);
        nulls.put("bookingTarget", null);
        nulls.put("moreTarget", null);
        Map<String, Object> nullNormalized = afterSalesData(validate(nulls)).getComponent().getConfig();
        assertEquals(true, nullNormalized.get("visible"));
        assertEquals(5000, nullNormalized.get("radiusMeters"));
        assertAllNone(nullNormalized);

        // 空 config / null config 缺 imageUrl -> 105024
        for (Map<String, Object> missing : java.util.Arrays.asList(new LinkedHashMap<String, Object>(), null)) {
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(missing));
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("imageUrl"));
        }
    }

    @Test
    @DisplayName("imageUrl 必填：HTTPS 绝对 URL + allowedAssetHosts；非字符串/空/非白名单/带凭证均 105024")
    void imageUrl矩阵() {
        Map<String, Object> trimmed = new LinkedHashMap<>();
        trimmed.put("imageUrl", "  " + IMAGE_URL + "  ");
        assertEquals(IMAGE_URL, afterSalesData(validate(trimmed)).getComponent().getConfig().get("imageUrl"));

        List<Object> invalids = new ArrayList<>();
        invalids.add(null);
        invalids.add("");
        invalids.add("   ");
        invalids.add(123);
        invalids.add(true);
        invalids.add(List.of(IMAGE_URL));
        invalids.add("http://assets.example/a.png");
        invalids.add("https://evil.example/a.png");
        invalids.add("https://user:pass@assets.example/a.png");
        invalids.add("assets.example/a.png");
        invalids.add("https://assets.example/" + "a".repeat(1100));
        for (Object invalid : invalids) {
            Map<String, Object> config = new LinkedHashMap<>();
            config.put("imageUrl", invalid);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(config),
                    "非法 imageUrl 应拒绝: " + invalid);
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("imageUrl"),
                    "错误信息应指出 imageUrl: " + exception.getMessage());
        }
    }

    @Test
    @DisplayName("visible 严格布尔：true/false/缺省/null 通过，字符串/数字/集合 105024")
    void visible矩阵() {
        for (boolean flag : new boolean[]{true, false}) {
            Map<String, Object> config = imageConfig();
            config.put("visible", flag);
            assertEquals(flag, afterSalesData(validate(config)).getComponent().getConfig().get("visible"));
        }
        for (Object invalid : new Object[]{"true", "false", 1, 0, List.of(true), Map.of("v", true)}) {
            Map<String, Object> config = imageConfig();
            config.put("visible", invalid);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(config),
                    "非法 visible 应拒绝: " + invalid);
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("visible"));
        }
    }

    @Test
    @DisplayName("radiusMeters 严格整数 100～50000，缺省 5000；越界/非整数/空串 105024")
    void radiusMeters矩阵() {
        for (Object valid : new Object[]{100, 5000, 50000, "100", " 5000 ", "50000"}) {
            Map<String, Object> config = imageConfig();
            config.put("radiusMeters", valid);
            Map<String, Object> normalized = afterSalesData(validate(config)).getComponent().getConfig();
            assertEquals(Integer.parseInt(String.valueOf(valid).trim()), normalized.get("radiusMeters"));
        }
        for (Object invalid : new Object[]{99, 50001, 100.5, "abc", "", "  ", "50000.5",
                true, List.of(100), Map.of("v", 100)}) {
            Map<String, Object> config = imageConfig();
            config.put("radiusMeters", invalid);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(config),
                    "非法 radiusMeters 应拒绝: " + invalid);
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("radiusMeters"),
                    "错误信息应指出 radiusMeters: " + exception.getMessage());
        }
    }

    @Test
    @DisplayName("config 键白名单：未知字段 105024（含 sortNo/sourceScope/onlyAvailable）")
    void 未知配置项() {
        for (String key : List.of("sortNo", "sourceScope", "onlyAvailable", "columns", "unknown")) {
            Map<String, Object> config = imageConfig();
            config.put(key, key.equals("sortNo") ? 40 : "x");
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(config),
                    "未知配置项应拒绝: " + key);
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains(key),
                    "错误信息应指出未知字段 " + key + ": " + exception.getMessage());
        }
    }

    @Test
    @DisplayName("titleKey 矩阵：缺省/null 归一默认；空白归一空串；合法值通过；非法非空/非字符串 105024")
    void titleKey矩阵() {
        // 缺字段 -> 存储默认 service_after_sales_title
        Map<String, Object> missing = imageConfig();
        assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                afterSalesData(validate(missing)).getComponent().getConfig().get("titleKey"));

        // null -> 存储默认
        Map<String, Object> nullValue = imageConfig();
        nullValue.put("titleKey", null);
        assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                afterSalesData(validate(nullValue)).getComponent().getConfig().get("titleKey"));

        // 显式空串/空白 -> 存储 ""（区别于缺字段）
        for (String blank : List.of("", "   ", "\t\n ")) {
            Map<String, Object> config = imageConfig();
            config.put("titleKey", blank);
            Map<String, Object> normalized = afterSalesData(validate(config)).getComponent().getConfig();
            assertEquals("", normalized.get("titleKey"), "空白 titleKey 应归一为空串: [" + blank + "]");
        }

        // 合法值（含首尾空白）通过并归一为白名单 key
        for (String valid : List.of("service_after_sales_title", "  service_after_sales_title  ")) {
            Map<String, Object> config = imageConfig();
            config.put("titleKey", valid);
            assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                    afterSalesData(validate(config)).getComponent().getConfig().get("titleKey"));
        }

        // 非法非空字符串 -> 105024
        for (String invalid : List.of("foo", "service_energy_title", "service_after_sales_booking")) {
            Map<String, Object> config = imageConfig();
            config.put("titleKey", invalid);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(config),
                    "非法 titleKey 应拒绝: " + invalid);
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("titleKey"),
                    "错误信息应指出 titleKey: " + exception.getMessage());
        }

        // 非字符串类型（数字/布尔/对象/数组）-> 105024
        for (Object invalid : new Object[]{1, 0, true, false, Map.of("key", "service_after_sales_title"),
                List.of("service_after_sales_title")}) {
            Map<String, Object> config = imageConfig();
            config.put("titleKey", invalid);
            ServiceException exception = assertThrows(ServiceException.class, () -> validate(config),
                    "非法 titleKey 类型应拒绝: " + invalid);
            assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
            assertTrue(exception.getMessage().contains("titleKey"),
                    "错误信息应指出 titleKey: " + exception.getMessage());
        }
    }

    @Test
    @DisplayName("组件层 sortNo：必填、非负、页内唯一；不放入 config")
    void 组件层排序() {
        Map<String, Object> config = imageConfig();
        ServicePageSaveCmd.Component missingSort = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_AFTER_SALES").config(config).build();
        ServiceException missing = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), missingSort), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, missing.getErrorCode());
        assertTrue(missing.getMessage().contains("sortNo"));

        ServicePageSaveCmd.Component negative = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_AFTER_SALES").sortNo(-1).config(config).build();
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridComponent(), negative), OPERATOR, NOW));

        ServicePageSaveCmd.Component duplicate = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_AFTER_SALES").sortNo(10).config(config).build();
        ServiceException duplicateError = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), duplicate), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, duplicateError.getErrorCode());
        assertTrue(duplicateError.getMessage().contains("sortNo"));
    }

    @Test
    @DisplayName("四个跳转位缺省/null/type=NONE 归一 NONE；按类型仅保留必要字段")
    void 四目标缺省归一() {
        Map<String, Object> missing = imageConfig();
        assertAllNone(afterSalesData(validate(missing)).getComponent().getConfig());

        Map<String, Object> nulls = imageConfig();
        nulls.put("imageTarget", null);
        nulls.put("storeTarget", null);
        nulls.put("bookingTarget", null);
        nulls.put("moreTarget", null);
        assertAllNone(afterSalesData(validate(nulls)).getComponent().getConfig());

        Map<String, Object> explicit = imageConfig();
        explicit.put("imageTarget", Map.of("type", "NONE"));
        explicit.put("storeTarget", Map.of("type", "NONE"));
        explicit.put("bookingTarget", Map.of("type", "NONE"));
        explicit.put("moreTarget", Map.of("type", "NONE"));
        Map<String, Object> explicitNormalized = afterSalesData(validate(explicit)).getComponent().getConfig();
        assertAllNone(explicitNormalized);
        for (String field : ServiceAfterSalesRules.TARGET_FIELDS) {
            assertEquals(List.of("type"), List.copyOf(targetMap(explicitNormalized.get(field)).keySet()));
        }
    }

    @Test
    @DisplayName("四目标合法 H5/NATIVE 通过，NATIVE 白名单大小写精确匹配（含 dealershipCode）")
    void 四目标合法矩阵与大小写() {
        String h5Url = "https://h5.example/after-sales/detail?from=service";
        Map<String, Object> config = imageConfig();
        config.put("imageTarget", target("H5", h5Url));
        config.put("storeTarget", nativeTarget("service.aftersales.store",
                Map.of("dealershipCode", "D001")));
        config.put("bookingTarget", nativeTarget("service.aftersales.storeList",
                Map.of("dealershipCode", "D001", "id", "100")));
        config.put("moreTarget", Map.of("type", "NATIVE", "routeCode", "service.aftersales.booking"));
        Map<String, Object> normalized = afterSalesData(validate(config)).getComponent().getConfig();
        assertEquals(Map.of("type", "H5", "url", h5Url), normalized.get("imageTarget"));
        assertEquals(List.of("type", "url"), List.copyOf(targetMap(normalized.get("imageTarget")).keySet()));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", Map.of("dealershipCode", "D001")), normalized.get("storeTarget"));
        assertEquals(List.of("type", "routeCode", "params"),
                List.copyOf(targetMap(normalized.get("storeTarget")).keySet()));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.aftersales.storeList",
                "params", Map.of("dealershipCode", "D001", "id", "100")),
                normalized.get("bookingTarget"));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.aftersales.booking",
                "params", Map.of()), normalized.get("moreTarget"));

        // 大小写精确匹配：错误大小写 routeCode / dealershipcode 均被拒
        Map<String, Object> upperRoute = imageConfig();
        upperRoute.put("storeTarget", Map.of("type", "NATIVE", "routeCode", "SERVICE.AFTERSALES.STORE"));
        ServiceException routeError = assertThrows(ServiceException.class, () -> validate(upperRoute));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, routeError.getErrorCode());
        assertTrue(routeError.getMessage().contains("storeTarget"));

        Map<String, Object> lowerParam = imageConfig();
        lowerParam.put("storeTarget", nativeTarget("service.aftersales.store",
                Map.of("dealershipcode", "D001")));
        ServiceException paramError = assertThrows(ServiceException.class, () -> validate(lowerParam));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, paramError.getErrorCode());
        assertTrue(paramError.getMessage().contains("storeTarget"));
    }

    @Test
    @DisplayName("四目标非法结构：非对象/非法 type/多余字段/字段类型/非白名单 H5/NATIVE/敏感参数均 105024")
    void 四目标非法矩阵() {
        List<Object> commonInvalids = new ArrayList<>();
        commonInvalids.add("not-an-object");
        commonInvalids.add(List.of("NONE"));
        commonInvalids.add(1);
        commonInvalids.add(Map.of());
        commonInvalids.add(Map.of("type", "UNKNOWN"));
        commonInvalids.add(Map.of("type", ""));
        commonInvalids.add(Map.of("type", 1));
        commonInvalids.add(Map.of("type", "NONE", "url", "https://h5.example/x"));
        commonInvalids.add(Map.of("type", "NONE", "extra", "1"));
        commonInvalids.add(Map.of("type", "H5", "url", "https://h5.example/x", "extra", "1"));
        commonInvalids.add(Map.of("type", "NATIVE", "routeCode", "service.aftersales.store", "extra", "1"));
        commonInvalids.add(Map.of("type", "H5"));
        commonInvalids.add(target("H5", ""));
        commonInvalids.add(target("H5", "   "));
        commonInvalids.add(target("H5", "http://h5.example/x"));
        commonInvalids.add(target("H5", "https://evil.example/x"));
        commonInvalids.add(target("H5", "https://user:pass@h5.example/x"));
        commonInvalids.add(target("H5", "https://h5.example.evil/x"));
        commonInvalids.add(target("H5", "h5.example/x"));
        commonInvalids.add(target("H5", "https://h5.example/" + "a".repeat(1100)));
        commonInvalids.add(Map.of("type", "H5", "url", 1024));
        commonInvalids.add(Map.of("type", "NATIVE"));
        commonInvalids.add(Map.of("type", "NATIVE", "routeCode", ""));
        commonInvalids.add(Map.of("type", "NATIVE", "routeCode", "unknown.route"));
        commonInvalids.add(Map.of("type", "NATIVE", "routeCode", 123));
        commonInvalids.add(nativeTarget("service.aftersales.store", Map.of("unknown", "1")));
        commonInvalids.add(nativeTarget("service.aftersales.store", Map.of("token", "abc")));
        commonInvalids.add(nativeTarget("service.aftersales.store", Map.of("session", "abc")));
        commonInvalids.add(nativeTarget("service.aftersales.store",
                Map.of("dealershipCode", "a".repeat(257))));
        commonInvalids.add(Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", List.of("id")));
        commonInvalids.add(Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", Map.of("id", 123)));
        Map<String, Object> nullValue = new LinkedHashMap<>();
        nullValue.put("id", null);
        commonInvalids.add(Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", nullValue));

        for (String field : ServiceAfterSalesRules.TARGET_FIELDS) {
            for (Object invalid : commonInvalids) {
                Map<String, Object> config = imageConfig();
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
    @DisplayName("items 非空：保存与发布二次校验均 105024 且不静默清空；其他组件不回归")
    void 零条目拒绝保存与发布() {
        ServicePageSaveCmd.Component withItem = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_AFTER_SALES").sortNo(40).config(imageConfig())
                .items(List.of(gridItem("edit", 10))).build();
        ServiceException save = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), withItem), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, save.getErrorCode());
        assertTrue(save.getMessage().contains("items"));

        // 历史非法草稿（售后组件被塞入条目）发布二次校验 105024
        ServicePageComponent stored = ServicePageComponent.builder()
                .componentId("sc_after_sales").pageId("sp_1")
                .componentType(ServiceComponentType.SERVICE_AFTER_SALES)
                .sortNo(40).config(afterSalesData(validate(imageConfig())).getComponent().getConfig())
                .conditions(List.of()).build();
        ServicePageItem storedItem = ServicePageItem.builder().itemId("si_bad")
                .componentId("sc_after_sales").entryKey("edit").titleKey("edit").sortNo(10)
                .iconKind(ServiceIconKind.RESOURCE_KEY).iconValue("edit")
                .target(ServiceTarget.none()).conditions(List.of()).build();
        ServicePageSaveCmd corrupted = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(stored, List.of(storedItem))));
        ServiceException publishCheck = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sr_1", "SERVICE", corrupted.getTargeting(),
                        List.of(gridComponent(), corrupted.getComponents().get(0)), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, publishCheck.getErrorCode());
        assertTrue(publishCheck.getMessage().contains("items"));

        // 与既有组件同页：grid/banner 条目正常，after-sales 零条目
        ServicePageSaveCmd.Component banner = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_BANNER").sortNo(60).config(Map.of("intervalSeconds", 5))
                .items(List.of(ServicePageSaveCmd.Item.builder()
                        .entryKey("edit").titleKey("edit").sortNo(10)
                        .imageUrl("https://assets.example/b.png")
                        .target(ServiceTarget.none()).build())).build();
        ServicePageSaveCmd.Component afterSales = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_AFTER_SALES").sortNo(40).config(imageConfig()).build();
        ServicePageValidator.ValidatedContent mixed = validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridComponent(), afterSales, banner), OPERATOR, NOW);
        assertEquals(3, mixed.components().size());
        assertEquals(1, mixed.components().get(0).getItems().size());
        assertTrue(mixed.components().get(1).getItems().isEmpty());
        assertEquals(1, mixed.components().get(2).getItems().size());
    }

    @Test
    @DisplayName("保存与发布二次校验幂等：配置/哈希一致；旧配置缺目标补齐；非法持久化配置 105024")
    void 发布二次校验与旧配置容错() {
        Map<String, Object> config = imageConfig();
        config.put("radiusMeters", 8000);
        config.put("imageTarget", target("H5", "https://h5.example/after-sales/image"));
        config.put("storeTarget", nativeTarget("service.aftersales.store",
                Map.of("dealershipCode", "D001")));
        ServicePageValidator.ValidatedContent saved = validate(config);
        ServiceComponentData savedData = afterSalesData(saved);
        Map<String, Object> savedConfig = savedData.getComponent().getConfig();
        String savedComponentHash = savedData.getComponent().getContentHash();

        ServicePageSaveCmd publishCmd = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(savedData.getComponent(), List.of())));
        ServicePageValidator.ValidatedContent published = validator.validateAndBuild("sr_1", "SERVICE",
                publishCmd.getTargeting(),
                List.of(gridComponent(), publishCmd.getComponents().get(0)), OPERATOR, NOW);
        ServiceComponentData republished = afterSalesData(published);
        assertEquals(savedConfig, republished.getComponent().getConfig());
        assertEquals(savedComponentHash, republished.getComponent().getContentHash());

        // 旧持久化配置缺失可视/半径/四目标：发布二次校验容错补齐缺省
        Map<String, Object> legacyConfig = new LinkedHashMap<>();
        legacyConfig.put("imageUrl", IMAGE_URL);
        ServicePageComponent legacy = savedData.getComponent().toBuilder().config(legacyConfig).build();
        ServicePageSaveCmd legacyCmd = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(legacy, List.of())));
        Map<String, Object> legacyPublished = afterSalesData(validator.validateAndBuild("sr_2", "SERVICE",
                legacyCmd.getTargeting(),
                List.of(gridComponent(), legacyCmd.getComponents().get(0)), OPERATOR, NOW))
                .getComponent().getConfig();
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, legacyPublished.get("titleKey"));
        assertEquals(5000, legacyPublished.get("radiusMeters"));
        assertEquals(true, legacyPublished.get("visible"));
        assertAllNone(legacyPublished);

        // 历史非法持久化配置（未知字段 / 非法目标 / 非法 imageUrl）：发布二次校验 105024
        Map<String, Object> unknownStored = new LinkedHashMap<>(savedConfig);
        unknownStored.put("sortNo", 40);
        ServicePageComponent corruptUnknown = savedData.getComponent().toBuilder()
                .config(unknownStored).build();
        ServicePageSaveCmd corruptUnknownCmd = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(corruptUnknown, List.of())));
        ServiceException unknownError = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sr_3", "SERVICE", corruptUnknownCmd.getTargeting(),
                        List.of(gridComponent(), corruptUnknownCmd.getComponents().get(0)), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, unknownError.getErrorCode());

        Map<String, Object> badTarget = new LinkedHashMap<>(savedConfig);
        badTarget.put("bookingTarget", target("H5", "https://evil.example/x"));
        ServicePageComponent corruptTarget = savedData.getComponent().toBuilder()
                .config(badTarget).build();
        ServicePageSaveCmd corruptTargetCmd = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(corruptTarget, List.of())));
        ServiceException targetError = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sr_4", "SERVICE", corruptTargetCmd.getTargeting(),
                        List.of(gridComponent(), corruptTargetCmd.getComponents().get(0)), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, targetError.getErrorCode());
        assertTrue(targetError.getMessage().contains("bookingTarget"));

        Map<String, Object> badImage = new LinkedHashMap<>(savedConfig);
        badImage.put("imageUrl", "http://assets.example/a.png");
        ServicePageComponent corruptImage = savedData.getComponent().toBuilder()
                .config(badImage).build();
        ServicePageSaveCmd corruptImageCmd = validator.toSaveCmd(
                ServicePage.builder().pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                List.of(new ServiceComponentData(corruptImage, List.of())));
        ServiceException imageError = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sr_5", "SERVICE", corruptImageCmd.getTargeting(),
                        List.of(gridComponent(), corruptImageCmd.getComponents().get(0)), OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, imageError.getErrorCode());
    }

    @Test
    @DisplayName("内容哈希：imageUrl/visible/radiusMeters/四目标任一变化均改变组件哈希与页面哈希")
    void 内容哈希覆盖全部受控字段() {
        Map<String, Object> base = imageConfig();
        base.put("imageTarget", target("H5", "https://h5.example/after-sales/image"));
        base.put("storeTarget", nativeTarget("service.aftersales.store",
                Map.of("dealershipCode", "D001")));
        base.put("bookingTarget", Map.of("type", "NONE"));
        base.put("moreTarget", target("H5", "https://h5.example/after-sales/more"));
        Hashes baseHashes = hashes(base);
        assertEquals(64, baseHashes.componentHash.length());
        assertEquals(64, baseHashes.pageHash.length());

        // 缺失目标与显式 NONE 归一后同哈希
        Map<String, Object> normalizedBase = imageConfig();
        normalizedBase.put("imageTarget", target("H5", "https://h5.example/after-sales/image"));
        normalizedBase.put("storeTarget", nativeTarget("service.aftersales.store",
                Map.of("dealershipCode", "D001")));
        normalizedBase.put("bookingTarget", Map.of("type", "NONE"));
        normalizedBase.put("moreTarget", target("H5", "https://h5.example/after-sales/more"));
        assertEquals(baseHashes.componentHash, hashes(normalizedBase).componentHash);

        Map<String, Object> imageChanged = new LinkedHashMap<>(base);
        imageChanged.put("imageUrl", "https://assets.example/after-sales-v2.png");
        assertHashChanged(baseHashes, hashes(imageChanged), "imageUrl");

        Map<String, Object> visibleChanged = new LinkedHashMap<>(base);
        visibleChanged.put("visible", false);
        assertHashChanged(baseHashes, hashes(visibleChanged), "visible");

        Map<String, Object> radiusChanged = new LinkedHashMap<>(base);
        radiusChanged.put("radiusMeters", 8000);
        assertHashChanged(baseHashes, hashes(radiusChanged), "radiusMeters");

        Map<String, Object> imageTargetChanged = new LinkedHashMap<>(base);
        imageTargetChanged.put("imageTarget", target("H5", "https://h5.example/after-sales/image-v2"));
        assertHashChanged(baseHashes, hashes(imageTargetChanged), "imageTarget");

        Map<String, Object> storeTargetChanged = new LinkedHashMap<>(base);
        storeTargetChanged.put("storeTarget", nativeTarget("service.aftersales.store",
                Map.of("dealershipCode", "D002")));
        assertHashChanged(baseHashes, hashes(storeTargetChanged), "storeTarget");

        Map<String, Object> bookingTargetChanged = new LinkedHashMap<>(base);
        bookingTargetChanged.put("bookingTarget", nativeTarget("service.aftersales.booking",
                Map.of("dealershipCode", "D001")));
        assertHashChanged(baseHashes, hashes(bookingTargetChanged), "bookingTarget");

        Map<String, Object> moreTargetChanged = new LinkedHashMap<>(base);
        moreTargetChanged.put("moreTarget", target("H5", "https://h5.example/after-sales/more-v2"));
        assertHashChanged(baseHashes, hashes(moreTargetChanged), "moreTarget");

        // titleKey：缺省归一默认值与显式默认同哈希；显式空串与默认值可区分并改变哈希
        Map<String, Object> explicitDefault = new LinkedHashMap<>(base);
        explicitDefault.put("titleKey", ServiceAfterSalesRules.TITLE_KEY);
        assertEquals(baseHashes.componentHash, hashes(explicitDefault).componentHash);
        assertEquals(baseHashes.pageHash, hashes(explicitDefault).pageHash);

        Map<String, Object> emptyTitle = new LinkedHashMap<>(base);
        emptyTitle.put("titleKey", "");
        Hashes emptyHashes = hashes(emptyTitle);
        assertHashChanged(baseHashes, emptyHashes, "titleKey(默认→空串)");

        Map<String, Object> blankTitle = new LinkedHashMap<>(base);
        blankTitle.put("titleKey", "   ");
        assertEquals(emptyHashes.componentHash, hashes(blankTitle).componentHash);

        // 非法 titleKey 不因哈希路径被静默接受
        Map<String, Object> illegalTitle = new LinkedHashMap<>(base);
        illegalTitle.put("titleKey", "foo");
        ServiceException exception = assertThrows(ServiceException.class, () -> hashes(illegalTitle));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
    }

    private void assertHashChanged(Hashes base, Hashes changed, String field) {
        assertFalse(base.componentHash.equals(changed.componentHash),
                field + " 变化应改变 componentHash");
        assertFalse(base.pageHash.equals(changed.pageHash),
                field + " 变化应改变 pageHash");
    }

    private Hashes hashes(Map<String, Object> config) {
        ServicePageValidator.ValidatedContent content = validate(config);
        ServiceComponentData data = afterSalesData(content);
        return new Hashes(data.getComponent().getContentHash(), content.contentHash());
    }

    private static final class Hashes {
        private final String componentHash;
        private final String pageHash;

        private Hashes(String componentHash, String pageHash) {
            this.componentHash = componentHash;
            this.pageHash = pageHash;
        }
    }

    private void assertAllNone(Map<String, Object> config) {
        assertEquals(Map.of("type", "NONE"), config.get("imageTarget"));
        assertEquals(Map.of("type", "NONE"), config.get("storeTarget"));
        assertEquals(Map.of("type", "NONE"), config.get("bookingTarget"));
        assertEquals(Map.of("type", "NONE"), config.get("moreTarget"));
    }

    private Map<String, Object> imageConfig() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("imageUrl", IMAGE_URL);
        return config;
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
                List.of(gridComponent(), afterSalesComponent(40, config)), OPERATOR, NOW);
    }

    private ServiceComponentData afterSalesData(ServicePageValidator.ValidatedContent content) {
        return content.components().stream()
                .filter(c -> c.getComponent().getComponentType() == ServiceComponentType.SERVICE_AFTER_SALES)
                .findFirst().orElseThrow();
    }

    private ServicePageSaveCmd.Component afterSalesComponent(int sortNo, Map<String, Object> config) {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_AFTER_SALES").sortNo(sortNo).config(config).build();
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
