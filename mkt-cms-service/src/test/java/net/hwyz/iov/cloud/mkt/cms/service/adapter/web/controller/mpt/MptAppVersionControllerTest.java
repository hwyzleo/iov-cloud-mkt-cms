package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import net.hwyz.iov.cloud.framework.security.annotation.RequiresPermissions;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionActionCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionCreateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionPolicySaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionUpdateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.AppVersionAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionObjectType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionUpdateType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationLog;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionSearchCriteria;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MPT App 版本管理 API 契约、权限注解与错误语义测试（MKT-CMS-DSN-CR-017 §6 / §11）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("MPT App版本管理 API 契约与权限")
class MptAppVersionControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");

    @Mock
    private AppVersionAppService appService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MptAppVersionController(appService))
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new MappingJackson2MessageConverter())
                .build();
    }

    @Test
    @DisplayName("元数据下发平台/渠道、枚举、版本号格式、语言白名单与上限")
    void metadataContract() throws Exception {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("platforms", List.of("IOS"));
        metadata.put("channels", List.of(Map.of("platform", "IOS", "code", "APP_STORE",
                "label", "App Store")));
        metadata.put("updateTypes", List.of("OPTIONAL", "FORCE"));
        metadata.put("statuses", List.of("DRAFT", "PUBLISHED", "DISABLED"));
        metadata.put("versionNamePattern", "pattern");
        metadata.put("releaseNotesLocales", List.of("zh-CN"));
        metadata.put("storeUrlAllowedHosts", List.of("apps.apple.com", "itunes.apple.com"));
        metadata.put("limits", Map.of("releaseNotesMaxLength", 2000, "buildNumberMaxLength", 64,
                "extMaxBytes", 4096));
        when(appService.metadata()).thenReturn(metadata);
        mockMvc.perform(get("/api/mpt/app-version/v1/app-version-metadata"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.platforms[0]").value("IOS"))
                .andExpect(jsonPath("$.data.channels[0].code").value("APP_STORE"))
                .andExpect(jsonPath("$.data.channels[0].label").value("App Store"))
                .andExpect(jsonPath("$.data.limits.releaseNotesMaxLength").value(2000));
    }

    @Test
    @DisplayName("版本列表：分页参数透传与列表不含更新说明/商店地址/扩展大字段")
    void listContract() throws Exception {
        when(appService.search(any())).thenReturn(List.of(version()));
        mockMvc.perform(get("/api/mpt/app-version/v1/app-versions")
                        .param("platform", "IOS").param("channel", "APP_STORE")
                        .param("status", "PUBLISHED").param("keyword", "1.0")
                        .param("pageNum", "2").param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].versionId").value("av_1"))
                .andExpect(jsonPath("$.data.items[0].versionName").value("1.0.0"))
                .andExpect(jsonPath("$.data.items[0].status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.items[0].releaseNotes").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].storeUrl").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].ext").doesNotExist());
        ArgumentCaptor<AppVersionSearchCriteria> captor = ArgumentCaptor.forClass(AppVersionSearchCriteria.class);
        verify(appService).search(captor.capture());
        assertEquals("1.0", captor.getValue().getKeyword());
        assertEquals("PUBLISHED", captor.getValue().getStatus());
    }

    @Test
    @DisplayName("列表分页参数非法与非白名单参数映射 105031")
    void listValidation() throws Exception {
        mockMvc.perform(get("/api/mpt/app-version/v1/app-versions").param("pageNum", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("105031"));
        mockMvc.perform(get("/api/mpt/app-version/v1/app-versions").param("pageSize", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("105031"));
        when(appService.search(any())).thenThrow(new AppVersionException(
                AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT, "platform 不支持"));
        mockMvc.perform(get("/api/mpt/app-version/v1/app-versions").param("platform", "ANDROID"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("105031"));
    }

    @Test
    @DisplayName("版本详情返回完整字段；不存在 105032+404 且 no-store")
    void detailContract() throws Exception {
        when(appService.detail("av_1")).thenReturn(version());
        mockMvc.perform(get("/api/mpt/app-version/v1/app-versions/av_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.releaseNotes.zh-CN").value("修复已知问题"))
                .andExpect(jsonPath("$.data.storeUrl").value("https://apps.apple.com/app/id123"))
                .andExpect(jsonPath("$.data.lockVersion").value(3));

        when(appService.detail("av_missing")).thenThrow(new AppVersionException(
                AppVersionErrorCode.APP_VERSION_NOT_FOUND, "App版本不存在"));
        mockMvc.perform(get("/api/mpt/app-version/v1/app-versions/av_missing"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value("105032"));
    }

    @Test
    @DisplayName("新增/编辑/确认渠道/发布/停用请求映射与动作参数")
    void writeContracts() throws Exception {
        when(appService.create(any())).thenReturn(version());
        mockMvc.perform(post("/api/mpt/app-version/v1/app-versions")
                        .contentType("application/json")
                        .content("{\"platform\":\"IOS\",\"channel\":\"APP_STORE\","
                                + "\"versionName\":\"1.0.0\",\"buildNumber\":\"100\","
                                + "\"updateType\":\"OPTIONAL\",\"releaseNotes\":{\"zh-CN\":\"说明\"},"
                                + "\"storeUrl\":\"https://apps.apple.com/app/id1\","
                                + "\"ext\":{\"k\":\"v\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.versionId").value("av_1"));
        ArgumentCaptor<AppVersionCreateCmd> createCaptor = ArgumentCaptor.forClass(AppVersionCreateCmd.class);
        verify(appService).create(createCaptor.capture());
        assertEquals("IOS", createCaptor.getValue().getPlatform());
        assertEquals("zh-CN", createCaptor.getValue().getReleaseNotes().keySet().iterator().next());

        when(appService.update(eq("av_1"), any())).thenReturn(version());
        mockMvc.perform(put("/api/mpt/app-version/v1/app-versions/av_1")
                        .contentType("application/json")
                        .content("{\"lockVersion\":3,\"buildNumber\":\"101\","
                                + "\"updateType\":\"FORCE\",\"releaseNotes\":{\"zh-CN\":\"更新\"},"
                                + "\"storeUrl\":\"https://apps.apple.com/app/id1\","
                                + "\"platform\":\"IOS\",\"channel\":\"APP_STORE\",\"versionName\":\"1.0.0\"}"))
                .andExpect(status().isOk());
        ArgumentCaptor<AppVersionUpdateCmd> updateCaptor = ArgumentCaptor.forClass(AppVersionUpdateCmd.class);
        verify(appService).update(eq("av_1"), updateCaptor.capture());
        assertEquals(3, updateCaptor.getValue().getLockVersion());

        when(appService.confirmChannel(eq("av_1"), any())).thenReturn(version());
        mockMvc.perform(post("/api/mpt/app-version/v1/app-versions/av_1/action/confirm-channel")
                        .contentType("application/json").content("{\"lockVersion\":3}"))
                .andExpect(status().isOk());
        when(appService.publish(eq("av_1"), any())).thenReturn(version());
        mockMvc.perform(post("/api/mpt/app-version/v1/app-versions/av_1/action/publish")
                        .contentType("application/json").content("{\"lockVersion\":3}"))
                .andExpect(status().isOk());
        when(appService.disable(eq("av_1"), any())).thenReturn(version());
        mockMvc.perform(post("/api/mpt/app-version/v1/app-versions/av_1/action/disable")
                        .contentType("application/json").content("{\"lockVersion\":3}"))
                .andExpect(status().isOk());
        ArgumentCaptor<AppVersionActionCmd> actionCaptor = ArgumentCaptor.forClass(AppVersionActionCmd.class);
        verify(appService).disable(eq("av_1"), actionCaptor.capture());
        assertEquals(3, actionCaptor.getValue().getLockVersion());
    }

    @Test
    @DisplayName("请求体畸形/解析失败按路径映射 105031 而非协议子域错误码")
    void malformedBodyMaps105031() throws Exception {
        mockMvc.perform(post("/api/mpt/app-version/v1/app-versions")
                        .contentType("application/json")
                        .content("{\"releaseNotes\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("105031"));
    }

    @Test
    @DisplayName("策略读取：无记录返回默认空策略 200；有记录返回完整策略")
    void policyContract() throws Exception {
        when(appService.getPolicy("IOS", "APP_STORE")).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/mpt/app-version/v1/policies/IOS/APP_STORE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.platform").value("IOS"))
                .andExpect(jsonPath("$.data.channel").value("APP_STORE"))
                .andExpect(jsonPath("$.data.policyId").doesNotExist())
                .andExpect(jsonPath("$.data.exists").value(false))
                .andExpect(jsonPath("$.data.enabled").value(false))
                .andExpect(jsonPath("$.data.lockVersion").value(0));

        AppVersionPolicy policy = AppVersionPolicy.builder()
                .policyId("ap_1").platform("IOS").channel("APP_STORE")
                .minSupportedVersion("1.1.0").enabled(true).lockVersion(2)
                .createBy("tester").createTime(NOW).modifyBy("tester").modifyTime(NOW).build();
        when(appService.getPolicy("IOS", "APP_STORE")).thenReturn(Optional.of(policy));
        mockMvc.perform(get("/api/mpt/app-version/v1/policies/IOS/APP_STORE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.policyId").value("ap_1"))
                .andExpect(jsonPath("$.data.minSupportedVersion").value("1.1.0"))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.exists").value(true));
    }

    @Test
    @DisplayName("策略保存：透传 lockVersion/enabled/minSupportedVersion；启用前提失败 105033+409")
    void savePolicyContract() throws Exception {
        AppVersionPolicy policy = AppVersionPolicy.builder()
                .policyId("ap_1").platform("IOS").channel("APP_STORE")
                .minSupportedVersion("1.1.0").enabled(true).lockVersion(1).build();
        when(appService.savePolicy(eq("IOS"), eq("APP_STORE"), any())).thenReturn(policy);
        mockMvc.perform(put("/api/mpt/app-version/v1/policies/IOS/APP_STORE")
                        .contentType("application/json")
                        .content("{\"minSupportedVersion\":\"1.1.0\",\"enabled\":true,"
                                + "\"lockVersion\":0,\"ext\":{\"k\":1}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.policyId").value("ap_1"))
                .andExpect(jsonPath("$.data.exists").value(true));
        ArgumentCaptor<AppVersionPolicySaveCmd> captor = ArgumentCaptor.forClass(AppVersionPolicySaveCmd.class);
        verify(appService).savePolicy(eq("IOS"), eq("APP_STORE"), captor.capture());
        assertEquals(Boolean.TRUE, captor.getValue().getEnabled());
        assertEquals(0, captor.getValue().getLockVersion());
        assertEquals("1.1.0", captor.getValue().getMinSupportedVersion());

        when(appService.savePolicy(eq("IOS"), eq("APP_STORE"), any())).thenThrow(
                new AppVersionException(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED, "未确认"));
        mockMvc.perform(put("/api/mpt/app-version/v1/policies/IOS/APP_STORE")
                        .contentType("application/json")
                        .content("{\"minSupportedVersion\":\"1.1.0\",\"enabled\":true,\"lockVersion\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("105033"));
    }

    @Test
    @DisplayName("操作记录：过滤与快照对象返回；非法 objectType/action 105031")
    void operationLogsContract() throws Exception {
        AppVersionOperationLog log = AppVersionOperationLog.builder()
                .logId("alog_1").objectType(AppVersionObjectType.APP_VERSION).objectId("av_1")
                .action(AppVersionAction.PUBLISH).operator("tester").operatedAt(NOW)
                .beforeStatus("DRAFT").afterStatus("PUBLISHED")
                .beforeSnapshot("{\"status\":\"DRAFT\"}")
                .afterSnapshot("{\"status\":\"PUBLISHED\"}").traceId("trace-1").build();
        when(appService.operationLogs(any())).thenReturn(List.of(log));
        mockMvc.perform(get("/api/mpt/app-version/v1/operation-logs")
                        .param("objectType", "APP_VERSION").param("objectId", "av_1")
                        .param("action", "PUBLISH").param("operator", "tester")
                        .param("startTime", "2026-12-30T00:00:00Z")
                        .param("endTime", "2026-12-30T23:59:59Z")
                        .param("pageNum", "1").param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].logId").value("alog_1"))
                .andExpect(jsonPath("$.data.items[0].objectType").value("APP_VERSION"))
                .andExpect(jsonPath("$.data.items[0].action").value("PUBLISH"))
                .andExpect(jsonPath("$.data.items[0].beforeSnapshot.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.items[0].afterSnapshot.status").value("PUBLISHED"));

        mockMvc.perform(get("/api/mpt/app-version/v1/operation-logs")
                        .param("objectType", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("105031"));
        mockMvc.perform(get("/api/mpt/app-version/v1/operation-logs")
                        .param("action", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("105031"));
    }

    @Test
    @DisplayName("权限注解覆盖 7 个权限码：list/query/add/edit/publish/disable/history")
    void permissionAnnotations() throws Exception {
        assertPermission("metadata", "mkt:cms:appVersion:list");
        assertPermission("list", "mkt:cms:appVersion:list");
        assertPermission("detail", "mkt:cms:appVersion:query");
        assertPermission("create", "mkt:cms:appVersion:add");
        assertPermission("update", "mkt:cms:appVersion:edit");
        assertPermission("confirmChannel", "mkt:cms:appVersion:edit");
        assertPermission("publish", "mkt:cms:appVersion:publish");
        assertPermission("disable", "mkt:cms:appVersion:disable");
        assertPermission("policy", "mkt:cms:appVersion:query");
        assertPermission("savePolicy", "mkt:cms:appVersion:edit");
        assertPermission("operationLogs", "mkt:cms:appVersion:history");

        int annotatedMethods = 0;
        for (Method method : MptAppVersionController.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(RequiresPermissions.class)) {
                annotatedMethods++;
            }
        }
        assertEquals(11, annotatedMethods);
    }

    private void assertPermission(String methodName, String expected) throws Exception {
        Method method = java.util.Arrays.stream(MptAppVersionController.class.getDeclaredMethods())
                .filter(item -> item.getName().equals(methodName))
                .findFirst().orElse(null);
        assertNotNull(method, "缺少方法: " + methodName);
        RequiresPermissions permission = method.getAnnotation(RequiresPermissions.class);
        assertNotNull(permission, "缺少权限注解: " + methodName);
        assertEquals(expected, permission.value()[0]);
    }

    private AppVersion version() {
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("zh-CN", "修复已知问题");
        Map<String, Object> ext = new LinkedHashMap<>();
        ext.put("k", "v");
        return AppVersion.builder()
                .versionId("av_1").platform("IOS").channel("APP_STORE")
                .versionName("1.0.0").buildNumber("100").releaseNotes(notes)
                .storeUrl("https://apps.apple.com/app/id123")
                .updateType(AppVersionUpdateType.OPTIONAL).channelConfirmed(true)
                .channelConfirmedBy("tester").channelConfirmedAt(NOW)
                .status(AppVersionStatus.PUBLISHED).publishedBy("tester").publishedAt(NOW)
                .ext(ext).lockVersion(3).createBy("tester").createTime(NOW)
                .modifyBy("tester").modifyTime(NOW).build();
    }

    private static final class MappingJackson2MessageConverter extends MappingJackson2HttpMessageConverter {
        private MappingJackson2MessageConverter() {
            super(JsonTestSupport.objectMapper());
        }
    }
}
