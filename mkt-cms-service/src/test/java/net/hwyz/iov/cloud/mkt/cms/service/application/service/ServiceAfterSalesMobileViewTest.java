package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceJson;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceAfterSalesRules;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 售后服务组件手机只读契约、条件求值、预览复用与双向兼容夹具测试
 * （MKT-CMS-DSN-CR-016 §6 / §9 / AT-057）。
 *
 * @author hwyz_leo
 */
@DisplayName("SERVICE_AFTER_SALES 手机只读契约与双向兼容")
class ServiceAfterSalesMobileViewTest {

    private static final String IMAGE_URL = "https://assets.example/after-sales.png";

    @Test
    @DisplayName("平铺字段完整有序、含 titleKey 且无 items/conditions/targeting；visible=条件求值 && 配置开关")
    void 平铺字段与条件求值() {
        ServicePageRepository repository = mock(ServicePageRepository.class);
        ServicePageContentService contentService = new ServicePageContentService(repository);
        ServicePageComponent afterSales = ServicePageComponent.builder()
                .componentId("sc_after_sales").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_AFTER_SALES).sortNo(40)
                .config(afterSalesConfig(true, 5000,
                        Map.of("type", "H5", "url", "https://h5.example/after-sales/image"),
                        Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                                "params", Map.of("dealershipCode", "D001")),
                        Map.of("type", "NONE"),
                        Map.of("type", "NONE")))
                .conditions(List.of(Map.of("dimension", "LOGIN", "operator", "EQ",
                        "values", List.of("true"))))
                .build();
        ServicePage page = release("sr_1");

        ServicePageView missView = contentService.toPageView(page,
                List.of(new ServiceComponentData(afterSales, List.of())),
                ServiceTargetingContext.builder().login(false).build(), false);
        Map<String, Object> miss = components(missView.toView()).get(0);
        assertEquals("SERVICE_AFTER_SALES", miss.get("type"));
        assertEquals("sc_after_sales", miss.get("componentId"));
        assertEquals(40, miss.get("sortNo"));
        assertEquals(IMAGE_URL, miss.get("imageUrl"));
        assertEquals(false, miss.get("visible"), "未命中服务端定向条件时 visible=false");
        assertEquals(5000, miss.get("radiusMeters"));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, miss.get("titleKey"));
        assertEquals(List.of("componentId", "type", "sortNo", "titleKey", "imageUrl", "visible",
                "radiusMeters", "imageTarget", "storeTarget", "bookingTarget", "moreTarget"),
                List.copyOf(miss.keySet()));
        assertEquals(Map.of("type", "H5", "url", "https://h5.example/after-sales/image"),
                miss.get("imageTarget"));
        assertEquals(List.of("type", "url"),
                List.copyOf(targetMap(miss.get("imageTarget")).keySet()));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", Map.of("dealershipCode", "D001")), miss.get("storeTarget"));
        assertEquals(List.of("type", "routeCode", "params"),
                List.copyOf(targetMap(miss.get("storeTarget")).keySet()));
        assertEquals(Map.of("type", "NONE"), miss.get("bookingTarget"));
        assertEquals(List.of("type"),
                List.copyOf(targetMap(miss.get("bookingTarget")).keySet()));
        assertEquals(Map.of("type", "NONE"), miss.get("moreTarget"));
        assertFalse(miss.containsKey("items"));
        assertFalse(miss.containsKey("conditions"));
        assertFalse(miss.containsKey("targeting"));
        assertFalse(miss.containsKey("columns"));
        assertFalse(miss.containsKey("intervalSeconds"));
        assertFalse(miss.containsKey("bodyKey"));
        assertFalse(miss.containsKey("onlyAvailable"));
        assertFalse(miss.containsKey("sourceScope"));
        String json = ServiceJson.write(miss);
        assertTrue(json.contains("\"titleKey\":\"service_after_sales_title\""));
        assertFalse(json.contains("conditions"));
        assertFalse(json.contains("targeting"));
        assertFalse(json.contains("items"));

        // 条件命中且配置 visible=true -> visible=true
        Map<String, Object> hit = components(contentService.toPageView(page,
                List.of(new ServiceComponentData(afterSales, List.of())),
                ServiceTargetingContext.builder().login(true).build(), false).toView()).get(0);
        assertEquals(true, hit.get("visible"));

        // 配置 visible=false 时即使条件命中也不可见
        ServicePageComponent hidden = afterSales.toBuilder()
                .config(afterSalesConfig(false, 5000,
                        Map.of("type", "NONE"), Map.of("type", "NONE"),
                        Map.of("type", "NONE"), Map.of("type", "NONE"))).build();
        Map<String, Object> hiddenView = components(contentService.toPageView(page,
                List.of(new ServiceComponentData(hidden, List.of())),
                ServiceTargetingContext.builder().login(true).build(), false).toView()).get(0);
        assertEquals(false, hiddenView.get("visible"));
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("预览复用同一视图：preview=true、与手机同构、不触发仓库/门店/定位请求")
    void 预览复用同一视图() {
        ServicePageRepository repository = mock(ServicePageRepository.class);
        ServicePageContentService contentService = new ServicePageContentService(repository);
        ServicePageComponent afterSales = ServicePageComponent.builder()
                .componentId("sc_after_sales").pageId("sp_1")
                .componentType(ServiceComponentType.SERVICE_AFTER_SALES).sortNo(40)
                .config(afterSalesConfig(true, 8000,
                        Map.of("type", "NONE"), Map.of("type", "NONE"),
                        Map.of("type", "NONE"), Map.of("type", "NONE")))
                .conditions(List.of()).build();
        ServicePageView preview = contentService.toPageView(release("sp_1"),
                List.of(new ServiceComponentData(afterSales, List.of())),
                ServiceTargetingContext.empty(), true);
        Map<String, Object> view = preview.toView();
        assertEquals(true, view.get("preview"));
        Map<String, Object> component = components(view).get(0);
        assertEquals("SERVICE_AFTER_SALES", component.get("type"));
        assertEquals(IMAGE_URL, component.get("imageUrl"));
        assertEquals(8000, component.get("radiusMeters"));
        assertEquals(true, component.get("visible"));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, component.get("titleKey"));
        assertFalse(component.containsKey("items"));
        String json = ServiceJson.write(view);
        assertFalse(json.contains("conditions"));
        assertFalse(json.contains("targeting"));
        assertFalse(json.contains("items"));
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("缺失配置兜底：radiusMeters=5000、visible=true、四目标 NONE、imageUrl 原样空，不污染其他字段")
    void 缺失配置兜底() {
        ServicePageContentService contentService = new ServicePageContentService(mock(ServicePageRepository.class));
        ServicePageComponent afterSales = ServicePageComponent.builder()
                .componentId("sc_after_sales").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_AFTER_SALES).sortNo(40)
                .config(new LinkedHashMap<>()).conditions(List.of()).build();
        Map<String, Object> component = components(contentService.toPageView(release("sr_1"),
                List.of(new ServiceComponentData(afterSales, List.of())),
                ServiceTargetingContext.empty(), false).toView()).get(0);
        assertNull(component.get("imageUrl"));
        assertEquals(5000, component.get("radiusMeters"));
        assertEquals(true, component.get("visible"));
        assertEquals(Map.of("type", "NONE"), component.get("imageTarget"));
        assertEquals(Map.of("type", "NONE"), component.get("storeTarget"));
        assertEquals(Map.of("type", "NONE"), component.get("bookingTarget"));
        assertEquals(Map.of("type", "NONE"), component.get("moreTarget"));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, component.get("titleKey"));
        assertFalse(component.containsKey("items"));
        assertFalse(component.containsKey("conditions"));
        assertFalse(component.containsKey("targeting"));
    }

    @Test
    @DisplayName("targetView 仅输出必要字段：NONE/H5/NATIVE；缺失/非法/旧数据容错 NONE")
    void targetView仅必要字段() {
        assertEquals(Map.of("type", "NONE"), ServiceAfterSalesRules.targetView(null));
        assertEquals(Map.of("type", "NONE"), ServiceAfterSalesRules.targetView("bad"));
        assertEquals(Map.of("type", "NONE"), ServiceAfterSalesRules.targetView(Map.of("type", "UNKNOWN")));
        assertEquals(Map.of("type", "NONE"), ServiceAfterSalesRules.targetView(Map.of("type", "H5")));
        assertEquals(Map.of("type", "NONE"), ServiceAfterSalesRules.targetView(Map.of("type", "NATIVE")));

        Map<String, Object> h5Raw = new LinkedHashMap<>();
        h5Raw.put("type", "H5");
        h5Raw.put("url", "https://h5.example/path");
        h5Raw.put("extra", "not-leak");
        Map<String, Object> h5 = ServiceAfterSalesRules.targetView(h5Raw);
        assertEquals(List.of("type", "url"), List.copyOf(h5.keySet()));

        Map<String, Object> nativeRaw = new LinkedHashMap<>();
        nativeRaw.put("type", "NATIVE");
        nativeRaw.put("routeCode", "service.aftersales.store");
        nativeRaw.put("params", new LinkedHashMap<>(Map.of("dealershipCode", "D001")));
        nativeRaw.put("extra", "not-leak");
        Map<String, Object> nativeView = ServiceAfterSalesRules.targetView(nativeRaw);
        assertEquals(List.of("type", "routeCode", "params"),
                List.copyOf(nativeView.keySet()));

        // 组件配置带多余字段/非字符串参数时读取路径裁剪（保存路径仍严格 105024）
        Map<String, Object> config = afterSalesConfig(true, 5000, h5Raw, nativeRaw, h5Raw, nativeRaw);
        ServicePageContentService contentService = new ServicePageContentService(mock(ServicePageRepository.class));
        Map<String, Object> component = components(contentService.toPageView(release("sr_1"),
                List.of(new ServiceComponentData(ServicePageComponent.builder()
                        .componentId("sc_after_sales").pageId("sr_1")
                        .componentType(ServiceComponentType.SERVICE_AFTER_SALES).sortNo(40)
                        .config(config).conditions(List.of()).build(), List.of())),
                ServiceTargetingContext.empty(), false).toView()).get(0);
        assertEquals(List.of("type", "url"),
                List.copyOf(targetMap(component.get("imageTarget")).keySet()));
        assertEquals(List.of("type", "routeCode", "params"),
                List.copyOf(targetMap(component.get("storeTarget")).keySet()));
    }

    @Test
    @DisplayName("标题兼容：旧配置缺字段/null 默认显示；显式空串/空白输出 \"\"；合法值原样；预览同构")
    void 标题兼容读取与预览() {
        ServicePageContentService contentService = new ServicePageContentService(mock(ServicePageRepository.class));

        // 旧持久化配置缺 titleKey 字段（模拟库中旧发布版本 config_json）
        Map<String, Object> legacyMissing = afterSalesConfig(true, 5000,
                Map.of("type", "NONE"), Map.of("type", "NONE"),
                Map.of("type", "NONE"), Map.of("type", "NONE"));
        assertFalse(legacyMissing.containsKey("titleKey"));
        Map<String, Object> legacyView = viewOf(contentService, legacyMissing, false);
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, legacyView.get("titleKey"));

        // 值为 null 同样按默认显示
        Map<String, Object> legacyNull = new LinkedHashMap<>(legacyMissing);
        legacyNull.put("titleKey", null);
        assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                viewOf(contentService, legacyNull, false).get("titleKey"));

        // 显式空串 / 空白 -> 输出空串（隐藏标题，字段仍存在）
        for (String blank : List.of("", "   ")) {
            Map<String, Object> config = new LinkedHashMap<>(legacyMissing);
            config.put("titleKey", blank);
            Map<String, Object> view = viewOf(contentService, config, false);
            assertTrue(view.containsKey("titleKey"));
            assertEquals("", view.get("titleKey"));
            Map<String, Object> preview = viewOf(contentService, config, true);
            assertTrue(preview.containsKey("titleKey"));
            assertEquals("", preview.get("titleKey"));
        }

        // 合法值原样输出
        Map<String, Object> explicit = new LinkedHashMap<>(legacyMissing);
        explicit.put("titleKey", ServiceAfterSalesRules.TITLE_KEY);
        assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                viewOf(contentService, explicit, false).get("titleKey"));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                viewOf(contentService, explicit, true).get("titleKey"));

        // 未知脏数据读取容错回退默认，不输出未知 key
        Map<String, Object> dirty = new LinkedHashMap<>(legacyMissing);
        dirty.put("titleKey", "foo");
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, viewOf(contentService, dirty, false).get("titleKey"));
        Map<String, Object> dirtyType = new LinkedHashMap<>(legacyMissing);
        dirtyType.put("titleKey", 123);
        assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                viewOf(contentService, dirtyType, false).get("titleKey"));
    }

    @Test
    @DisplayName("titleKeyForView 兼容口径：缺字段/null 默认，空白空串，合法/未知/非字符串收敛")
    void titleKeyForView口径() {
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, ServiceAfterSalesRules.titleKeyForView(null));
        assertEquals("", ServiceAfterSalesRules.titleKeyForView(""));
        assertEquals("", ServiceAfterSalesRules.titleKeyForView("   "));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                ServiceAfterSalesRules.titleKeyForView("service_after_sales_title"));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                ServiceAfterSalesRules.titleKeyForView(" service_after_sales_title "));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, ServiceAfterSalesRules.titleKeyForView("foo"));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, ServiceAfterSalesRules.titleKeyForView(123));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY,
                ServiceAfterSalesRules.titleKeyForView(Map.of("key", "service_after_sales_title")));
    }

    @Test
    @DisplayName("双向兼容：含售后组件时既有组件正常；旧配置无售后组件时其他组件正常；能源输出不变")
    void 双向兼容夹具() {
        ServicePageContentService contentService = new ServicePageContentService(mock(ServicePageRepository.class));
        ServicePageComponent grid = ServicePageComponent.builder()
                .componentId("sc_grid").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_GRID).sortNo(10)
                .config(new LinkedHashMap<>(Map.of("titleKey", "convenient_service", "columns", 4)))
                .conditions(List.of()).build();
        ServicePageItem gridItem = ServicePageItem.builder().itemId("si_1").componentId("sc_grid")
                .entryKey("roadside_assistance").titleKey("roadside_assistance")
                .iconKind(ServiceIconKind.RESOURCE_KEY).iconValue("roadside_assistance")
                .target(ServiceTarget.none()).sortNo(10).conditions(List.of())
                .displaySnapshot(new LinkedHashMap<>(Map.of("entryKey", "roadside_assistance")))
                .build();
        ServicePageComponent afterSales = ServicePageComponent.builder()
                .componentId("sc_after_sales").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_AFTER_SALES).sortNo(40)
                .config(afterSalesConfig(true, 50000,
                        Map.of("type", "NONE"), Map.of("type", "NONE"),
                        Map.of("type", "NONE"), Map.of("type", "NONE")))
                .conditions(List.of()).build();

        // 新配置含 SERVICE_AFTER_SALES：其他已知组件正常，售后组件平铺含 titleKey 且无 items
        List<Map<String, Object>> newComponents = components(contentService.toPageView(release("sr_1"),
                List.of(new ServiceComponentData(grid, List.of(gridItem)),
                        new ServiceComponentData(afterSales, List.of())),
                ServiceTargetingContext.empty(), false).toView());
        assertEquals(2, newComponents.size());
        assertEquals("SERVICE_GRID", newComponents.get(0).get("type"));
        assertEquals(4, newComponents.get(0).get("columns"));
        assertEquals(List.of("componentId", "type", "sortNo", "titleKey", "style", "columns",
                "visible", "items"), List.copyOf(newComponents.get(0).keySet()));
        assertEquals(1, ((List<?>) newComponents.get(0).get("items")).size());
        assertEquals("SERVICE_AFTER_SALES", newComponents.get(1).get("type"));
        assertEquals(50000, newComponents.get(1).get("radiusMeters"));
        assertEquals(ServiceAfterSalesRules.TITLE_KEY, newComponents.get(1).get("titleKey"));
        assertFalse(newComponents.get(1).containsKey("items"));

        // 旧配置（无 SERVICE_AFTER_SALES）：其他已知组件行为不变
        List<Map<String, Object>> oldComponents = components(contentService.toPageView(release("sr_old"),
                List.of(new ServiceComponentData(grid, List.of(gridItem))),
                ServiceTargetingContext.empty(), false).toView());
        assertEquals(1, oldComponents.size());
        Map<String, Object> oldGrid = oldComponents.get(0);
        assertEquals("SERVICE_GRID", oldGrid.get("type"));
        assertEquals(4, oldGrid.get("columns"));
        assertEquals(1, ((List<?>) oldGrid.get("items")).size());
        assertFalse(oldGrid.containsKey("imageUrl"));
        assertFalse(oldGrid.containsKey("radiusMeters"));
        String oldJson = ServiceJson.write(oldGrid);
        assertFalse(oldJson.contains("SERVICE_AFTER_SALES"));

        // 能源组件输出完全不变（含可得字段，无售后字段）
        ServicePageComponent energy = ServicePageComponent.builder()
                .componentId("sc_energy").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_ENERGY).sortNo(20)
                .config(new LinkedHashMap<>(Map.of("titleKey", "service_energy_title",
                        "visible", true, "radiusMeters", 5000, "onlyAvailable", false,
                        "sourceScope", "ALL")))
                .conditions(List.of()).build();
        List<Map<String, Object>> energyComponents = components(contentService.toPageView(release("sr_energy"),
                List.of(new ServiceComponentData(energy, List.of())),
                ServiceTargetingContext.empty(), false).toView());
        Map<String, Object> energyView = energyComponents.get(0);
        assertEquals(List.of("componentId", "type", "sortNo", "titleKey", "radiusMeters",
                "onlyAvailable", "sourceScope", "visible", "mapTarget", "stationTarget", "moreTarget"),
                List.copyOf(energyView.keySet()));
        assertEquals("service_energy_title", energyView.get("titleKey"));
        assertEquals(5000, energyView.get("radiusMeters"));
        assertFalse(energyView.containsKey("imageUrl"));
        assertFalse(energyView.containsKey("imageTarget"));
        assertFalse(energyView.containsKey("storeTarget"));
        assertFalse(energyView.containsKey("bookingTarget"));
        assertFalse(energyView.containsKey("items"));
    }

    private Map<String, Object> viewOf(ServicePageContentService contentService,
                                       Map<String, Object> config, boolean preview) {
        ServicePageComponent afterSales = ServicePageComponent.builder()
                .componentId("sc_after_sales").pageId(preview ? "sp_1" : "sr_1")
                .componentType(ServiceComponentType.SERVICE_AFTER_SALES).sortNo(40)
                .config(config).conditions(List.of()).build();
        return components(contentService.toPageView(release(preview ? "sp_1" : "sr_1"),
                List.of(new ServiceComponentData(afterSales, List.of())),
                ServiceTargetingContext.empty(), preview).toView()).get(0);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> components(Map<String, Object> view) {
        return (List<Map<String, Object>>) view.get("components");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> targetMap(Object value) {
        return (Map<String, Object>) value;
    }

    private Map<String, Object> afterSalesConfig(boolean visible, int radiusMeters,
                                                  Map<String, Object> imageTarget,
                                                  Map<String, Object> storeTarget,
                                                  Map<String, Object> bookingTarget,
                                                  Map<String, Object> moreTarget) {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("imageUrl", IMAGE_URL);
        config.put("visible", visible);
        config.put("radiusMeters", radiusMeters);
        config.put("imageTarget", imageTarget);
        config.put("storeTarget", storeTarget);
        config.put("bookingTarget", bookingTarget);
        config.put("moreTarget", moreTarget);
        return config;
    }

    private ServicePage release(String releaseId) {
        return ServicePage.builder().pageId(releaseId).pageCode("SERVICE").pageVersion(1)
                .status(ServicePageStatus.PUBLISHED)
                .targeting(List.of()).contentHash("hash")
                .publishedAt(Instant.parse("2026-12-30T10:00:00Z")).lockVersion(0).build();
    }
}
