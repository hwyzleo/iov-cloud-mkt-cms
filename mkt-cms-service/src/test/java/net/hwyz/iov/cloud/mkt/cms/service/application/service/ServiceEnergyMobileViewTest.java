package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceJson;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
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

/**
 * 能源组件手机只读契约视图与双向兼容夹具测试（MKT-CMS-DSN-CR-014 §4 / §7 / §9）。
 *
 * @author hwyz_leo
 */
@DisplayName("SERVICE_ENERGY 手机只读契约与双向兼容")
class ServiceEnergyMobileViewTest {

    private final ServicePageContentService contentService =
            new ServicePageContentService(mock(ServicePageRepository.class));

    @Test
    @DisplayName("SERVICE_ENERGY 组件层平铺字段完整、无 items、不下发 conditions/targeting")
    void 平铺字段与无条目() {
        ServicePageComponent energy = ServicePageComponent.builder()
                .componentId("sc_energy").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_ENERGY).sortNo(40)
                .config(energyConfig("service_energy_title", true, 5000, true, "REAL"))
                .conditions(List.of(Map.of("dimension", "LOGIN", "operator", "EQ",
                        "values", List.of("true"))))
                .build();
        ServicePage page = release("sr_1");
        ServicePageView missView = contentService.toPageView(page,
                List.of(new ServiceComponentData(energy, List.of())),
                ServiceTargetingContext.builder().login(false).build(), false);
        Map<String, Object> component = components(missView.toView()).get(0);
        assertEquals("SERVICE_ENERGY", component.get("type"));
        assertEquals("sc_energy", component.get("componentId"));
        assertEquals(40, component.get("sortNo"));
        assertEquals("service_energy_title", component.get("titleKey"));
        assertEquals(5000, component.get("radiusMeters"));
        assertEquals(true, component.get("onlyAvailable"));
        assertEquals("REAL", component.get("sourceScope"));
        assertEquals(false, component.get("visible"), "未命中服务端定向条件时 visible=false");
        assertEquals(List.of("componentId", "type", "sortNo", "titleKey", "radiusMeters",
                "onlyAvailable", "sourceScope", "visible", "mapTarget", "stationTarget", "moreTarget"),
                List.copyOf(component.keySet()));
        assertEquals(Map.of("type", "NONE"), component.get("mapTarget"));
        assertEquals(Map.of("type", "NONE"), component.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), component.get("moreTarget"));
        assertFalse(component.containsKey("items"));
        assertFalse(component.containsKey("conditions"));
        assertFalse(component.containsKey("columns"));
        assertFalse(component.containsKey("intervalSeconds"));
        assertFalse(component.containsKey("bodyKey"));

        ServicePageView hitView = contentService.toPageView(page,
                List.of(new ServiceComponentData(energy, List.of())),
                ServiceTargetingContext.builder().login(true).build(), false);
        Map<String, Object> hit = components(hitView.toView()).get(0);
        assertEquals(true, hit.get("visible"));
        // 预览与手机同构，不下发 conditions/targeting
        ServicePageView preview = contentService.toPageView(page,
                List.of(new ServiceComponentData(energy, List.of())),
                ServiceTargetingContext.builder().login(true).build(), true);
        String previewJson = ServiceJson.write(preview.toView());
        assertFalse(previewJson.contains("conditions"));
        assertFalse(previewJson.contains("targeting"));
        assertTrue(previewJson.contains("\"preview\":true"));

        // 配置层 visible=false 时即使条件命中也不可见
        ServicePageComponent hidden = energy.toBuilder()
                .config(energyConfig("service_energy_title", false, 5000, false, "ALL")).build();
        Map<String, Object> hiddenView = components(contentService.toPageView(page,
                List.of(new ServiceComponentData(hidden, List.of())),
                ServiceTargetingContext.builder().login(true).build(), false).toView()).get(0);
        assertEquals(false, hiddenView.get("visible"));
    }

    @Test
    @DisplayName("缺省补齐兜底：老/缺失配置字段输出 radiusMeters=5000、onlyAvailable=false、sourceScope=ALL、visible=true")
    void 缺失配置兜底() {
        ServicePageComponent energy = ServicePageComponent.builder()
                .componentId("sc_energy").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_ENERGY).sortNo(40)
                .config(new LinkedHashMap<>())
                .conditions(List.of()).build();
        Map<String, Object> component = components(contentService.toPageView(release("sr_1"),
                List.of(new ServiceComponentData(energy, List.of())),
                ServiceTargetingContext.empty(), false).toView()).get(0);
        assertNull(component.get("titleKey"));
        assertEquals(5000, component.get("radiusMeters"));
        assertEquals(false, component.get("onlyAvailable"));
        assertEquals("ALL", component.get("sourceScope"));
        assertEquals(true, component.get("visible"));
        assertEquals(Map.of("type", "NONE"), component.get("mapTarget"));
        assertEquals(Map.of("type", "NONE"), component.get("stationTarget"));
        assertEquals(Map.of("type", "NONE"), component.get("moreTarget"));
        assertFalse(component.containsKey("items"));
        assertFalse(component.containsKey("conditions"));
        assertFalse(component.containsKey("targeting"));
    }

    @Test
    @DisplayName("三个跳转位平铺下发：NONE/H5/NATIVE 仅必要字段，无 items/conditions/targeting")
    void 三个跳转位平铺下发() {
        Map<String, Object> config = energyConfig("service_energy_title", true, 5000, false, "ALL");
        config.put("mapTarget", Map.of("type", "NONE"));
        config.put("stationTarget", Map.of("type", "H5",
                "url", "https://h5.example/station?stationId=configured&from=energy"));
        config.put("moreTarget", Map.of("type", "NATIVE", "routeCode", "service.route",
                "params", Map.of("from", "energy", "tab", "more")));
        ServicePageComponent energy = ServicePageComponent.builder()
                .componentId("sc_energy").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_ENERGY).sortNo(40)
                .config(config).conditions(List.of()).build();
        Map<String, Object> component = components(contentService.toPageView(release("sr_1"),
                List.of(new ServiceComponentData(energy, List.of())),
                ServiceTargetingContext.empty(), false).toView()).get(0);

        Map<String, Object> mapTarget = targetMap(component.get("mapTarget"));
        Map<String, Object> stationTarget = targetMap(component.get("stationTarget"));
        Map<String, Object> moreTarget = targetMap(component.get("moreTarget"));
        assertEquals(Map.of("type", "NONE"), mapTarget);
        assertEquals(List.of("type"), List.copyOf(mapTarget.keySet()));
        assertEquals(Map.of("type", "H5", "url",
                "https://h5.example/station?stationId=configured&from=energy"), stationTarget);
        assertEquals(List.of("type", "url"), List.copyOf(stationTarget.keySet()));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.route",
                "params", Map.of("from", "energy", "tab", "more")), moreTarget);
        assertEquals(List.of("type", "routeCode", "params"), List.copyOf(moreTarget.keySet()));
        assertFalse(component.containsKey("items"));
        assertFalse(component.containsKey("conditions"));
        assertFalse(component.containsKey("targeting"));
        String json = ServiceJson.write(component);
        assertFalse(json.contains("conditions"));
        assertFalse(json.contains("targeting"));
        assertFalse(json.contains("items"));
    }

    @Test
    @DisplayName("stationTarget 配置 stationId 原样输出，CMS 不改写/不注入")
    void stationTarget原样输出不注入() {
        Map<String, Object> configured = energyConfig("service_energy_title", true, 5000, false, "ALL");
        configured.put("stationTarget", Map.of("type", "NATIVE", "routeCode", "service.route",
                "params", Map.of("stationId", "configured-id")));
        Map<String, Object> noStation = energyConfig("service_energy_title", true, 5000, false, "ALL");
        String h5Url = "https://h5.example/station?from=energy";
        noStation.put("stationTarget", Map.of("type", "H5", "url", h5Url));

        Map<String, Object> configuredView = components(contentService.toPageView(release("sr_1"),
                List.of(new ServiceComponentData(energyComponent(configured), List.of())),
                ServiceTargetingContext.empty(), false).toView()).get(0);
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.route",
                "params", Map.of("stationId", "configured-id")), configuredView.get("stationTarget"));

        Map<String, Object> noStationView = components(contentService.toPageView(release("sr_2"),
                List.of(new ServiceComponentData(energyComponent(noStation), List.of())),
                ServiceTargetingContext.empty(), false).toView()).get(0);
        assertEquals(Map.of("type", "H5", "url", h5Url), noStationView.get("stationTarget"));
    }

    @Test
    @DisplayName("双向兼容夹具：含能源组件时其他已知组件正常；无能源组件（旧配置）其他组件正常")
    void 双向兼容夹具() {
        ServicePageComponent grid = ServicePageComponent.builder()
                .componentId("sc_grid").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_GRID).sortNo(10)
                .config(new LinkedHashMap<>(Map.of("titleKey", "convenient_service", "columns", 4)))
                .conditions(List.of()).build();
        ServicePageItem gridItem = ServicePageItem.builder().itemId("si_1").componentId("sc_grid")
                .entryKey("roadside_assistance").titleKey("roadside_assistance")
                .iconKind(net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind.RESOURCE_KEY)
                .iconValue("roadside_assistance")
                .target(net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget.none())
                .sortNo(10).conditions(List.of())
                .displaySnapshot(new LinkedHashMap<>(Map.of("entryKey", "roadside_assistance")))
                .build();
        ServicePageComponent energy = ServicePageComponent.builder()
                .componentId("sc_energy").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_ENERGY).sortNo(40)
                .config(energyConfig("service_energy_title", true, 50000, false, "SIMULATED"))
                .conditions(List.of()).build();

        // 新配置含 SERVICE_ENERGY：其他已知组件正常，能源组件平铺无 items
        Map<String, Object> newView = contentService.toPageView(release("sr_1"),
                List.of(new ServiceComponentData(grid, List.of(gridItem)),
                        new ServiceComponentData(energy, List.of())),
                ServiceTargetingContext.empty(), false).toView();
        List<Map<String, Object>> newComponents = components(newView);
        assertEquals(2, newComponents.size());
        assertEquals("SERVICE_GRID", newComponents.get(0).get("type"));
        assertEquals(4, newComponents.get(0).get("columns"));
        assertEquals(1, ((List<?>) newComponents.get(0).get("items")).size());
        assertEquals("SERVICE_ENERGY", newComponents.get(1).get("type"));
        assertEquals(50000, newComponents.get(1).get("radiusMeters"));
        assertEquals("SIMULATED", newComponents.get(1).get("sourceScope"));
        assertFalse(newComponents.get(1).containsKey("items"));

        // 旧配置（无 SERVICE_ENERGY）：其他已知组件行为不变，不下发 energy 字段
        Map<String, Object> oldView = contentService.toPageView(release("sr_old"),
                List.of(new ServiceComponentData(grid, List.of(gridItem))),
                ServiceTargetingContext.empty(), false).toView();
        List<Map<String, Object>> oldComponents = components(oldView);
        assertEquals(1, oldComponents.size());
        Map<String, Object> oldGrid = oldComponents.get(0);
        assertEquals("SERVICE_GRID", oldGrid.get("type"));
        assertEquals(4, oldGrid.get("columns"));
        assertEquals(1, ((List<?>) oldGrid.get("items")).size());
        assertFalse(oldGrid.containsKey("radiusMeters"));
        assertFalse(oldGrid.containsKey("onlyAvailable"));
        assertFalse(oldGrid.containsKey("sourceScope"));
        String oldJson = ServiceJson.write(oldView);
        assertFalse(oldJson.contains("SERVICE_ENERGY"));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> components(Map<String, Object> view) {
        return (List<Map<String, Object>>) view.get("components");
    }

    private ServicePageComponent energyComponent(Map<String, Object> config) {
        return ServicePageComponent.builder()
                .componentId("sc_energy").pageId("sr_1")
                .componentType(ServiceComponentType.SERVICE_ENERGY).sortNo(40)
                .config(config).conditions(List.of()).build();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> targetMap(Object value) {
        return (Map<String, Object>) value;
    }

    private ServicePage release(String releaseId) {
        return ServicePage.builder().pageId(releaseId).pageCode("SERVICE").pageVersion(1)
                .status(net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus.PUBLISHED)
                .targeting(List.of()).contentHash("hash")
                .publishedAt(Instant.parse("2026-12-28T10:00:00Z")).lockVersion(0).build();
    }

    private Map<String, Object> energyConfig(String titleKey, boolean visible, int radiusMeters,
                                             boolean onlyAvailable, String sourceScope) {
        Map<String, Object> config = new LinkedHashMap<>();
        if (titleKey != null) {
            config.put("titleKey", titleKey);
        }
        config.put("visible", visible);
        config.put("radiusMeters", radiusMeters);
        config.put("onlyAvailable", onlyAvailable);
        config.put("sourceScope", sourceScope);
        return config;
    }
}
