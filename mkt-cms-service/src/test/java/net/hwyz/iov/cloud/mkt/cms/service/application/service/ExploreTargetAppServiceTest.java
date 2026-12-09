package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreCardRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreMediaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 探索页跳转目标守卫测试（MKT-CMS-DSN-CR-007 §20.2 / AT-033）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("跳转目标 - 社区只读类型不可由管理端提交")
class ExploreTargetAppServiceTest {

    @Mock
    private ExploreMediaValidator mediaValidator;
    @Mock
    private ExploreArticleRepository articleRepository;
    @Mock
    private ExploreCardRepository cardRepository;
    @Mock
    private net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository activityRepository;

    private ExploreTargetAppService service;

    @BeforeEach
    void setUp() {
        service = new ExploreTargetAppService(mediaValidator, articleRepository, cardRepository,
                activityRepository);
    }

    @Test
    @DisplayName("管理端提交 POST 目标返回 105009")
    void 拒绝POST目标() {
        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.validate(ExploreTarget.builder()
                        .type(ExploreTargetType.POST)
                        .refId("p_01")
                        .build()));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
        verify(mediaValidator, never()).validateTarget(any());
    }

    @Test
    @DisplayName("管理端提交 GROUP 目标返回 105009")
    void 拒绝GROUP目标() {
        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.validate(ExploreTarget.builder()
                        .type(ExploreTargetType.GROUP)
                        .refId("g_01")
                        .build()));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
        verify(mediaValidator, never()).validateTarget(any());
    }

    @Test
    @DisplayName("POST/GROUP 目标视图携带 postId/groupId，不含 revisionId")
    void 目标视图契约() {
        Map<String, Object> post = ExploreTarget.builder()
                .type(ExploreTargetType.POST).refId("p_01").build().toView();
        assertEquals("POST", post.get("type"));
        assertEquals("p_01", post.get("postId"));
        assertEquals(2, post.size());

        Map<String, Object> group = ExploreTarget.builder()
                .type(ExploreTargetType.GROUP).refId("g_01").build().toView();
        assertEquals("GROUP", group.get("type"));
        assertEquals("g_01", group.get("groupId"));
        assertEquals(2, group.size());
    }
}
