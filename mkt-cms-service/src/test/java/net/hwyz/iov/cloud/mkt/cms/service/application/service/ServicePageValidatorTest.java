package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceConditionValidator;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceContentHash;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 服务页配置矩阵、白名单、条件表达式与强兜底校验单元测试（AT-051 / AT-052 / AT-055）。
 *
 * @author hwyz_leo
 */
@DisplayName("服务页配置校验矩阵与白名单")
class ServicePageValidatorTest {

    private static final String OPERATOR = "tester";
    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final String DEFAULT_SEED_PAGE_HASH =
            "1e29566229cad4998182f2168ccee25d81ee1265568e1bab37ffa2b623263b4d";

    private ServiceProperties properties;
    private ServicePageValidator validator;

    @BeforeEach
    void setUp() {
        properties = new ServiceProperties();
        properties.setAllowedAssetHosts(List.of("assets.example"));
        properties.setAllowedH5Origins(List.of("https://h5.example"));
        NativeRouteProperties nativeProperties = new NativeRouteProperties();
        nativeProperties.setRouteCodes(List.of("service.route"));
        nativeProperties.setParamKeys(List.of("id"));
        properties.setRegionCodes(List.of("440000"));
        properties.setGridPropKeys(List.of("gap"));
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
    @DisplayName("默认三区块编排通过校验且 contentHash 与 V1.1.11 seed 规则一致")
    void 默认编排与内容哈希() {
        ServicePageValidator.ValidatedContent content = validator.validateAndBuild(
                "sp_1", "SERVICE", null, defaultComponents(), OPERATOR, NOW);
        assertNotNull(content.contentHash());
        assertEquals(DEFAULT_SEED_PAGE_HASH, content.contentHash());
        assertEquals(3, content.components().size());
        assertEquals(13, content.components().stream()
                .mapToInt(data -> data.getItems().size()).sum());
        long uniqueEntries = content.components().stream()
                .flatMap(data -> data.getItems().stream())
                .map(item -> item.getEntryKey()).distinct().count();
        assertEquals(12, uniqueEntries);
        assertEquals("SERVICE_GRID", content.components().get(0).getComponent().getComponentType().name());
        assertEquals(4, content.components().get(0).getComponent().getConfig().get("columns"));
        // 规范化哈希：列数变化必须改变摘要
        List<ServicePageSaveCmd.Component> changed = new ArrayList<>(defaultComponents());
        changed.set(0, ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 3))
                .items(defaultComponents().get(0).getItems()).build());
        String changedHash = validator.validateAndBuild(
                "sp_2", "SERVICE", null, changed, OPERATOR, NOW).contentHash();
        assertTrue(!DEFAULT_SEED_PAGE_HASH.equals(changedHash));
        // 条目哈希覆盖物化快照、target 与条件
        ServiceComponentData first = content.components().get(0);
        String itemHash = ServiceContentHash.itemHash(first.getItems().get(0));
        assertEquals(first.getItems().get(0).getContentHash(), itemHash);
        assertEquals(first.getComponent().getContentHash(),
                ServiceContentHash.componentHash(first.getComponent(), first.getItems()));
    }

    @Test
    @DisplayName("强兜底 roadside_assistance 缺失返回 105024 并指出条目/入口")
    void 强兜底必填() {
        List<ServicePageSaveCmd.Component> components = new ArrayList<>();
        components.add(ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 4))
                .items(List.of(gridItem("pickup_delivery", 10))).build());
        ServiceException exception = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null, components, OPERATOR, NOW));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
        assertTrue(exception.getMessage().contains("roadside_assistance"));
    }

    @Test
    @DisplayName("SERVICE_GRID 列数仅 2/3/4，非法不静默纠正；组件/条目上限与排序唯一")
    void 宫格配置与上限() {
        ServicePageSaveCmd.Component badColumns = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 5))
                .items(List.of(gridItem("roadside_assistance", 10))).build();
        ServiceException columns = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null, List.of(badColumns), OPERATOR, NOW));
        assertEquals("105024", columns.getErrorCode().getCode());
        assertTrue(columns.getMessage().contains("columns"));

        ServicePageSaveCmd.Component nonInt = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", "四"))
                .items(List.of(gridItem("roadside_assistance", 10))).build();
        assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null, List.of(nonInt), OPERATOR, NOW));

        ServicePageSaveCmd.Component badStyle = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "style", "UNKNOWN"))
                .items(List.of(gridItem("roadside_assistance", 10))).build();
        assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null, List.of(badStyle), OPERATOR, NOW));

        ServicePageSaveCmd.Component badProps = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "props", Map.of("unknown", "x")))
                .items(List.of(gridItem("roadside_assistance", 10))).build();
        assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null, List.of(badProps), OPERATOR, NOW));

        List<ServicePageSaveCmd.Component> tooMany = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            tooMany.add(ServicePageSaveCmd.Component.builder()
                    .type("SERVICE_GRID").sortNo(i * 10)
                    .config(Map.of("titleKey", "convenient_service", "columns", 4))
                    .items(List.of(gridItem("roadside_assistance", 10))).build());
        }
        ServiceException components = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null, tooMany, OPERATOR, NOW));
        assertTrue(components.getMessage().contains("20"));

        properties.setMaxItemsPerComponent(2);
        ServicePageSaveCmd.Component tooManyItems = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 4))
                .items(List.of(gridItem("roadside_assistance", 10), gridItem("edit", 20),
                        gridItem("pickup_delivery", 30))).build();
        assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null, List.of(tooManyItems), OPERATOR, NOW));
        properties.setMaxItemsPerComponent(200);

        ServicePageSaveCmd.Component duplicateSort = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 4))
                .items(List.of(gridItem("roadside_assistance", 10), gridItem("edit", 10))).build();
        assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null, List.of(duplicateSort), OPERATOR, NOW));
    }

    @Test
    @DisplayName("SERVICE_BANNER 间隔 3~10 默认 5、imageUrl 白名单；SERVICE_NOTICE 无 items")
    void 轮播与公告配置() {
        ServicePageSaveCmd.Component bannerOk = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_BANNER").sortNo(20)
                .config(Map.of("titleKey", "convenient_service", "intervalSeconds", 7))
                .items(List.of(bannerItem("edit", 10, "https://assets.example/banner.png",
                        ServiceTarget.none()))).build();
        ServicePageValidator.ValidatedContent content = validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridComponent(), bannerOk), OPERATOR, NOW);
        assertEquals(2, content.components().size());
        assertEquals(7, content.components().get(1).getComponent().getConfig().get("intervalSeconds"));
        assertEquals("https://assets.example/banner.png",
                content.components().get(1).getItems().get(0).snapshotView().get("imageUrl"));

        ServicePageSaveCmd.Component bannerBadInterval = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_BANNER").sortNo(20)
                .config(Map.of("intervalSeconds", 11))
                .items(List.of(bannerItem("edit", 10, "https://assets.example/banner.png",
                        ServiceTarget.none()))).build();
        ServiceException interval = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), bannerBadInterval), OPERATOR, NOW));
        assertEquals("105024", interval.getErrorCode().getCode());
        assertTrue(interval.getMessage().contains("intervalSeconds"));

        ServicePageSaveCmd.Component bannerBadImage = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_BANNER").sortNo(20)
                .items(List.of(bannerItem("edit", 10, "http://evil.example/banner.png",
                        ServiceTarget.none()))).build();
        assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), bannerBadImage), OPERATOR, NOW));

        ServicePageSaveCmd.Component noticeOk = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_NOTICE").sortNo(30)
                .config(Map.of("titleKey", "service_notice_title", "bodyKey", "service_notice_body"))
                .items(List.of()).build();
        ServicePageValidator.ValidatedContent noticeContent = validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridComponent(), noticeOk), OPERATOR, NOW);
        assertEquals("service_notice_body",
                noticeContent.components().get(1).getComponent().getConfig().get("bodyKey"));
        assertTrue(noticeContent.components().get(1).getItems().isEmpty());

        ServicePageSaveCmd.Component noticeWithItems = ServicePageSaveCmd.Component.builder()
                .type("SERVICE_NOTICE").sortNo(30)
                .config(Map.of("titleKey", "service_notice_title", "bodyKey", "service_notice_body"))
                .items(List.of(gridItem("edit", 10))).build();
        ServiceException notice = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridComponent(), noticeWithItems), OPERATOR, NOW));
        assertTrue(notice.getMessage().contains("items"));
    }

    @Test
    @DisplayName("target NATIVE/H5/NONE 白名单与敏感参数拒绝")
    void 目标白名单() {
        ServicePageSaveCmd.Component h5 = gridWithTarget(ServiceTarget.builder()
                .type(ServiceTargetType.H5).url("https://h5.example/path?a=1").build());
        validator.validateAndBuild("sp_1", "SERVICE", null, List.of(h5), OPERATOR, NOW);

        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridWithTarget(ServiceTarget.builder()
                        .type(ServiceTargetType.H5).url("https://evil.example/path").build())),
                OPERATOR, NOW));
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridWithTarget(ServiceTarget.builder()
                        .type(ServiceTargetType.H5).url("http://h5.example/path").build())),
                OPERATOR, NOW));

        ServicePageSaveCmd.Component nativeOk = gridWithTarget(ServiceTarget.builder()
                .type(ServiceTargetType.NATIVE).routeCode("service.route")
                .params(Map.of("id", "123")).build());
        validator.validateAndBuild("sp_1", "SERVICE", null, List.of(nativeOk), OPERATOR, NOW);
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridWithTarget(ServiceTarget.builder()
                        .type(ServiceTargetType.NATIVE).routeCode("unknown.route").build())),
                OPERATOR, NOW));
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridWithTarget(ServiceTarget.builder()
                        .type(ServiceTargetType.NATIVE).routeCode("service.route")
                        .params(Map.of("unknown", "1")).build())), OPERATOR, NOW));
    }

    @Test
    @DisplayName("图标、文案 key、entryKey 白名单校验")
    void 图标与文案白名单() {
        ServicePageSaveCmd.Item badIcon = ServicePageSaveCmd.Item.builder()
                .entryKey("edit").titleKey("edit").sortNo(20)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY).value("sf_symbol_name").build())
                .target(ServiceTarget.none()).build();
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridWithItems(List.of(gridItem("roadside_assistance", 10), badIcon))), OPERATOR, NOW));

        ServicePageSaveCmd.Item imageIcon = ServicePageSaveCmd.Item.builder()
                .entryKey("edit").titleKey("edit").sortNo(20)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.IMAGE_URL)
                        .value("https://assets.example/icon.png").build())
                .target(ServiceTarget.none()).build();
        validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridWithItems(List.of(gridItem("roadside_assistance", 10), imageIcon))), OPERATOR, NOW);

        ServicePageSaveCmd.Item badTitle = ServicePageSaveCmd.Item.builder()
                .entryKey("edit").titleKey("unknown_title").sortNo(10)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY).value("edit").build())
                .target(ServiceTarget.none()).build();
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridWithItems(List.of(gridItem("roadside_assistance", 10), badTitle))), OPERATOR, NOW));

        ServicePageSaveCmd.Item badEntry = ServicePageSaveCmd.Item.builder()
                .entryKey("unknown_entry").titleKey("edit").sortNo(20)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY).value("edit").build())
                .target(ServiceTarget.none()).build();
        ServiceException entry = assertThrows(ServiceException.class,
                () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                        List.of(gridWithItems(List.of(gridItem("roadside_assistance", 10), badEntry))),
                        OPERATOR, NOW));
        assertTrue(entry.getMessage().contains("unknown_entry"));

        ServicePageSaveCmd.Item oldPickupTitle = ServicePageSaveCmd.Item.builder()
                .entryKey("pickup_delivery").titleKey("pickup_delivery").sortNo(20)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY).value("pickup_delivery").build())
                .target(ServiceTarget.none()).build();
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridWithItems(List.of(gridItem("roadside_assistance", 10), oldPickupTitle))),
                OPERATOR, NOW));

        ServicePageSaveCmd.Item badSubtitle = ServicePageSaveCmd.Item.builder()
                .entryKey("edit").titleKey("edit").subtitleKey("unknown_subtitle").sortNo(20)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY).value("edit").build())
                .target(ServiceTarget.none()).build();
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE", null,
                List.of(gridWithItems(List.of(gridItem("roadside_assistance", 10), badSubtitle))), OPERATOR, NOW));
    }

    @Test
    @DisplayName("条件表达式白名单：维度/运算符/地域码/AB 桶")
    void 条件表达式白名单() {
        List<Map<String, Object>> valid = List.of(Map.of(
                "dimension", "APP_VERSION", "operator", "EQ", "values", List.of("8.0.0")),
                Map.of("dimension", "AB_BUCKET", "operator", "IN", "values", List.of("1", "2")),
                Map.of("dimension", "REGION_CODE", "operator", "EQ", "values", List.of("440000")));
        ServicePageValidator.ValidatedContent content = validator.validateAndBuild("sp_1", "SERVICE", valid,
                List.of(gridComponent()), OPERATOR, NOW);
        assertEquals(3, content.targeting().size());

        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE",
                List.of(Map.of("dimension", "USER_PROFILE", "operator", "EQ", "values", List.of("vip"))),
                List.of(gridComponent()), OPERATOR, NOW));
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE",
                List.of(Map.of("dimension", "APP_VERSION", "operator", "REGEX", "values", List.of(".*"))),
                List.of(gridComponent()), OPERATOR, NOW));
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE",
                List.of(Map.of("dimension", "REGION_CODE", "operator", "EQ", "values", List.of("999999"))),
                List.of(gridComponent()), OPERATOR, NOW));
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE",
                List.of(Map.of("dimension", "AB_BUCKET", "operator", "EQ", "values", List.of("100"))),
                List.of(gridComponent()), OPERATOR, NOW));
        assertThrows(ServiceException.class, () -> validator.validateAndBuild("sp_1", "SERVICE",
                List.of(Map.of("dimension", "APP_VERSION", "operator", "EQ", "values", List.of())),
                List.of(gridComponent()), OPERATOR, NOW));
    }

    @Test
    @DisplayName("合法草稿转发布命令可二次校验（阻止历史非法草稿绕过）")
    void 历史草稿二次校验() {
        ServicePageValidator.ValidatedContent content = validator.validateAndBuild(
                "sp_1", "SERVICE", null, defaultComponents(), OPERATOR, NOW);
        ServicePageSaveCmd saveCmd = validator.toSaveCmd(
                net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage.builder()
                        .pageCode("SERVICE").targeting(List.of()).lockVersion(1).build(),
                content.components());
        ServicePageValidator.ValidatedContent rebuilt = validator.validateAndBuild(
                "sr_1", "SERVICE", saveCmd.getTargeting(), saveCmd.getComponents(), OPERATOR, NOW);
        assertEquals(content.contentHash(), rebuilt.contentHash());
    }

    private static List<ServicePageSaveCmd.Component> defaultComponents() {
        return List.of(
                ServicePageSaveCmd.Component.builder()
                        .type("SERVICE_GRID").sortNo(10)
                        .config(Map.of("titleKey", "convenient_service", "columns", 4))
                        .items(List.of(gridItem("pickup_delivery", 10), gridItem("data_service", 20),
                                gridItem("roadside_assistance", 30), gridItem("edit", 40))).build(),
                ServicePageSaveCmd.Component.builder()
                        .type("SERVICE_GRID").sortNo(20)
                        .config(Map.of("titleKey", "vehicle_service", "columns", 4))
                        .items(List.of(gridItem("service_booking", 10), gridItem("roadside_assistance", 20),
                                gridItem("pickup_service", 30), gridItem("vehicle_damage_report", 40),
                                gridItem("maintenance_report", 50))).build(),
                ServicePageSaveCmd.Component.builder()
                        .type("SERVICE_GRID").sortNo(30)
                        .config(Map.of("titleKey", "vehicle_tools", "columns", 4))
                        .items(List.of(gridItem("user_manual", 10), gridItem("warranty_policy", 20),
                                gridItem("indicator_lights_explanation", 30),
                                gridItem("about_vehicle", 40))).build());
    }

    private static ServicePageSaveCmd.Component gridComponent() {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 4))
                .items(List.of(gridItem("roadside_assistance", 10))).build();
    }

    private static ServicePageSaveCmd.Component gridWithTarget(ServiceTarget target) {
        ServicePageSaveCmd.Item item = ServicePageSaveCmd.Item.builder()
                .entryKey("roadside_assistance").titleKey("roadside_assistance").sortNo(10)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY)
                        .value("roadside_assistance").build())
                .target(target).build();
        return gridWithItems(List.of(item));
    }

    private static ServicePageSaveCmd.Component gridWithItems(List<ServicePageSaveCmd.Item> items) {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 4))
                .items(items).build();
    }

    private static ServicePageSaveCmd.Item gridItem(String entryKey, int sortNo) {
        return ServicePageSaveCmd.Item.builder()
                .entryKey(entryKey).titleKey(titleKeyFor(entryKey)).sortNo(sortNo)
                .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY).value(entryKey).build())
                .target(ServiceTarget.none()).build();
    }

    private static String titleKeyFor(String entryKey) {
        if ("pickup_delivery".equals(entryKey)) {
            return "pick_up_and_drop_off";
        }
        if ("pickup_service".equals(entryKey)) {
            return "pick_up_service";
        }
        return entryKey;
    }

    private static ServicePageSaveCmd.Item bannerItem(String entryKey, int sortNo, String imageUrl,
                                                      ServiceTarget target) {
        return ServicePageSaveCmd.Item.builder()
                .entryKey(entryKey).titleKey(entryKey).sortNo(sortNo)
                .imageUrl(imageUrl).target(target).build();
    }
}
