package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityAppService;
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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 活动互动目标服务接口契约测试（MKT-CMS-DSN-CR-008 / AT-039）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("活动互动目标服务接口契约")
class ServiceActivityInteractionControllerTest {

    private static final Instant START = Instant.parse("2026-12-09T10:00:00Z");

    @Mock
    private ActivityAppService activityAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ServiceActivityInteractionController(activityAppService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter())
                .build();
    }

    @Test
    @DisplayName("已发布活动返回可互动状态，不带 ApiResponse 信封")
    void publishedTarget() throws Exception {
        when(activityAppService.targetStatus("act_1")).thenReturn(
                ActivityAppService.ActivityTargetStatus.builder()
                        .activityId("act_1").exists(true).interactable(true)
                        .commentable(true).likeable(true).status("PUBLISHED")
                        .startAt(START).endAt(START.plusSeconds(7200)).build());
        mockMvc.perform(get("/api/service/content/v1/activity-interaction-targets/act_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activityId").value("act_1"))
                .andExpect(jsonPath("$.exists").value(true))
                .andExpect(jsonPath("$.interactable").value(true))
                .andExpect(jsonPath("$.commentable").value(true))
                .andExpect(jsonPath("$.likeable").value(true))
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    @DisplayName("不存在活动返回 exists=false 且 HTTP 200（由调用方映射 104030）")
    void missingTarget() throws Exception {
        when(activityAppService.targetStatus("act_missing"))
                .thenReturn(ActivityAppService.ActivityTargetStatus.notFound("act_missing"));
        mockMvc.perform(get("/api/service/content/v1/activity-interaction-targets/act_missing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(false))
                .andExpect(jsonPath("$.interactable").value(false));
    }
}
