package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ActivityPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ActivityView;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.Activity;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.SanitizedHtml;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ActivityInteractionGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreHtmlSanitizer;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreMediaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 活动草稿、发布/下线、展示状态与互动计数降级测试（MKT-CMS-DSN-CR-008 / AT-036～AT-038）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("活动内容应用服务")
class ActivityAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");

    private static final String ACTIVITY_ID = "act_01";

    private static final String OPERATOR = "tester";

    private static final String BODY = "<p>活动正文</p>";

    @Mock
    private ActivityRepository activityRepository;

    @Mock
    private ActivityOperationRepository operationRepository;

    @Mock
    private ActivityPublishTxService publishTxService;

    @Mock
    private ExploreHtmlSanitizer htmlSanitizer;

    @Mock
    private ActivityInteractionGateway interactionGateway;

    private final ExploreMediaValidator mediaValidator = new ExploreMediaValidator(
            Set.of("assets.example"), Set.of("https://h5.example"), Set.of("articleDetail"), Set.of("id"));

    private ActivityAppService service;

    @BeforeEach
    void setUp() {
        when(htmlSanitizer.sanitize(anyString())).thenReturn(SanitizedHtml.builder()
                .body(BODY).sanitizerVersion("explore-html-allowlist-v1").adjusted(false).build());
        when(interactionGateway.counts(any())).thenReturn(ActivityInteractionCountsResult.available(Map.of()));
        service = new ActivityAppService(activityRepository, operationRepository, publishTxService,
                htmlSanitizer, mediaValidator, interactionGateway, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("AT-036：新建活动生成初始草稿、封面取首图并写操作留痕")
    void createDraft() {
        when(activityRepository.find(anyString())).thenAnswer(invocation -> Optional.of(
                Activity.builder()
                        .activityId(invocation.getArgument(0))
                        .draftRevisionId("actr_01")
                        .lockVersion(0)
                        .build()));
        when(activityRepository.findRevisions(any())).thenReturn(Map.of("actr_01", revision(
                ExploreRevisionStatus.DRAFT, NOW.plusSeconds(3600), NOW.plusSeconds(7200))
                .toBuilder().revisionId("actr_01").revisionNo(1).build()));

        when(activityRepository.findImages(any())).thenReturn(Map.of("actr_01", List.of(
                ActivityImage.builder().url("https://assets.example/a.png").width(100).height(100)
                        .mime("image/png").size(1024L).build(),
                ActivityImage.builder().url("https://assets.example/b.png").width(100).height(100)
                        .mime("image/png").size(2048L).build())));

        ActivityView view = service.create(cmd());

        assertEquals("actr_01", view.getDraft().getRevisionId());
        assertNull(view.getPublished());
        assertEquals("UNPUBLISHED", view.getPublishState());
        assertTrue(view.isHasUnpublishedChanges());
        assertEquals(2, view.getDraft().getImages().size());
        assertEquals("https://assets.example/a.png", view.getDraft().cover().getUrl());
        verify(activityRepository).insert(any(Activity.class));
        verify(activityRepository).insertRevision(any(ActivityRevision.class));
        verify(activityRepository).replaceImages(anyString(), any(), anyString(), any());
        verify(operationRepository).insert(any());
    }

    @Test
    @DisplayName("AT-036：标题/地区/时间/图集与正文校验返回 105018")
    void validateFields() {
        ActivityCmd cmd = cmd();
        cmd.setTitle(" ");
        assertCode(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT, () -> service.create(cmd));

        ActivityCmd regionMissing = cmd();
        regionMissing.setRegionText("");
        assertCode(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT, () -> service.create(regionMissing));

        ActivityCmd badRange = cmd();
        badRange.setEndAt(badRange.getStartAt());
        assertCode(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT, () -> service.create(badRange));

        ActivityCmd tooMany = cmd();
        tooMany.setImages(List.of(image(), image(), image(), image(), image(), image(), image(), image(),
                image(), image()));
        assertCode(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT, () -> service.create(tooMany));

        ActivityCmd noImage = cmd();
        noImage.setImages(List.of());
        assertCode(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT, () -> service.create(noImage));
        verify(activityRepository, never()).insert(any(Activity.class));
    }

    @Test
    @DisplayName("AT-037：保存草稿乐观锁冲突返回 105020")
    void updateLockConflict() {
        when(activityRepository.findForUpdate(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).lockVersion(3).draftRevisionId("actr_01").build()));
        ActivityCmd cmd = cmd();
        cmd.setActivityId(ACTIVITY_ID);
        cmd.setLockVersion(2);
        assertCode(ActivityErrorCode.ACTIVITY_VERSION_CONFLICT, () -> service.update(cmd));
    }

    @Test
    @DisplayName("AT-037：首次发布触发事务服务，重复 requestId 幂等返回")
    void publishAndIdempotency() {
        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).lockVersion(1).draftRevisionId("actr_01").build()));
        when(activityRepository.findRevisions(any())).thenReturn(Map.of("actr_01", revision(
                ExploreRevisionStatus.DRAFT, NOW, NOW.plusSeconds(3600))));
        ActivityView published = service.publish(publishCmd());
        assertTrue(published.isHasUnpublishedChanges());
        org.mockito.ArgumentCaptor<String> hashCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(publishTxService).publish(any(), hashCaptor.capture());

        // 同一 requestId 重放：requestHash 与实际发布命令一致时返回当前视图
        ActivityRevision existing = revision(ExploreRevisionStatus.PUBLISHED, NOW, NOW.plusSeconds(3600))
                .toBuilder().revisionId("actr_01").revisionNo(1).activityId(ACTIVITY_ID)
                .requestId("req-1").requestHash(hashCaptor.getValue()).build();
        when(activityRepository.findByRequestId("req-1")).thenReturn(Optional.of(existing));
        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("actr_01").lockVersion(2).build()));
        when(activityRepository.findRevisions(any())).thenReturn(Map.of("actr_01", existing));
        service.publish(publishCmd());
    }

    @Test
    @DisplayName("AT-037：发布前提变化与异命令幂等分别返回 105021 / 105022")
    void publishConflicts() {
        ActivityRevision existing = revision(ExploreRevisionStatus.PUBLISHED, NOW, NOW.plusSeconds(3600))
                .toBuilder().activityId(ACTIVITY_ID).requestId("req-1").requestHash("other").build();
        when(activityRepository.findByRequestId("req-1")).thenReturn(Optional.of(existing));
        assertCode(ActivityErrorCode.ACTIVITY_IDEMPOTENCY_CONFLICT, () -> service.publish(publishCmd()));

        when(activityRepository.findByRequestId("req-1")).thenReturn(Optional.empty());
        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).lockVersion(1).draftRevisionId("actr_01").build()));
        org.mockito.Mockito.doThrow(new ActivityException(ActivityErrorCode.ACTIVITY_PUBLISH_CONFLICT))
                .when(publishTxService).publish(any(), anyString());
        assertCode(ActivityErrorCode.ACTIVITY_PUBLISH_CONFLICT, () -> service.publish(publishCmd()));
    }

    @Test
    @DisplayName("AT-037：未发布活动不允许下线（105023），已下线幂等")
    void offlineRules() {
        when(activityRepository.findForUpdate(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).lockVersion(0).draftRevisionId("actr_01").build()));
        assertCode(ActivityErrorCode.ACTIVITY_STATE_CONFLICT, () -> service.offline(ACTIVITY_ID, 0, OPERATOR));

        when(activityRepository.findForUpdate(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).status(ExploreContentStatus.OFFLINE)
                .currentRevisionId("actr_02").lockVersion(3).build()));
        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).status(ExploreContentStatus.OFFLINE)
                .currentRevisionId("actr_02").lockVersion(3).build()));
        when(activityRepository.findRevisions(any())).thenReturn(Map.of("actr_02", revision(
                ExploreRevisionStatus.PUBLISHED, NOW, NOW.plusSeconds(3600))));
        ActivityView view = service.offline(ACTIVITY_ID, 3, OPERATOR);
        assertEquals(ExploreContentStatus.OFFLINE, view.getStatus());
        assertEquals("OFFLINE", view.getPublishState());
    }

    @Test
    @DisplayName("AT-037：发布状态以当前发布指针为准（未发布/已发布/已下线）")
    void publishStateDerivation() {
        ActivityRevision published = revision(ExploreRevisionStatus.PUBLISHED, NOW, NOW.plusSeconds(3600));
        when(activityRepository.findRevisions(any())).thenReturn(Map.of("actr_02", published));

        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).lockVersion(0).draftRevisionId("actr_01").build()));
        assertEquals("UNPUBLISHED", service.view(ACTIVITY_ID).getPublishState());

        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("actr_02").lockVersion(2).build()));
        assertEquals("PUBLISHED", service.view(ACTIVITY_ID).getPublishState());

        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).status(ExploreContentStatus.OFFLINE)
                .currentRevisionId("actr_02").lockVersion(3).build()));
        assertEquals("OFFLINE", service.view(ACTIVITY_ID).getPublishState());
    }

    @Test
    @DisplayName("AT-038：手机详情对已结束活动可读，未发布/已下线返回 105019")
    void mobileDetailVisibility() {
        ActivityRevision ended = revision(ExploreRevisionStatus.PUBLISHED, NOW.minusSeconds(7200),
                NOW.minusSeconds(3600));
        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("actr_02").build()));
        when(activityRepository.findRevisions(any())).thenReturn(Map.of("actr_02", ended));
        ActivityView view = service.mobileDetail(ACTIVITY_ID);
        assertEquals("ENDED", view.getPhase().name());

        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).status(ExploreContentStatus.OFFLINE)
                .currentRevisionId("actr_02").build()));
        assertCode(ActivityErrorCode.ACTIVITY_NOT_FOUND, () -> service.mobileDetail(ACTIVITY_ID));
    }

    @Test
    @DisplayName("AT-038：互动计数不可用时置 null 并标记，可用时缺失补 0")
    void interactionCountsDegrade() {
        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("actr_02").build()));
        when(activityRepository.findRevisions(any())).thenReturn(Map.of("actr_02", revision(
                ExploreRevisionStatus.PUBLISHED, NOW, NOW.plusSeconds(3600))));
        when(interactionGateway.counts(any())).thenReturn(ActivityInteractionCountsResult.unavailable());
        ActivityView degraded = service.mobileDetail(ACTIVITY_ID);
        assertNull(degraded.getLikeCount());
        assertNull(degraded.getCommentCount());
        assertTrue(degraded.isInteractionsUnavailable());

        when(interactionGateway.counts(any())).thenReturn(ActivityInteractionCountsResult.available(
                Map.of(ACTIVITY_ID, new ActivityInteractionCounts(ACTIVITY_ID, 5, 3))));
        ActivityView ok = service.mobileDetail(ACTIVITY_ID);
        assertEquals(5L, ok.getLikeCount());
        assertEquals(3L, ok.getCommentCount());
        assertFalse(ok.isInteractionsUnavailable());
    }

    @Test
    @DisplayName("AT-039：互动目标状态仅取决于已发布+未下线+开关，与时间窗无关")
    void targetStatusIgnoresTimeWindow() {
        ActivityRevision future = revision(ExploreRevisionStatus.PUBLISHED, NOW.plusSeconds(3600),
                NOW.plusSeconds(7200)).toBuilder().commentable(false).likeable(true).build();
        when(activityRepository.find(ACTIVITY_ID)).thenReturn(Optional.of(Activity.builder()
                .activityId(ACTIVITY_ID).status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("actr_02").build()));
        when(activityRepository.findRevision("actr_02")).thenReturn(Optional.of(future));
        ActivityAppService.ActivityTargetStatus status = service.targetStatus(ACTIVITY_ID);
        assertTrue(status.isExists());
        assertTrue(status.isInteractable());
        assertFalse(status.isCommentable());
        assertTrue(status.isLikeable());

        when(activityRepository.find("act_missing")).thenReturn(Optional.empty());
        ActivityAppService.ActivityTargetStatus missing = service.targetStatus("act_missing");
        assertFalse(missing.isExists());
        assertFalse(missing.isInteractable());
    }

    private void assertCode(ActivityErrorCode expected, Runnable action) {
        ActivityException exception = assertThrows(ActivityException.class, action::run);
        assertEquals(expected.getCode(), exception.getErrorCode().getCode());
    }

    private ActivityCmd cmd() {
        return ActivityCmd.builder()
                .title("冬季车主开放日")
                .summary("12/20 上海站")
                .regionText("上海")
                .startAt(NOW.plusSeconds(3600))
                .endAt(NOW.plusSeconds(7200))
                .commentable(true)
                .likeable(true)
                .body(BODY)
                .images(List.of(image(), image()))
                .operator(OPERATOR)
                .build();
    }

    private ActivityPublishCmd publishCmd() {
        return ActivityPublishCmd.builder()
                .activityId(ACTIVITY_ID)
                .requestId("req-1")
                .lockVersion(1)
                .operator(OPERATOR)
                .build();
    }

    private ExploreImage image() {
        return ExploreImage.builder()
                .url("https://assets.example/a.png")
                .width(100)
                .height(100)
                .mime("image/png")
                .size(1024L)
                .build();
    }

    private ActivityRevision revision(ExploreRevisionStatus status, Instant startAt, Instant endAt) {
        return ActivityRevision.builder()
                .revisionId("actr_02")
                .activityId(ACTIVITY_ID)
                .revisionNo(2)
                .title("冬季车主开放日")
                .regionText("上海")
                .startAt(startAt)
                .endAt(endAt)
                .commentable(true)
                .likeable(true)
                .contentType(SanitizedHtml.CONTENT_TYPE)
                .body(BODY)
                .contentHash("hash")
                .revisionStatus(status)
                .images(List.of(ActivityImage.builder().url("https://assets.example/a.png")
                        .width(100).height(100).mime("image/png").size(1024L).build()))
                .build();
    }
}
