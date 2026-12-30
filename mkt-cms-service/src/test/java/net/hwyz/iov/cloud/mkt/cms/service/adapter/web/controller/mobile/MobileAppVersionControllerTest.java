package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mobile;

import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.AppVersionCheckAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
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

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 移动端 App 版本匿名检查 API 测试（MKT-CMS-DSN-CR-017 §7 / §11）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("移动端 App版本匿名检查 API")
class MobileAppVersionControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-30T10:05:00Z");

    @Mock
    private AppVersionCheckAppService checkAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MobileAppVersionController(checkAppService))
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new MappingJackson2MessageConverter())
                .build();
    }

    @Test
    @DisplayName("检查成功：仅依据 platform/channel/currentVersion，返回更新与策略信息，Cache-Control: no-store 无 ETag")
    void checkSuccessContract() throws Exception {
        when(checkAppService.check("IOS", "APP_STORE", "1.0.0", "100")).thenReturn(result());
        mockMvc.perform(get("/api/mobile/app/version/v1/check")
                        .param("platform", "IOS").param("channel", "APP_STORE")
                        .param("currentVersion", "1.0.0").param("buildNumber", "100")
                        .header("If-None-Match", "\"etag-1\""))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(jsonPath("$.data.platform").value("IOS"))
                .andExpect(jsonPath("$.data.channel").value("APP_STORE"))
                .andExpect(jsonPath("$.data.currentVersion").value("1.0.0"))
                .andExpect(jsonPath("$.data.hasUpdate").value(true))
                .andExpect(jsonPath("$.data.updateType").value("FORCE"))
                .andExpect(jsonPath("$.data.latestVersion.versionId").value("av_1"))
                .andExpect(jsonPath("$.data.latestVersion.versionName").value("1.2.0"))
                .andExpect(jsonPath("$.data.latestVersion.releaseNotes.zh-CN").value("修复已知问题"))
                .andExpect(jsonPath("$.data.minSupportedVersion").value("1.1.0"))
                .andExpect(jsonPath("$.data.policyEnabled").value(true))
                .andExpect(jsonPath("$.data.checkedAt").exists());
        verify(checkAppService).check("IOS", "APP_STORE", "1.0.0", "100");
    }

    @Test
    @DisplayName("缺少必填参数映射 105031+400 且 no-store，不返回伪成功")
    void missingParam() throws Exception {
        mockMvc.perform(get("/api/mobile/app/version/v1/check")
                        .param("platform", "IOS").param("channel", "APP_STORE"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value("105031"));
    }

    @Test
    @DisplayName("参数非法业务异常映射 105031+400 且 no-store")
    void invalidArgument() throws Exception {
        when(checkAppService.check("IOS", "APP_STORE", "1.0", null))
                .thenThrow(new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                        "currentVersion 非法"));
        mockMvc.perform(get("/api/mobile/app/version/v1/check")
                        .param("platform", "IOS").param("channel", "APP_STORE")
                        .param("currentVersion", "1.0"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(jsonPath("$.code").value("105031"));
    }

    private Map<String, Object> result() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("platform", "IOS");
        result.put("channel", "APP_STORE");
        result.put("currentVersion", "1.0.0");
        result.put("hasUpdate", true);
        result.put("updateType", "FORCE");
        Map<String, Object> latest = new LinkedHashMap<>();
        latest.put("versionId", "av_1");
        latest.put("versionName", "1.2.0");
        latest.put("buildNumber", "120");
        latest.put("releaseNotes", Map.of("zh-CN", "修复已知问题"));
        latest.put("storeUrl", "https://apps.apple.com/app/id123");
        latest.put("publishedAt", NOW);
        result.put("latestVersion", latest);
        result.put("minSupportedVersion", "1.1.0");
        result.put("policyEnabled", true);
        result.put("checkedAt", NOW);
        return result;
    }

    private static final class MappingJackson2MessageConverter extends MappingJackson2HttpMessageConverter {
        private MappingJackson2MessageConverter() {
            super(JsonTestSupport.objectMapper());
        }
    }
}
