package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExploreCardCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExploreContentPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreCardView;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreSourceType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreCardRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 统一卡片目标互斥、图集与发布门禁测试
 * （MKT-CMS-DSN-CR-006 §19.1 / AT-030）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("卡片目标互斥语义与图集")
class ExploreCardAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

    private static final String CARD_ID = "cd_01";

    private static final String OPERATOR = "tester";

    @Mock
    private ExploreCardRepository cardRepository;

    @Mock
    private ExploreArticleRepository articleRepository;

    @Mock
    private ExploreOperationRepository operationRepository;

    @Mock
    private net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository activityRepository;

    private ExploreCardAppService cardAppService;

    @BeforeEach
    void setUp() {
        ExploreMediaValidator mediaValidator = new ExploreMediaValidator(
                Set.of("assets.example"), Set.of("https://h5.example"),
                Set.of("articleDetail"), Set.of("id"));
        ExploreTargetAppService targetAppService = new ExploreTargetAppService(mediaValidator,
                articleRepository, cardRepository, activityRepository);
        cardAppService = new ExploreCardAppService(cardRepository, articleRepository,
                operationRepository, mediaValidator, targetAppService, Clock.fixed(NOW, ZoneOffset.UTC));
        stubWritableCard();
    }

    @Test
    @DisplayName("卡片详情模式允许图集与多篇文章并存")
    void 卡片详情模式允许图文并存() {
        stubPublishedArticle("arv_1", "at_1");
        stubPublishedArticle("arv_2", "at_2");

        cardAppService.update(cmd(null, List.of(image("a.png"), image("b.png")),
                List.of("arv_1", "arv_2")));

        ExploreCardRevision revision = captureInsertedRevision(1).get(0);
        assertNull(revision.getTarget(), "卡片详情模式的存储目标必须为空");
        assertEquals(2, revision.getImages().size());
        assertEquals("https://assets.example/a.png", revision.getCover().getUrl(), "封面取首图");
        assertNotNull(revision.getContentHash());
        verify(cardRepository).replaceRevisionImages(revision.getRevisionId(), revision.getImages());
        verify(cardRepository).replaceItems(eq(revision.getRevisionId()), anyList());
    }

    @Test
    @DisplayName("文章直达模式保留目标且允许空文章列表")
    void 文章直达模式允许空列表() {
        stubPublishedArticle("arv_1", "at_1");

        cardAppService.update(cmd(articleTarget(), List.of(image("a.png")), List.of()));

        ExploreCardRevision revision = captureInsertedRevision(1).get(0);
        assertNotNull(revision.getTarget());
        assertEquals(ExploreTargetType.ARTICLE, revision.getTarget().getType());
        assertEquals("at_1", revision.getTarget().getRefId());
        assertEquals("arv_1", revision.getTarget().getRevisionId());
    }

    @Test
    @DisplayName("直达模式关联文章列表返回 105009")
    void 非详情模式禁止关联文章() {
        stubPublishedArticle("arv_1", "at_1");
        List<String> articles = List.of("arv_1");

        assertInvalid(() -> cardAppService.update(cmd(articleTarget(), List.of(image("a.png")), articles)));
        assertInvalid(() -> cardAppService.update(cmd(h5Target(), List.of(image("a.png")), articles)));
        assertInvalid(() -> cardAppService.update(cmd(nativeTarget(), List.of(image("a.png")), articles)));
    }

    @Test
    @DisplayName("卡片目标指向自身返回 105009（详情模式必须留空目标）")
    void 自引用卡片目标被拒绝() {
        assertInvalid(() -> cardAppService.update(cmd(ExploreTarget.builder()
                .type(ExploreTargetType.CARD).refId(CARD_ID).revisionId("cr_self").build(),
                List.of(image("a.png")), List.of())));
    }

    @Test
    @DisplayName("卡片目标可指向其他已发布卡片")
    void 其他卡片目标被接受() {
        when(cardRepository.findRevision("cr_other")).thenReturn(Optional.of(ExploreCardRevision.builder()
                .revisionId("cr_other")
                .cardId("cd_other")
                .revisionNo(1)
                .status(ExploreRevisionStatus.PUBLISHED)
                .name("其他卡片")
                .build()));
        when(cardRepository.findByCardId("cd_other")).thenReturn(Optional.of(ExploreCard.builder()
                .cardId("cd_other")
                .status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("cr_other")
                .lockVersion(1)
                .build()));

        cardAppService.update(cmd(ExploreTarget.builder()
                .type(ExploreTargetType.CARD).refId("cd_other").revisionId("cr_other").build(),
                List.of(image("a.png")), List.of()));

        ExploreCardRevision revision = captureInsertedRevision(1).get(0);
        assertNotNull(revision.getTarget());
        assertEquals(ExploreTargetType.CARD, revision.getTarget().getType());
        assertEquals("cd_other", revision.getTarget().getRefId());
    }

    @Test
    @DisplayName("图集上限 9 张")
    void 图集上限() {
        List<ExploreImage> images = java.util.stream.IntStream.range(0, 10)
                .mapToObj(index -> image("i" + index + ".png")).toList();
        assertInvalid(() -> cardAppService.update(cmd(null, images, List.of())));
    }

    @Test
    @DisplayName("缺省 images 兼容独立 cover 字段")
    void 图集与封面兼容() {
        cardAppService.update(ExploreCardCmd.builder()
                .cardId(CARD_ID).name("卡片").cover(image("legacy.png"))
                .images(List.of()).articleRevisionIds(List.of())
                .lockVersion(0).operator(OPERATOR)
                .build());

        ExploreCardRevision revision = captureInsertedRevision(1).get(0);
        assertEquals(1, revision.getImages().size());
        assertEquals("https://assets.example/legacy.png", revision.getCover().getUrl());
    }

    @Test
    @DisplayName("图集参与内容哈希")
    void 图集参与内容哈希() {
        cardAppService.update(cmd(null, List.of(image("a.png")), List.of()));
        cardAppService.update(cmd(null, List.of(image("b.png")), List.of()));

        List<ExploreCardRevision> revisions = captureInsertedRevision(2);
        org.junit.jupiter.api.Assertions.assertNotEquals(revisions.get(0).getContentHash(),
                revisions.get(1).getContentHash());
    }

    @Test
    @DisplayName("详情可见标志归一与哈希")
    void 详情可见标志归一与哈希() {
        cardAppService.update(cmd(null, List.of(imageWithDetail("a.png", false)), List.of()));
        cardAppService.update(cmd(null, List.of(imageWithDetail("a.png", true)), List.of()));

        List<ExploreCardRevision> revisions = captureInsertedRevision(2);
        assertEquals(false, revisions.get(0).getImages().get(0).detailVisible());
        assertEquals(true, revisions.get(1).getImages().get(0).detailVisible());
        org.junit.jupiter.api.Assertions.assertNotEquals(revisions.get(0).getContentHash(),
                revisions.get(1).getContentHash());
    }

    @Test
    @DisplayName("发布门禁拦截历史非法草稿（直达模式 + 已有文章条目）")
    void 发布门禁拦截非法草稿() {
        stubPublishedArticle("arv_1", "at_1");
        ExploreCardRevision draft = ExploreCardRevision.builder()
                .revisionId("cr_01")
                .cardId(CARD_ID)
                .revisionNo(1)
                .status(ExploreRevisionStatus.DRAFT)
                .name("卡片")
                .target(articleTarget())
                .build();
        when(cardRepository.findLatestDraft(CARD_ID)).thenReturn(Optional.of(draft));
        when(cardRepository.findRevision("cr_01")).thenReturn(Optional.of(draft));
        when(cardRepository.findRevisionImages("cr_01")).thenReturn(List.of(image("a.png")));
        when(cardRepository.listItems("cr_01")).thenReturn(List.of(ExploreCardItem.builder()
                .cardRevisionId("cr_01").articleRevisionId("arv_1").sortNo(10).build()));

        assertInvalid(() -> cardAppService.publish(ExploreContentPublishCmd.builder()
                .objectId(CARD_ID)
                .operator(OPERATOR)
                .build()));
    }

    @Test
    @DisplayName("管理视图回显图集与布局")
    void 管理视图回显图集() {
        ExploreCard card = ExploreCard.builder()
                .cardId(CARD_ID)
                .status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("cr_01")
                .lockVersion(2)
                .build();
        ExploreCardRevision revision = ExploreCardRevision.builder()
                .revisionId("cr_01")
                .cardId(CARD_ID)
                .revisionNo(1)
                .status(ExploreRevisionStatus.PUBLISHED)
                .name("卡片")
                .build();
        when(cardRepository.findByCardId(CARD_ID)).thenReturn(Optional.of(card));
        when(cardRepository.findRevision("cr_01")).thenReturn(Optional.of(revision));
        when(cardRepository.findRevisionImages("cr_01"))
                .thenReturn(List.of(image("a.png"), image("b.png"), image("c.png")));

        ExploreCardView view = cardAppService.get(CARD_ID);

        assertEquals(3, view.getRevision().getImages().size());
        assertEquals("https://assets.example/a.png", view.getRevision().getCover().getUrl());
    }

    private void stubWritableCard() {
        ExploreCard card = ExploreCard.builder()
                .cardId(CARD_ID)
                .status(ExploreContentStatus.PUBLISHED)
                .lockVersion(0)
                .build();
        when(cardRepository.findByCardIdForUpdate(CARD_ID)).thenReturn(Optional.of(card));
        when(cardRepository.findByCardId(CARD_ID)).thenReturn(Optional.of(card));
        when(cardRepository.findLatestDraft(anyString())).thenReturn(Optional.empty());
        when(cardRepository.findLatestRevision(anyString())).thenReturn(Optional.empty());
        when(cardRepository.findRevision(anyString())).thenReturn(Optional.empty());
        when(cardRepository.findRevisionImages(anyString())).thenReturn(List.of());
        when(cardRepository.listItems(anyString())).thenReturn(List.of());
        when(cardRepository.update(any(ExploreCard.class), anyInt())).thenReturn(1);
    }

    private void stubPublishedArticle(String revisionId, String articleId) {
        when(articleRepository.findRevision(revisionId)).thenReturn(Optional.of(ExploreArticleRevision.builder()
                .revisionId(revisionId)
                .articleId(articleId)
                .revisionNo(1)
                .status(ExploreRevisionStatus.PUBLISHED)
                .title("文章")
                .summary("摘要")
                .displayAt(NOW)
                .createBy(OPERATOR)
                .createTime(NOW)
                .modifyBy(OPERATOR)
                .modifyTime(NOW)
                .build()));
        when(articleRepository.findByArticleId(articleId)).thenReturn(Optional.of(ExploreArticle.builder()
                .articleId(articleId)
                .sourceType(ExploreSourceType.OFFICIAL)
                .status(ExploreContentStatus.PUBLISHED)
                .lockVersion(0)
                .build()));
        when(articleRepository.findRevisionImages(revisionId)).thenReturn(List.of());
    }

    private List<ExploreCardRevision> captureInsertedRevision(int times) {
        ArgumentCaptor<ExploreCardRevision> captor = ArgumentCaptor.forClass(ExploreCardRevision.class);
        verify(cardRepository, times(times)).insertRevision(captor.capture());
        return captor.getAllValues();
    }

    private void assertInvalid(Runnable action) {
        ExploreException exception = assertThrows(ExploreException.class, action::run);
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
        assertEquals("105009", exception.getErrorCode().getCode());
    }

    private ExploreCardCmd cmd(ExploreTarget target, List<ExploreImage> images, List<String> articleRevisionIds) {
        return ExploreCardCmd.builder()
                .cardId(CARD_ID)
                .name("卡片")
                .summary("摘要")
                .images(images)
                .target(target)
                .articleRevisionIds(articleRevisionIds)
                .lockVersion(0)
                .operator(OPERATOR)
                .build();
    }

    private ExploreTarget articleTarget() {
        return ExploreTarget.builder()
                .type(ExploreTargetType.ARTICLE)
                .refId("at_1")
                .revisionId("arv_1")
                .build();
    }

    private ExploreTarget h5Target() {
        return ExploreTarget.builder()
                .type(ExploreTargetType.H5)
                .url("https://h5.example/activity")
                .build();
    }

    private ExploreTarget nativeTarget() {
        return ExploreTarget.builder()
                .type(ExploreTargetType.NATIVE)
                .routeCode("articleDetail")
                .params(java.util.Map.of("id", "1"))
                .build();
    }

    private ExploreImage image(String fileName) {
        return ExploreImage.builder()
                .url("https://assets.example/" + fileName)
                .width(1600)
                .height(900)
                .mime("image/png")
                .size(2048L)
                .build();
    }

    private ExploreImage imageWithDetail(String fileName, boolean showInDetail) {
        return image(fileName).toBuilder().showInDetail(showInDetail).build();
    }
}
