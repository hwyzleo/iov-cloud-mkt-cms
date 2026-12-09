package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mobile;

import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.handler.AgreementExceptionHandler;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ActivityView;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityAppService;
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

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 活动手机只读契约测试（MKT-CMS-DSN-CR-008 / AT-038）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("活动手机只读契约")
class MobileActivityControllerTest {

    private static final Instant START = Instant.parse("2026-12-09T10:00:00Z");

    @Mock
    private ActivityAppService activityAppService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MobileActivityController(activityAppService))
                .setControllerAdvice(new AgreementExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter())
                .build();
    }

    @Test
    @DisplayName("详情返回当前发布修订、正文与互动计数，并设置 no-cache 且无 ETag")
    void detailContract() throws Exception {
        when(activityAppService.mobileDetail("act_1")).thenReturn(view(null, null, true));
        String etag = mockMvc.perform(get("/api/mobile/activity/v1/activities/act_1"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(jsonPath("$.data.activityId").value("act_1"))
                .andExpect(jsonPath("$.data.phase").value("ONGOING"))
                .andExpect(jsonPath("$.data.published.body").value("<p>正文</p>"))
                .andExpect(jsonPath("$.data.interactionsUnavailable").value(true))
                .andExpect(jsonPath("$.data.likeCount").value(org.hamcrest.Matchers.nullValue()))
                .andReturn().getResponse().getHeader("ETag");
        assertNull(etag);
    }

    @Test
    @DisplayName("未发布/已下线详情返回 105019 + 404")
    void notFoundContract() throws Exception {
        when(activityAppService.mobileDetail("act_404"))
                .thenThrow(new ActivityException(ActivityErrorCode.ACTIVITY_NOT_FOUND, "活动未发布"));
        mockMvc.perform(get("/api/mobile/activity/v1/activities/act_404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("105019"));
    }

    private ActivityView view(Long likeCount, Long commentCount, boolean unavailable) {
        ActivityRevision revision = ActivityRevision.builder()
                .revisionId("actr_1")
                .activityId("act_1")
                .revisionNo(1)
                .title("冬季车主开放日")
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
                .lockVersion(1)
                .phase(ActivityPhase.ONGOING)
                .likeCount(likeCount)
                .commentCount(commentCount)
                .interactionsUnavailable(unavailable)
                .build();
    }
}
