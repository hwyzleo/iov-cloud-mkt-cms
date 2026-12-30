package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mobile;

import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServiceMobileQueryAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceComponentView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView;
import net.hwyz.iov.cloud.mkt.cms.service.support.JsonTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 服务页手机端只读契约与错误码映射测试（AT-053 / AT-054 / AT-055）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("手机服务页 - 契约/ETag/304/错误码映射")
class MobileServiceControllerTest {

    @Mock
    private ServiceMobileQueryAppService mobileQueryAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MobileServiceController controller = new MobileServiceController(mobileQueryAppService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new MappingJackson2MessageConverter())
                .build();
    }

    @Test
    @DisplayName("当前页返回 schemaVersion/pageCode/releaseId/components 与 ETag；条件请求 304")
    void 当前页与304契约() throws Exception {
        Map<String, Object> gridItem = new LinkedHashMap<>();
        gridItem.put("itemId", "si_01");
        gridItem.put("entryKey", "roadside_assistance");
        gridItem.put("sortNo", 10);
        gridItem.put("titleKey", "roadside_assistance");
        gridItem.put("subtitleKey", null);
        gridItem.put("icon", Map.of("kind", "RESOURCE_KEY", "value", "roadside_assistance"));
        gridItem.put("target", Map.of("type", "NONE"));
        gridItem.put("badge", null);
        gridItem.put("loginRequired", false);
        Map<String, Object> bannerItem = new LinkedHashMap<>();
        bannerItem.put("itemId", "si_02");
        bannerItem.put("entryKey", "edit");
        bannerItem.put("sortNo", 10);
        bannerItem.put("imageUrl", "https://assets.example/b.png");
        bannerItem.put("titleKey", "edit");
        bannerItem.put("target", Map.of("type", "NONE"));
        ServicePageView page = ServicePageView.builder()
                .pageCode("SERVICE").releaseId("sr_01")
                .publishedAt("2026-12-25T10:00:00Z")
                .components(List.of(
                        ServiceComponentView.builder().type("SERVICE_GRID").componentId("sc_01").sortNo(10)
                                .titleKey("convenient_service").style("ICON_GRID").columns(4).visible(true)
                                .items(List.of(gridItem)).build(),
                        ServiceComponentView.builder().type("SERVICE_BANNER").componentId("sc_02").sortNo(20)
                                .titleKey(null).intervalSeconds(5).visible(true)
                                .items(List.of(bannerItem)).build(),
                        ServiceComponentView.builder().type("SERVICE_NOTICE").componentId("sc_03").sortNo(30)
                                .titleKey("service_notice_title").bodyKey("service_notice_body")
                                .visible(true).items(List.of()).build()))
                .build();
        when(mobileQueryAppService.current(anyMap())).thenReturn(page);

        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("X-Account-Id", "acct_1"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().string("ETag", "\"sr_01\""))
                .andExpect(header().string("Vary",
                        org.hamcrest.Matchers.containsString("X-Account-Id")))
                .andExpect(jsonPath("$.data.schemaVersion").value(1))
                .andExpect(jsonPath("$.data.pageCode").value("SERVICE"))
                .andExpect(jsonPath("$.data.releaseId").value("sr_01"))
                .andExpect(jsonPath("$.data.components[0].type").value("SERVICE_GRID"))
                .andExpect(jsonPath("$.data.components[0].columns").value(4))
                .andExpect(jsonPath("$.data.components[0].visible").value(true))
                .andExpect(jsonPath("$.data.components[0].items[0].entryKey")
                        .value("roadside_assistance"))
                .andExpect(jsonPath("$.data.components[0].items[0].target.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[1].intervalSeconds").value(5))
                .andExpect(jsonPath("$.data.components[1].items[0].imageUrl")
                        .value("https://assets.example/b.png"))
                .andExpect(jsonPath("$.data.components[2].bodyKey").value("service_notice_body"))
                .andExpect(jsonPath("$.data.components[2].items").isEmpty())
                .andExpect(jsonPath("$.data.components[0].conditions").doesNotExist())
                .andExpect(jsonPath("$.data.targeting").doesNotExist());

        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("If-None-Match", "\"sr_01\""))
                .andExpect(status().isNotModified())
                .andExpect(header().string("ETag", "\"sr_01\""))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(content().string(""));

        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("If-None-Match", "\"sr_old\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.releaseId").value("sr_01"));
    }

    @Test
    @DisplayName("含 SERVICE_ENERGY 页面为动态页：无 ETag、忽略 If-None-Match 始终 200、保留 no-cache")
    void 能源动态页无ETag始终200() throws Exception {
        ServiceComponentView energy = ServiceComponentView.builder()
                .type("SERVICE_ENERGY").componentId("sc_energy").sortNo(40)
                .titleKey("service_energy_title").radiusMeters(5000)
                .onlyAvailable(false).sourceScope("ALL").visible(true)
                .items(List.of()).build();
        ServiceComponentView grid = ServiceComponentView.builder()
                .type("SERVICE_GRID").componentId("sc_grid").sortNo(10)
                .titleKey("convenient_service").style("ICON_GRID").columns(4).visible(true)
                .items(List.of()).build();
        ServicePageView page = ServicePageView.builder()
                .pageCode("SERVICE").releaseId("sr_energy")
                .publishedAt("2026-12-28T10:00:00Z")
                .components(List.of(grid, energy)).build();
        when(mobileQueryAppService.current(anyMap())).thenReturn(page);

        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("If-None-Match", "\"sr_energy\""))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().string("Vary",
                        org.hamcrest.Matchers.containsString("X-Account-Id")))
                .andExpect(jsonPath("$.data.releaseId").value("sr_energy"))
                .andExpect(jsonPath("$.data.components[0].type").value("SERVICE_GRID"))
                .andExpect(jsonPath("$.data.components[1].type").value("SERVICE_ENERGY"))
                .andExpect(jsonPath("$.data.components[1].componentId").value("sc_energy"))
                .andExpect(jsonPath("$.data.components[1].titleKey").value("service_energy_title"))
                .andExpect(jsonPath("$.data.components[1].sortNo").value(40))
                .andExpect(jsonPath("$.data.components[1].radiusMeters").value(5000))
                .andExpect(jsonPath("$.data.components[1].onlyAvailable").value(false))
                .andExpect(jsonPath("$.data.components[1].sourceScope").value("ALL"))
                .andExpect(jsonPath("$.data.components[1].visible").value(true))
                .andExpect(jsonPath("$.data.components[1].mapTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[1].stationTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[1].moreTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[1].items").doesNotExist())
                .andExpect(jsonPath("$.data.components[1].conditions").doesNotExist());

        // 未携带 If-None-Match 同样 200 且无 ETag
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(jsonPath("$.data.components[1].radiusMeters").value(5000));
    }

    @Test
    @DisplayName("含 SERVICE_AFTER_SALES 页面为动态页：无 ETag、忽略 If-None-Match 始终 200，字段平铺")
    void 售后动态页无ETag始终200() throws Exception {
        ServiceComponentView afterSales = ServiceComponentView.builder()
                .type("SERVICE_AFTER_SALES").componentId("sc_after_sales").sortNo(40)
                .imageUrl("https://assets.example/after-sales.png")
                .visible(true).radiusMeters(5000)
                .imageTarget(new LinkedHashMap<>(Map.of("type", "H5",
                        "url", "https://h5.example/after-sales/image")))
                .storeTarget(new LinkedHashMap<>(Map.of("type", "NATIVE",
                        "routeCode", "service.aftersales.store",
                        "params", Map.of("dealershipCode", "D001"))))
                .bookingTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .moreTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .titleKey("service_after_sales_title").items(List.of()).build();
        ServiceComponentView grid = ServiceComponentView.builder()
                .type("SERVICE_GRID").componentId("sc_grid").sortNo(10)
                .titleKey("convenient_service").style("ICON_GRID").columns(4).visible(true)
                .items(List.of()).build();
        ServicePageView page = ServicePageView.builder()
                .pageCode("SERVICE").releaseId("sr_after_sales")
                .publishedAt("2026-12-30T10:00:00Z")
                .components(List.of(grid, afterSales)).build();
        when(mobileQueryAppService.current(anyMap())).thenReturn(page);

        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("If-None-Match", "\"sr_after_sales\""))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().string("Vary",
                        org.hamcrest.Matchers.containsString("X-Account-Id")))
                .andExpect(jsonPath("$.data.releaseId").value("sr_after_sales"))
                .andExpect(jsonPath("$.data.components[0].type").value("SERVICE_GRID"))
                .andExpect(jsonPath("$.data.components[1].type").value("SERVICE_AFTER_SALES"))
                .andExpect(jsonPath("$.data.components[1].componentId").value("sc_after_sales"))
                .andExpect(jsonPath("$.data.components[1].sortNo").value(40))
                .andExpect(jsonPath("$.data.components[1].imageUrl")
                        .value("https://assets.example/after-sales.png"))
                .andExpect(jsonPath("$.data.components[1].visible").value(true))
                .andExpect(jsonPath("$.data.components[1].radiusMeters").value(5000))
                .andExpect(jsonPath("$.data.components[1].imageTarget.type").value("H5"))
                .andExpect(jsonPath("$.data.components[1].imageTarget.url")
                        .value("https://h5.example/after-sales/image"))
                .andExpect(jsonPath("$.data.components[1].storeTarget.type").value("NATIVE"))
                .andExpect(jsonPath("$.data.components[1].storeTarget.routeCode")
                        .value("service.aftersales.store"))
                .andExpect(jsonPath("$.data.components[1].storeTarget.params.dealershipCode")
                        .value("D001"))
                .andExpect(jsonPath("$.data.components[1].bookingTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[1].moreTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[1].titleKey")
                        .value("service_after_sales_title"))
                .andExpect(jsonPath("$.data.components[1].items").doesNotExist())
                .andExpect(jsonPath("$.data.components[1].conditions").doesNotExist())
                .andExpect(jsonPath("$.data.targeting").doesNotExist());

        // 未携带 If-None-Match 同样 200 且无 ETag
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(jsonPath("$.data.components[1].imageUrl")
                        .value("https://assets.example/after-sales.png"));
    }

    @Test
    @DisplayName("SERVICE_AFTER_SALES 平铺 titleKey：缺省兜底默认、显式空串输出空串")
    void 售后标题字段平铺() throws Exception {
        ServiceComponentView defaultTitle = ServiceComponentView.builder()
                .type("SERVICE_AFTER_SALES").componentId("sc_after_sales_default").sortNo(40)
                .imageUrl("https://assets.example/after-sales.png")
                .visible(true).radiusMeters(5000)
                .imageTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .storeTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .bookingTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .moreTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .items(List.of()).build();
        ServiceComponentView clearedTitle = ServiceComponentView.builder()
                .type("SERVICE_AFTER_SALES").componentId("sc_after_sales_cleared").sortNo(50)
                .titleKey("")
                .imageUrl("https://assets.example/after-sales-2.png")
                .visible(true).radiusMeters(5000)
                .imageTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .storeTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .bookingTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .moreTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .items(List.of()).build();
        ServicePageView page = ServicePageView.builder()
                .pageCode("SERVICE").releaseId("sr_after_sales_titles")
                .publishedAt("2026-12-30T10:00:00Z")
                .components(List.of(defaultTitle, clearedTitle)).build();
        when(mobileQueryAppService.current(anyMap())).thenReturn(page);

        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(jsonPath("$.data.components[0].type").value("SERVICE_AFTER_SALES"))
                .andExpect(jsonPath("$.data.components[0].titleKey").value("service_after_sales_title"))
                .andExpect(jsonPath("$.data.components[1].type").value("SERVICE_AFTER_SALES"))
                .andExpect(jsonPath("$.data.components[1].titleKey").value(""))
                .andExpect(jsonPath("$.data.components[0].items").doesNotExist())
                .andExpect(jsonPath("$.data.components[1].items").doesNotExist());
    }

    @Test
    @DisplayName("能源组件三跳转位契约：电话端平铺输出必要字段且无 items/conditions/targeting")
    void 能源组件三跳转位契约() throws Exception {
        Map<String, Object> mapTarget = new LinkedHashMap<>();
        mapTarget.put("type", "H5");
        mapTarget.put("url", "https://h5.example/map?from=energy");
        mapTarget.put("extra", "should-not-leak");
        ServiceComponentView energy = ServiceComponentView.builder()
                .type("SERVICE_ENERGY").componentId("sc_energy").sortNo(40)
                .titleKey("service_energy_title").radiusMeters(5000)
                .onlyAvailable(false).sourceScope("ALL").visible(true)
                .mapTarget(mapTarget)
                .stationTarget(new LinkedHashMap<>(Map.of("type", "NATIVE",
                        "routeCode", "service.route",
                        "params", Map.of("stationId", "configured-id"))))
                .moreTarget(new LinkedHashMap<>(Map.of("type", "NONE")))
                .items(List.of()).build();
        ServicePageView page = ServicePageView.builder()
                .pageCode("SERVICE").releaseId("sr_energy_targets")
                .publishedAt("2026-12-28T10:00:00Z")
                .components(List.of(energy)).build();
        when(mobileQueryAppService.current(anyMap())).thenReturn(page);

        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.components[0].mapTarget.type").value("H5"))
                .andExpect(jsonPath("$.data.components[0].mapTarget.url")
                        .value("https://h5.example/map?from=energy"))
                .andExpect(jsonPath("$.data.components[0].mapTarget.extra").doesNotExist())
                .andExpect(jsonPath("$.data.components[0].stationTarget.type").value("NATIVE"))
                .andExpect(jsonPath("$.data.components[0].stationTarget.routeCode").value("service.route"))
                .andExpect(jsonPath("$.data.components[0].stationTarget.params.stationId")
                        .value("configured-id"))
                .andExpect(jsonPath("$.data.components[0].moreTarget.type").value("NONE"))
                .andExpect(jsonPath("$.data.components[0].moreTarget.url").doesNotExist())
                .andExpect(jsonPath("$.data.components[0].items").doesNotExist())
                .andExpect(jsonPath("$.data.components[0].conditions").doesNotExist())
                .andExpect(jsonPath("$.data.targeting").doesNotExist());
    }

    @Test
    @DisplayName("未知组件类型容错：不影响已知组件、不误判动态页、不崩溃")
    void 未知组件类型容错() throws Exception {
        ServiceComponentView unknown = ServiceComponentView.builder()
                .type("SERVICE_FUTURE").componentId("sc_future").sortNo(50)
                .titleKey("future_title").visible(true).items(List.of()).build();
        ServiceComponentView grid = ServiceComponentView.builder()
                .type("SERVICE_GRID").componentId("sc_grid").sortNo(10)
                .titleKey("convenient_service").columns(4).visible(true).items(List.of()).build();
        ServicePageView page = ServicePageView.builder()
                .pageCode("SERVICE").releaseId("sr_future")
                .publishedAt("2026-12-28T10:00:00Z")
                .components(List.of(grid, unknown)).build();
        when(mobileQueryAppService.current(anyMap())).thenReturn(page);

        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"sr_future\""))
                .andExpect(jsonPath("$.data.components[0].type").value("SERVICE_GRID"))
                .andExpect(jsonPath("$.data.components[0].columns").value(4))
                .andExpect(jsonPath("$.data.components[1].type").value("SERVICE_FUTURE"))
                .andExpect(jsonPath("$.data.components[1].componentId").value("sc_future"));

        mockMvc.perform(get("/api/mobile/service/v1/pages/current")
                        .header("If-None-Match", "\"sr_future\""))
                .andExpect(status().isNotModified());
    }

    @Test
    @DisplayName("服务域错误码 105024～105030 HTTP 映射与统一 ApiResponse 包络")
    void 错误码映射() throws Exception {
        assertError(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, 400);
        assertError(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, 404);
        assertError(ServiceErrorCode.SERVICE_VERSION_CONFLICT, 409);
        assertError(ServiceErrorCode.SERVICE_PUBLISH_CONFLICT, 409);
        assertError(ServiceErrorCode.SERVICE_IDEMPOTENCY_CONFLICT, 409);
        assertError(ServiceErrorCode.SERVICE_SCHEDULE_CONFLICT, 409);
        assertError(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE, 503);
    }

    private void assertError(ServiceErrorCode errorCode, int status) throws Exception {
        doThrow(new ServiceException(errorCode, "测试错误"))
                .when(mobileQueryAppService).current(anyMap());
        mockMvc.perform(get("/api/mobile/service/v1/pages/current"))
                .andExpect(status().is(status))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value(Integer.parseInt(errorCode.getCode())))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    private static final class MappingJackson2MessageConverter extends MappingJackson2HttpMessageConverter {
        private MappingJackson2MessageConverter() {
            super(JsonTestSupport.objectMapper());
        }
    }
}
