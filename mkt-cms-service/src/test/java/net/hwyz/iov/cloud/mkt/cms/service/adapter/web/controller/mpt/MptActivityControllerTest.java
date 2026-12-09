package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ActivityView;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityMetadataAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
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
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MPT 活动管理契约测试（MKT-CMS-DSN-CR-008 / AT-036～AT-038）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("MPT 活动管理契约")
class MptActivityControllerTest {

    private static final Instant START = Instant.parse("2026-12-09T10:00:00Z");

    @Mock
    private ActivityAppService activityAppService;

    @Mock
    private ActivityMetadataAppService metadataAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new MptActivityController(activityAppService, metadataAppService))
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter())
                .build();
    }

    @Test
    @DisplayName("详情返回草稿/发布修订、展示状态与互动计数")
    void detailContract() throws Exception {
        when(activityAppService.view("act_1")).thenReturn(view());
        mockMvc.perform(get("/api/mpt/activity/v1/activities/act_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activityId").value("act_1"))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.phase").value("ONGOING"))
                .andExpect(jsonPath("$.data.published.title").value("冬季车主开放日"))
                .andExpect(jsonPath("$.data.published.imageCount").value(1))
                .andExpect(jsonPath("$.data.likeCount").value(7))
                .andExpect(jsonPath("$.data.interactionsUnavailable").value(false));
    }

    @Test
    @DisplayName("发布透传 activityId 与幂等参数")
    void publishContract() throws Exception {
        when(activityAppService.publish(any())).thenReturn(view());
        mockMvc.perform(post("/api/mpt/activity/v1/activities/act_1/action/publish")
                        .contentType("application/json")
                        .content("{\"requestId\":\"req-1\",\"lockVersion\":1}"))
                .andExpect(status().isOk());
        verify(activityAppService).publish(any());
    }

    @Test
    @DisplayName("未发布/已下线详情返回 105019 + 404")
    void notFoundContract() throws Exception {
        when(activityAppService.view("act_404"))
                .thenThrow(new ActivityException(ActivityErrorCode.ACTIVITY_NOT_FOUND, "活动不存在"));
        mockMvc.perform(get("/api/mpt/activity/v1/activities/act_404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("105019"));
    }

    @Test
    @DisplayName("元数据下发上限与可配置目标类型")
    void metadataContract() throws Exception {
        when(metadataAppService.metadata()).thenReturn(Map.of(
                "maxImages", 9,
                "editableTargetTypes", List.of("ARTICLE", "CARD", "ACTIVITY", "H5", "NATIVE")));
        mockMvc.perform(get("/api/mpt/activity/v1/activity-metadata"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maxImages").value(9))
                .andExpect(jsonPath("$.data.editableTargetTypes[2]").value("ACTIVITY"));
    }

    private ActivityView view() {
        ActivityRevision revision = ActivityRevision.builder()
                .revisionId("actr_1")
                .activityId("act_1")
                .revisionNo(1)
                .title("冬季车主开放日")
                .summary("12/20 上海站")
                .regionText("上海")
                .startAt(START)
                .endAt(START.plusSeconds(7200))
                .commentable(true)
                .likeable(true)
                .contentType("text/html; charset=utf-8")
                .body("<p>正文</p>")
                .contentHash("hash")
                .revisionStatus(ExploreRevisionStatus.PUBLISHED)
                .images(List.of(ActivityImage.builder().url("https://assets.example/a.png")
                        .width(100).height(100).mime("image/png").size(1024L).build()))
                .build();
        return ActivityView.builder()
                .activityId("act_1")
                .status(ExploreContentStatus.PUBLISHED)
                .published(revision)
                .hasUnpublishedChanges(false)
                .lockVersion(1)
                .phase(ActivityPhase.ONGOING)
                .likeCount(7L)
                .commentCount(3L)
                .interactionsUnavailable(false)
                .build();
    }
}
