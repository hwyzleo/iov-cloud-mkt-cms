package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.Activity;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreCardRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreMediaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * 卡片 ACTIVITY 目标校验测试（MKT-CMS-DSN-CR-008 / AT-039）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("卡片 ACTIVITY 目标校验")
class ExploreTargetActivityTest {

    @Mock
    private ExploreArticleRepository articleRepository;

    @Mock
    private ExploreCardRepository cardRepository;

    @Mock
    private ActivityRepository activityRepository;

    private ExploreTargetAppService service;

    @BeforeEach
    void setUp() {
        ExploreMediaValidator validator = new ExploreMediaValidator(
                Set.of("assets.example"), Set.of("https://h5.example"),
                Set.of("articleDetail"), Set.of("id"));
        service = new ExploreTargetAppService(validator, articleRepository, cardRepository,
                activityRepository);
    }

    @Test
    @DisplayName("已发布活动目标通过，手机视图输出 activityId")
    void publishedActivityAccepted() {
        when(activityRepository.find("act_1")).thenReturn(Optional.of(Activity.builder()
                .activityId("act_1").status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("actr_1").build()));
        ExploreTarget target = ExploreTarget.builder()
                .type(ExploreTargetType.ACTIVITY).refId("act_1").build();
        service.validate(target);
        Map<String, Object> view = target.toView();
        assertEquals("ACTIVITY", view.get("type"));
        assertEquals("act_1", view.get("activityId"));
    }

    @Test
    @DisplayName("未发布活动目标拒绝")
    void unpublishedActivityRejected() {
        when(activityRepository.find("act_1")).thenReturn(Optional.of(Activity.builder()
                .activityId("act_1").draftRevisionId("actr_1").build()));
        assertCode(() -> service.validate(ExploreTarget.builder()
                .type(ExploreTargetType.ACTIVITY).refId("act_1").build()));
    }

    @Test
    @DisplayName("已下线活动目标拒绝")
    void offlineActivityRejected() {
        when(activityRepository.find("act_1")).thenReturn(Optional.of(Activity.builder()
                .activityId("act_1").status(ExploreContentStatus.OFFLINE)
                .currentRevisionId("actr_1").build()));
        assertCode(() -> service.validate(ExploreTarget.builder()
                .type(ExploreTargetType.ACTIVITY).refId("act_1").build()));
    }

    @Test
    @DisplayName("活动不存在返回 105010")
    void missingActivityRejected() {
        when(activityRepository.find("act_x")).thenReturn(Optional.empty());
        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.validate(ExploreTarget.builder()
                        .type(ExploreTargetType.ACTIVITY).refId("act_x").build()));
        assertEquals(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND.getCode(),
                exception.getErrorCode().getCode());
    }

    private void assertCode(Runnable action) {
        ExploreException exception = assertThrows(ExploreException.class, action::run);
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT.getCode(),
                exception.getErrorCode().getCode());
    }
}
