package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExploreContentPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreArticleView;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreSourceType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ExploreHtmlSanitizer;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreMediaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文章发布状态口径、恢复上线与删除门禁测试
 * （MKT-CMS-DSN-CR-003 §14.1 / §14.4、MKT-CMS-DSN-CR-008 §21.11 同源口径）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("文章发布状态、恢复上线与删除门禁")
class ExploreArticleAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private static final String ARTICLE_ID = "at_01";

    private static final String REVISION_ID = "arv_01";

    private static final String OPERATOR = "tester";

    @Mock
    private ExploreArticleRepository articleRepository;

    @Mock
    private ExploreOperationRepository operationRepository;

    @Mock
    private ExploreHtmlSanitizer htmlSanitizer;

    private ExploreArticleAppService articleAppService;

    @BeforeEach
    void setUp() {
        ExploreMediaValidator mediaValidator = new ExploreMediaValidator(
                Set.of("assets.example"), Set.of("https://h5.example"),
                Set.of("articleDetail"), Set.of("id"));
        articleAppService = new ExploreArticleAppService(articleRepository, operationRepository,
                htmlSanitizer, mediaValidator, Clock.fixed(NOW, ZoneOffset.UTC));
        when(articleRepository.findRevisionImages(anyString())).thenReturn(List.of());
    }

    @Test
    @DisplayName("已下线文章携带当前发布修订发布时恢复上线，不新建修订")
    void 下线后重新发布恢复上线() {
        ExploreArticle offline = article(ExploreContentStatus.OFFLINE, 3);
        ExploreArticleRevision published = publishedRevision();
        when(articleRepository.findByArticleIdForUpdate(ARTICLE_ID)).thenReturn(Optional.of(offline));
        when(articleRepository.findRevision(REVISION_ID)).thenReturn(Optional.of(published));
        when(articleRepository.update(any(ExploreArticle.class), eq(3))).thenReturn(1);
        when(articleRepository.findReferencedArticleIds(List.of(ARTICLE_ID))).thenReturn(Set.of());

        ExploreArticleView view = articleAppService.publish(publishCmd(REVISION_ID));

        ArgumentCaptor<ExploreArticle> captor = ArgumentCaptor.forClass(ExploreArticle.class);
        verify(articleRepository).update(captor.capture(), eq(3));
        assertEquals(ExploreContentStatus.PUBLISHED, captor.getValue().getStatus(), "根状态必须恢复为已发布");
        assertEquals(REVISION_ID, captor.getValue().getCurrentRevisionId(), "当前发布修订不变");
        assertEquals(4, captor.getValue().getLockVersion(), "恢复上线必须递增乐观锁");
        assertEquals(ExploreArticleView.PUBLISH_STATE_PUBLISHED, view.getPublishState());
        assertTrue(view.isDeletable(), "未被引用的文章可删除");
        verify(articleRepository, never()).insertRevision(any(ExploreArticleRevision.class));
        verify(operationRepository).insert(any(ExploreOperation.class));
    }

    @Test
    @DisplayName("已发布且为当前修订且未下线时重复发布保持幂等，不写库")
    void 已发布重复发布幂等() {
        when(articleRepository.findByArticleIdForUpdate(ARTICLE_ID))
                .thenReturn(Optional.of(article(ExploreContentStatus.PUBLISHED, 2)));
        when(articleRepository.findRevision(REVISION_ID)).thenReturn(Optional.of(publishedRevision()));
        when(articleRepository.findReferencedArticleIds(List.of(ARTICLE_ID))).thenReturn(Set.of(ARTICLE_ID));

        ExploreArticleView view = articleAppService.publish(publishCmd(REVISION_ID));

        assertEquals(ExploreArticleView.PUBLISH_STATE_PUBLISHED, view.getPublishState());
        assertFalse(view.isDeletable(), "被页面或卡片引用的文章不可删除");
        verify(articleRepository, never()).update(any(ExploreArticle.class), anyInt());
    }

    @Test
    @DisplayName("已发布但非当前修订返回 105012")
    void 非当前修订发布冲突() {
        when(articleRepository.findByArticleIdForUpdate(ARTICLE_ID))
                .thenReturn(Optional.of(article(ExploreContentStatus.OFFLINE, 2)));
        when(articleRepository.findRevision("arv_old")).thenReturn(Optional.of(ExploreArticleRevision.builder()
                .revisionId("arv_old")
                .articleId(ARTICLE_ID)
                .revisionNo(0)
                .status(ExploreRevisionStatus.PUBLISHED)
                .title("旧修订")
                .build()));

        ExploreException exception = assertThrows(ExploreException.class,
                () -> articleAppService.publish(publishCmd("arv_old")));
        assertEquals(ExploreErrorCode.EXPLORE_VERSION_CONFLICT, exception.getErrorCode());
    }

    @Test
    @DisplayName("无草稿修订且未指定修订返回 105010")
    void 无草稿可发布() {
        when(articleRepository.findByArticleIdForUpdate(ARTICLE_ID))
                .thenReturn(Optional.of(article(ExploreContentStatus.OFFLINE, 2)));
        when(articleRepository.findLatestDraft(ARTICLE_ID)).thenReturn(Optional.empty());

        ExploreException exception = assertThrows(ExploreException.class,
                () -> articleAppService.publish(publishCmd(null)));
        assertEquals(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    @DisplayName("未被引用的文章可物理删除并写审计")
    void 删除未被引用文章() {
        when(articleRepository.findByArticleIdForUpdate(ARTICLE_ID))
                .thenReturn(Optional.of(article(ExploreContentStatus.OFFLINE, 5)));
        when(articleRepository.findReferencedArticleIds(List.of(ARTICLE_ID))).thenReturn(Set.of());
        when(articleRepository.deleteByArticleId(ARTICLE_ID, 5)).thenReturn(1);

        articleAppService.delete(ARTICLE_ID, 5, OPERATOR);

        verify(articleRepository).deleteRevisionImages(ARTICLE_ID);
        verify(articleRepository).deleteRevisions(ARTICLE_ID);
        verify(articleRepository).deleteByArticleId(ARTICLE_ID, 5);
        verify(operationRepository).insert(any(ExploreOperation.class));
    }

    @Test
    @DisplayName("被页面或卡片引用的文章删除返回 105009 且不删除任何数据")
    void 被引用文章禁止删除() {
        when(articleRepository.findByArticleIdForUpdate(ARTICLE_ID))
                .thenReturn(Optional.of(article(ExploreContentStatus.OFFLINE, 5)));
        when(articleRepository.findReferencedArticleIds(List.of(ARTICLE_ID))).thenReturn(Set.of(ARTICLE_ID));

        ExploreException exception = assertThrows(ExploreException.class,
                () -> articleAppService.delete(ARTICLE_ID, 5, OPERATOR));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
        assertEquals("105009", exception.getErrorCode().getCode());
        verify(articleRepository, never()).deleteRevisionImages(ARTICLE_ID);
        verify(articleRepository, never()).deleteRevisions(ARTICLE_ID);
        verify(articleRepository, never()).deleteByArticleId(ARTICLE_ID, 5);
    }

    @Test
    @DisplayName("删除时乐观锁版本不一致返回 105012")
    void 删除乐观锁冲突() {
        when(articleRepository.findByArticleIdForUpdate(ARTICLE_ID))
                .thenReturn(Optional.of(article(ExploreContentStatus.OFFLINE, 5)));

        ExploreException exception = assertThrows(ExploreException.class,
                () -> articleAppService.delete(ARTICLE_ID, 4, OPERATOR));
        assertEquals(ExploreErrorCode.EXPLORE_VERSION_CONFLICT, exception.getErrorCode());
        verify(articleRepository, never()).deleteByArticleId(anyString(), anyInt());
    }

    @Test
    @DisplayName("检索返回 publishState 与 deletable：未发布/已发布/已下线")
    void 列表发布状态与可删除标记() {
        ExploreArticle unpublished = ExploreArticle.builder()
                .articleId("at_unpublished")
                .sourceType(ExploreSourceType.OFFICIAL)
                .status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId(null)
                .lockVersion(0)
                .build();
        ExploreArticle published = article(ExploreContentStatus.PUBLISHED, 1);
        ExploreArticle offline = ExploreArticle.builder()
                .articleId("at_offline")
                .sourceType(ExploreSourceType.OFFICIAL)
                .status(ExploreContentStatus.OFFLINE)
                .currentRevisionId("arv_offline")
                .lockVersion(2)
                .build();
        when(articleRepository.search(any(ExploreArticleSearchCriteria.class)))
                .thenReturn(List.of(unpublished, published, offline));
        when(articleRepository.findLatestDraft(anyString())).thenReturn(Optional.empty());
        when(articleRepository.findRevision(anyString())).thenReturn(Optional.of(publishedRevision()));
        when(articleRepository.findLatestRevision(anyString())).thenReturn(Optional.of(publishedRevision()));
        when(articleRepository.findReferencedArticleIds(any()))
                .thenReturn(Set.of("at_offline"));

        List<ExploreArticleView> views = articleAppService.search(ExploreArticleSearchCriteria.builder().build());

        assertEquals(ExploreArticleView.PUBLISH_STATE_UNPUBLISHED, views.get(0).getPublishState(),
                "无当前发布修订的新建文章不得显示为已发布");
        assertEquals(ExploreArticleView.PUBLISH_STATE_PUBLISHED, views.get(1).getPublishState());
        assertEquals(ExploreArticleView.PUBLISH_STATE_OFFLINE, views.get(2).getPublishState());
        assertTrue(views.get(0).isDeletable());
        assertTrue(views.get(1).isDeletable());
        assertFalse(views.get(2).isDeletable(), "被引用的已下线文章不可删除");
    }

    private ExploreArticle article(ExploreContentStatus status, int lockVersion) {
        return ExploreArticle.builder()
                .articleId(ARTICLE_ID)
                .sourceType(ExploreSourceType.OFFICIAL)
                .status(status)
                .currentRevisionId(REVISION_ID)
                .lockVersion(lockVersion)
                .createBy(OPERATOR)
                .createTime(NOW.minusSeconds(60))
                .modifyBy(OPERATOR)
                .modifyTime(NOW.minusSeconds(60))
                .build();
    }

    private ExploreArticleRevision publishedRevision() {
        return ExploreArticleRevision.builder()
                .revisionId(REVISION_ID)
                .articleId(ARTICLE_ID)
                .revisionNo(1)
                .status(ExploreRevisionStatus.PUBLISHED)
                .title("标题")
                .images(List.<ExploreImage>of())
                .displayAt(NOW.minusSeconds(60))
                .publishedAt(NOW.minusSeconds(30))
                .build();
    }

    private ExploreContentPublishCmd publishCmd(String revisionId) {
        return ExploreContentPublishCmd.builder()
                .objectId(ARTICLE_ID)
                .revisionId(revisionId)
                .operator(OPERATOR)
                .build();
    }
}
