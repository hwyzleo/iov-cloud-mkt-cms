package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import net.hwyz.iov.cloud.framework.security.annotation.RequiresPermissions;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePagePublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePageData;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePublishResult;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServiceMetadataAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServicePageAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServicePublishAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.NativeRouteProperties;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import net.hwyz.iov.cloud.mkt.cms.service.support.JsonTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 服务页管理 API 契约、权限注解与元数据测试（AT-051 / AT-052 / AT-055）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("MPT 服务页管理 API 契约与权限")
class MptServicePageControllerTest {

    @Mock
    private ServicePageAppService pageAppService;
    @Mock
    private ServicePublishAppService publishAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MptServicePageController controller = new MptServicePageController(pageAppService, publishAppService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new MappingJackson2MessageConverter())
                .build();
    }

    @Test
    @DisplayName("读取草稿与当前/待生效元信息：字段契约")
    void 草稿视图契约() throws Exception {
        when(pageAppService.normalizePageCode("SERVICE")).thenReturn("SERVICE");
        ServicePage draft = ServicePage.builder().pageId("sp_1").pageCode("SERVICE").pageVersion(0)
                .status(ServicePageStatus.DRAFT).lockVersion(3).targeting(List.of())
                .contentHash("hash").build();
        ServiceComponentData component = new ServiceComponentData(
                ServicePageComponent.builder().componentId("sc_1").pageId("sp_1")
                        .componentType(ServiceComponentType.SERVICE_GRID).sortNo(10)
                        .config(new LinkedHashMap<>(Map.of("titleKey", "convenient_service", "columns", 4)))
                        .conditions(List.of()).contentHash("ch").build(),
                List.of(ServicePageItem.builder().itemId("si_1").componentId("sc_1")
                        .entryKey("roadside_assistance").titleKey("roadside_assistance")
                        .iconKind(ServiceIconKind.RESOURCE_KEY).iconValue("roadside_assistance")
                        .target(ServiceTarget.none()).sortNo(10).conditions(List.of())
                        .displaySnapshot(Map.of("entryKey", "roadside_assistance"))
                        .contentHash("ih").build()));
        when(pageAppService.getDraft()).thenReturn(new ServicePageData(draft, List.of(component)));
        when(pageAppService.getCurrentRelease()).thenReturn(new ServicePageData(null, List.of()));
        when(pageAppService.getScheduledRelease()).thenReturn(null);

        mockMvc.perform(get("/api/mpt/service/v1/pages/SERVICE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageCode").value("SERVICE"))
                .andExpect(jsonPath("$.data.pageId").value("sp_1"))
                .andExpect(jsonPath("$.data.lockVersion").value(3))
                .andExpect(jsonPath("$.data.exists").value(true))
                .andExpect(jsonPath("$.data.targeting").isArray())
                .andExpect(jsonPath("$.data.components[0].componentId").value("sc_1"))
                .andExpect(jsonPath("$.data.components[0].type").value("SERVICE_GRID"))
                .andExpect(jsonPath("$.data.components[0].items[0].entryKey").value("roadside_assistance"))
                .andExpect(jsonPath("$.data.components[0].items[0].target.type").value("NONE"))
                .andExpect(jsonPath("$.data.current").doesNotExist());
    }

    @Test
    @DisplayName("保存草稿携带 lockVersion 与 components/targeting；发布携带完整命令字段")
    void 保存与发布契约() throws Exception {
        ServicePage draft = ServicePage.builder().pageId("sp_1").pageCode("SERVICE").pageVersion(0)
                .status(ServicePageStatus.DRAFT).lockVersion(1).targeting(List.of()).build();
        when(pageAppService.save(any())).thenReturn(new ServicePageData(draft, List.of()));
        when(pageAppService.getCurrentRelease()).thenReturn(new ServicePageData(null, List.of()));
        when(pageAppService.getScheduledRelease()).thenReturn(null);

        mockMvc.perform(put("/api/mpt/service/v1/pages/SERVICE")
                        .contentType("application/json")
                        .content("{\"lockVersion\":0,\"targeting\":[],\"components\":[{"
                                + "\"type\":\"SERVICE_GRID\",\"sortNo\":10,"
                                + "\"config\":{\"titleKey\":\"convenient_service\",\"columns\":4},"
                                + "\"items\":[{\"entryKey\":\"roadside_assistance\","
                                + "\"titleKey\":\"roadside_assistance\","
                                + "\"icon\":{\"kind\":\"RESOURCE_KEY\",\"value\":\"roadside_assistance\"},"
                                + "\"target\":{\"type\":\"NONE\"},\"sortNo\":10}]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lockVersion").value(1));
        ArgumentCaptor<ServicePageSaveCmd> saveCaptor = ArgumentCaptor.forClass(ServicePageSaveCmd.class);
        verify(pageAppService).save(saveCaptor.capture());
        assertEquals(0, saveCaptor.getValue().getLockVersion());
        assertEquals("SERVICE_GRID", saveCaptor.getValue().getComponents().get(0).getType());
        assertEquals(ServiceTargetType.NONE,
                saveCaptor.getValue().getComponents().get(0).getItems().get(0).getTarget().getType());

        ServicePage release = ServicePage.builder().pageId("sr_1").pageCode("SERVICE").pageVersion(1)
                .status(ServicePageStatus.PUBLISHED).publishedAt(Instant.parse("2026-12-25T10:00:00Z"))
                .publishedBy("tester").requestId("req-1").expectedReleaseId(null).build();
        when(publishAppService.publish(any())).thenReturn(new ServicePublishResult(release));
        mockMvc.perform(post("/api/mpt/service/v1/pages/SERVICE/action/publish")
                        .contentType("application/json")
                        .content("{\"requestId\":\"req-1\",\"expectedReleaseId\":null,\"lockVersion\":1,"
                                + "\"publishType\":\"IMMEDIATE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.releaseId").value("sr_1"))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));
        ArgumentCaptor<ServicePagePublishCmd> publishCaptor = ArgumentCaptor.forClass(ServicePagePublishCmd.class);
        verify(publishAppService).publish(publishCaptor.capture());
        assertEquals("req-1", publishCaptor.getValue().getRequestId());
        assertEquals(1, publishCaptor.getValue().getLockVersion());
        assertEquals("IMMEDIATE", publishCaptor.getValue().getPublishType());
    }

    @Test
    @DisplayName("下线/取消定时/历史/详情/复制/预览契约")
    void 其余管理动作契约() throws Exception {
        ServicePage offline = ServicePage.builder().pageId("sr_1").pageCode("SERVICE").pageVersion(1)
                .status(ServicePageStatus.OFFLINE).build();
        when(publishAppService.offline(eq("SERVICE"), nullable(String.class), eq(2), eq("req-off"))).thenReturn(offline);
        mockMvc.perform(post("/api/mpt/service/v1/pages/SERVICE/action/offline")
                        .contentType("application/json")
                        .content("{\"lockVersion\":2,\"requestId\":\"req-off\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OFFLINE"));
        verify(publishAppService).offline(eq("SERVICE"), nullable(String.class), eq(2), eq("req-off"));

        ServicePage canceled = ServicePage.builder().pageId("sr_2").pageCode("SERVICE").pageVersion(2)
                .status(ServicePageStatus.CANCELED).build();
        when(publishAppService.cancelSchedule(eq("SERVICE"), nullable(String.class))).thenReturn(canceled);
        mockMvc.perform(post("/api/mpt/service/v1/pages/SERVICE/action/cancel-schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELED"));

        ServicePage release = ServicePage.builder().pageId("sr_1").pageCode("SERVICE").pageVersion(1)
                .status(ServicePageStatus.PUBLISHED).build();
        when(pageAppService.releaseDetail("sr_1"))
                .thenReturn(new ServicePageData(release, List.of()));
        mockMvc.perform(get("/api/mpt/service/v1/page-releases/sr_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.releaseId").value("sr_1"))
                .andExpect(jsonPath("$.data.components").isArray());

        ServicePage draft = ServicePage.builder().pageId("sp_1").pageCode("SERVICE").pageVersion(0)
                .status(ServicePageStatus.DRAFT).lockVersion(1).build();
        when(pageAppService.copyToDraft(eq("sr_1"), nullable(String.class)))
                .thenReturn(new ServicePageData(draft, List.of()));
        when(pageAppService.getCurrentRelease()).thenReturn(new ServicePageData(null, List.of()));
        when(pageAppService.getScheduledRelease()).thenReturn(null);
        mockMvc.perform(post("/api/mpt/service/v1/page-releases/sr_1/action/copy-to-draft"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageId").value("sp_1"));

        ServicePageView preview = ServicePageView.builder().pageCode("SERVICE").releaseId("sp_1")
                .preview(true).components(List.of()).build();
        when(pageAppService.preview(eq("sp_1"), anyMap(), anyMap())).thenReturn(preview);
        mockMvc.perform(get("/api/mpt/service/v1/page-drafts/sp_1/preview")
                        .header("X-Device-Id", "dev_1")
                        .param("abBucket", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.preview").value(true))
                .andExpect(jsonPath("$.data.releaseId").value("sp_1"));
    }

    @Test
    @DisplayName("管理权限注解：query/add/edit/publish/offline 与独立命名空间")
    void 权限注解() throws Exception {
        assertPermission(MptServicePageController.class, "getDraft", "mkt:cms:service:query");
        assertPermission(MptServicePageController.class, "save", "mkt:cms:service:edit");
        assertPermission(MptServicePageController.class, "publish", "mkt:cms:service:publish");
        assertPermission(MptServicePageController.class, "offline", "mkt:cms:service:offline");
        assertPermission(MptServicePageController.class, "cancelSchedule", "mkt:cms:service:publish");
        assertPermission(MptServicePageController.class, "releases", "mkt:cms:service:query");
        assertPermission(MptServicePageController.class, "releaseDetail", "mkt:cms:service:query");
        assertPermission(MptServicePageController.class, "copyToDraft", "mkt:cms:service:edit");
        assertPermission(MptServicePageController.class, "preview", "mkt:cms:service:query");
        assertEquals("mkt:cms:service:query",
                MptServiceMetadataController.class.getMethod("metadata")
                        .getAnnotation(RequiresPermissions.class).value()[0]);
    }

    @Test
    @DisplayName("服务页元数据下发：组件类型、白名单、条件维度与约束")
    void 元数据下发() {
        ServiceMetadataAppService metadataAppService = new ServiceMetadataAppService(new ServiceProperties(), new NativeRouteProperties());
        Map<String, Object> metadata = metadataAppService.metadata();
        assertEquals(1, metadata.get("schemaVersion"));
        assertEquals("SERVICE", metadata.get("pageCode"));
        assertEquals(List.of("SERVICE_GRID", "SERVICE_BANNER", "SERVICE_NOTICE", "SERVICE_ENERGY",
                "SERVICE_AFTER_SALES"), metadata.get("componentTypes"));
        assertEquals(List.of("NATIVE", "H5", "NONE"), metadata.get("targetTypes"));
        assertEquals(List.of("IMMEDIATE", "SCHEDULED"), metadata.get("publishTypes"));
        assertEquals(List.of("RESOURCE_KEY", "IMAGE_URL"), metadata.get("iconKinds"));
        assertEquals(List.of("roadside_assistance"), metadata.get("requiredEntryKeys"));
        assertEquals(12, ((List<?>) metadata.get("allowedEntryKeys")).size());
        List<?> allowedEntryKeys = (List<?>) metadata.get("allowedEntryKeys");
        List<?> allowedTitleKeys = (List<?>) metadata.get("allowedTitleKeys");
        List<?> allowedResourceKeys = (List<?>) metadata.get("allowedResourceKeys");
        // 文本 key 对齐 iOS 本地化 key；entryKey/resourceKey 仍保留稳定入口 key
        org.junit.jupiter.api.Assertions.assertTrue(allowedTitleKeys.contains("pick_up_and_drop_off"));
        org.junit.jupiter.api.Assertions.assertTrue(allowedTitleKeys.contains("pick_up_service"));
        org.junit.jupiter.api.Assertions.assertFalse(allowedTitleKeys.contains("pickup_delivery"));
        org.junit.jupiter.api.Assertions.assertFalse(allowedTitleKeys.contains("pickup_service"));
        org.junit.jupiter.api.Assertions.assertTrue(allowedTitleKeys.contains("service_notice_title"));
        org.junit.jupiter.api.Assertions.assertTrue(allowedTitleKeys.contains("service_notice_body"));
        org.junit.jupiter.api.Assertions.assertTrue(allowedEntryKeys.contains("pickup_delivery"));
        org.junit.jupiter.api.Assertions.assertTrue(allowedEntryKeys.contains("pickup_service"));
        org.junit.jupiter.api.Assertions.assertTrue(allowedResourceKeys.contains("pickup_delivery"));
        org.junit.jupiter.api.Assertions.assertTrue(allowedResourceKeys.contains("pickup_service"));

        assertEquals(List.of("EQ", "NE", "IN", "NOT_IN"), metadata.get("conditionOperators"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> dimensions = (List<Map<String, Object>>) metadata.get("conditionDimensions");
        assertEquals(List.of("APP_VERSION", "CHANNEL", "LOGIN", "OWNER_BOUND", "VEHICLE_MODEL",
                "REGION_CODE", "AB_BUCKET"), dimensions.stream().map(d -> d.get("key")).toList());
        for (Map<String, Object> dimension : dimensions) {
            assertEquals(List.of("key", "label", "type", "operators", "options"),
                    List.copyOf(dimension.keySet()));
            assertEquals(List.of("EQ", "NE", "IN", "NOT_IN"), dimension.get("operators"));
            org.junit.jupiter.api.Assertions.assertTrue(dimension.get("options") instanceof List<?>);
        }
        assertEquals("App 版本", dimension(dimensions, "APP_VERSION").get("label"));
        assertEquals("version", dimension(dimensions, "APP_VERSION").get("type"));
        assertEquals(List.of(), dimension(dimensions, "APP_VERSION").get("options"));
        assertEquals("渠道", dimension(dimensions, "CHANNEL").get("label"));
        assertEquals("enum", dimension(dimensions, "CHANNEL").get("type"));
        assertEquals(List.of(), dimension(dimensions, "CHANNEL").get("options"));
        assertEquals("登录态", dimension(dimensions, "LOGIN").get("label"));
        assertEquals("enum", dimension(dimensions, "LOGIN").get("type"));
        assertEquals(List.of(Map.of("value", "true", "label", "已登录"),
                Map.of("value", "false", "label", "匿名")), dimension(dimensions, "LOGIN").get("options"));
        assertEquals("车主/是否绑定车辆", dimension(dimensions, "OWNER_BOUND").get("label"));
        assertEquals("enum", dimension(dimensions, "OWNER_BOUND").get("type"));
        assertEquals(List.of(Map.of("value", "true", "label", "车主/已绑定"),
                Map.of("value", "false", "label", "非车主/未绑定")),
                dimension(dimensions, "OWNER_BOUND").get("options"));
        assertEquals("车型", dimension(dimensions, "VEHICLE_MODEL").get("label"));
        assertEquals("enum", dimension(dimensions, "VEHICLE_MODEL").get("type"));
        assertEquals(List.of(), dimension(dimensions, "VEHICLE_MODEL").get("options"));
        assertEquals("地域（省级）", dimension(dimensions, "REGION_CODE").get("label"));
        assertEquals("region", dimension(dimensions, "REGION_CODE").get("type"));
        assertEquals(List.of(), dimension(dimensions, "REGION_CODE").get("options"));
        assertEquals("AB 分桶", dimension(dimensions, "AB_BUCKET").get("label"));
        assertEquals("bucket", dimension(dimensions, "AB_BUCKET").get("type"));
        @SuppressWarnings("unchecked")
        List<Map<String, String>> buckets = (List<Map<String, String>>) dimension(dimensions, "AB_BUCKET")
                .get("options");
        assertEquals(100, buckets.size());
        assertEquals(Map.of("value", "0", "label", "桶 0"), buckets.get(0));
        assertEquals(Map.of("value", "99", "label", "桶 99"), buckets.get(99));

        @SuppressWarnings("unchecked")
        Map<String, Object> constraints = (Map<String, Object>) metadata.get("constraints");
        assertEquals(20, constraints.get("maxComponents"));
        assertEquals(200, constraints.get("maxItemsPerComponent"));
        assertEquals(List.of(2, 3, 4), constraints.get("gridColumns"));
        assertEquals(3, constraints.get("bannerIntervalSecondsMin"));
        assertEquals(10, constraints.get("bannerIntervalSecondsMax"));
        assertEquals(5, constraints.get("bannerIntervalSecondsDefault"));
        assertEquals(100, constraints.get("targetingBucketCount"));
        // MKT-CMS-DSN-CR-014 §3：能源组件约束与文案 key 白名单
        Map<String, Object> energyRadius = new LinkedHashMap<>();
        energyRadius.put("min", 100);
        energyRadius.put("max", 50000);
        energyRadius.put("default", 5000);
        assertEquals(energyRadius, constraints.get("energyRadiusMeters"));
        assertEquals(List.of("ALL", "REAL", "SIMULATED"), constraints.get("energySourceScopes"));
        assertEquals(false, constraints.get("energyOnlyAvailableDefault"));
        assertEquals(List.of("service_energy_title"), constraints.get("energyTitleKeys"));
        assertEquals(List.of("NATIVE", "H5", "NONE"), constraints.get("energyTargetTypes"));
        assertEquals(List.of("service_energy_empty", "service_energy_no_available",
                "service_energy_error", "service_energy_simulated", "service_energy_more"),
                metadata.get("energyFixedTextKeys"));
        List<String> allEnergyKeys = new java.util.ArrayList<>();
        allEnergyKeys.addAll((List<String>) constraints.get("energyTitleKeys"));
        allEnergyKeys.addAll((List<String>) metadata.get("energyFixedTextKeys"));
        assertEquals(6, new java.util.LinkedHashSet<>(allEnergyKeys).size());
        assertEquals(6, allEnergyKeys.size());
        // MKT-CMS-DSN-CR-016 §4：售后服务组件约束、目标类型与固定文案 key
        Map<String, Object> afterSalesRadius = new LinkedHashMap<>();
        afterSalesRadius.put("min", 100);
        afterSalesRadius.put("max", 50000);
        afterSalesRadius.put("default", 5000);
        assertEquals(afterSalesRadius, constraints.get("afterSalesRadiusMeters"));
        assertEquals(List.of("NATIVE", "H5", "NONE"), constraints.get("afterSalesTargetTypes"));
        assertEquals(List.of("service_after_sales_title"), constraints.get("afterSalesTitleKeys"));
        assertEquals(List.of("service_after_sales_booking", "service_after_sales_paused",
                "service_after_sales_more", "service_after_sales_empty", "service_after_sales_error",
                "service_after_sales_login_required", "service_after_sales_unbound",
                "service_after_sales_location_unauthorized", "service_after_sales_location_unavailable",
                "service_after_sales_location_last_known"), metadata.get("afterSalesFixedTextKeys"));
        assertEquals(10, new java.util.LinkedHashSet<>(
                (List<String>) metadata.get("afterSalesFixedTextKeys")).size());
        // titleKey 为可配置 key，不属于固定文案 10 key
        org.junit.jupiter.api.Assertions.assertFalse(
                ((List<String>) metadata.get("afterSalesFixedTextKeys")).contains("service_after_sales_title"));
        // 目标白名单继续复用既有字段，不新增重复字段
        org.junit.jupiter.api.Assertions.assertTrue(metadata.containsKey("allowedH5Origins"));
        org.junit.jupiter.api.Assertions.assertTrue(metadata.containsKey("nativeRouteCodes"));
        org.junit.jupiter.api.Assertions.assertTrue(metadata.containsKey("nativeParamKeys"));
        String json = JsonTestSupport.objectMapper().valueToTree(metadata).toString();
        org.junit.jupiter.api.Assertions.assertFalse(json.contains("能源服务"));
        org.junit.jupiter.api.Assertions.assertFalse(json.contains("售后服务"));
    }

    @Test
    @DisplayName("NATIVE 白名单部署配置：元数据返回三个售后 routeCode 与 dealershipCode，保留精确值")
    void 售后NATIVE白名单元数据返回() {
        ServiceProperties properties = new ServiceProperties();
        NativeRouteProperties nativeProperties = new NativeRouteProperties();
        nativeProperties.setRouteCodes(List.of("service.aftersales.store",
                "service.aftersales.storeList", "service.aftersales.booking"));
        nativeProperties.setParamKeys(List.of("dealershipCode"));
        Map<String, Object> metadata = new ServiceMetadataAppService(properties, nativeProperties).metadata();
        assertEquals(List.of("service.aftersales.booking", "service.aftersales.store",
                "service.aftersales.storeList"), metadata.get("nativeRouteCodes"));
        assertEquals(List.of("dealershipCode"), metadata.get("nativeParamKeys"));
        // 只复用既有白名单字段，不新增重复字段
        org.junit.jupiter.api.Assertions.assertFalse(metadata.containsKey("afterSalesNativeRouteCodes"));
        org.junit.jupiter.api.Assertions.assertFalse(metadata.containsKey("afterSalesNativeParamKeys"));
    }

    @Test
    @DisplayName("元数据条件维度 options 由配置生成：regionCodes 与 AB 分桶数量")
    void 条件维度配置化options() {
        ServiceProperties properties = new ServiceProperties();
        properties.setRegionCodes(List.of("110000", "440000", "440000", " "));
        properties.getTargeting().setBucketCount(2);
        Map<String, Object> metadata = new ServiceMetadataAppService(properties, new NativeRouteProperties()).metadata();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> dimensions = (List<Map<String, Object>>) metadata.get("conditionDimensions");
        assertEquals(List.of(Map.of("value", "110000", "label", "110000"),
                Map.of("value", "440000", "label", "440000")),
                dimension(dimensions, "REGION_CODE").get("options"));
        assertEquals(List.of(Map.of("value", "0", "label", "桶 0"),
                Map.of("value", "1", "label", "桶 1")),
                dimension(dimensions, "AB_BUCKET").get("options"));
        @SuppressWarnings("unchecked")
        Map<String, Object> constraints = (Map<String, Object>) metadata.get("constraints");
        assertEquals(2, constraints.get("targetingBucketCount"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> dimension(List<Map<String, Object>> dimensions, String key) {
        return dimensions.stream().filter(d -> key.equals(d.get("key"))).findFirst().orElseThrow();
    }

    private void assertPermission(Class<?> type, String methodName, String expected) throws Exception {
        Method method = null;
        for (Method candidate : type.getDeclaredMethods()) {
            if (candidate.getName().equals(methodName)) {
                method = candidate;
                break;
            }
        }
        assertNotNull(method, "缺少方法: " + methodName);
        RequiresPermissions permission = method.getAnnotation(RequiresPermissions.class);
        assertNotNull(permission, "缺少权限注解: " + methodName);
        assertEquals(expected, permission.value()[0]);
    }

    private static final class MappingJackson2MessageConverter extends MappingJackson2HttpMessageConverter {
        private MappingJackson2MessageConverter() {
            super(JsonTestSupport.objectMapper());
        }
    }
}
