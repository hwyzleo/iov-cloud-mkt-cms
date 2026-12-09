package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreItemType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreCardRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExplorePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreMediaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * 统一卡片解析与发布物化目标测试（MKT-CMS-DSN-CR-006 §19 / AT-030 / AT-031）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("卡片解析 - 目标与图集")
class ExplorePageContentServiceTest {

    @Mock
    private ExplorePageRepository pageRepository;

    @Mock
    private ExploreArticleRepository articleRepository;

    @Mock
    private ExploreCardRepository cardRepository;

    @Mock
    private net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository activityRepository;

    private ExplorePageContentService contentService;

    @BeforeEach
    void setUp() {
        ExploreMediaValidator mediaValidator = new ExploreMediaValidator(
                Set.of("assets.example"), Set.of("https://h5.example"),
                Set.of("articleDetail"), Set.of("id"));
        ExploreTargetAppService targetAppService = new ExploreTargetAppService(mediaValidator,
                articleRepository, cardRepository, activityRepository);
        contentService = new ExplorePageContentService(pageRepository, articleRepository,
                cardRepository, targetAppService);
    }

    @Test
    @DisplayName("卡片详情模式：目标为卡片自身且携带图集布局")
    void 卡片详情模式解析() {
        stubCard(card(null));
        when(cardRepository.findRevisionImages("cr_01"))
                .thenReturn(List.of(image("a.png"), image("b.png")));

        ExplorePageContentService.Resolved resolved = contentService.resolve(
                ExploreItemType.CARD, "cd_01", "cr_01", true, false);

        assertEquals(ExploreTargetType.CARD, resolved.target().getType());
        assertEquals("cd_01", resolved.target().getRefId());
        assertEquals("cr_01", resolved.target().getRevisionId());

        Map<String, Object> snapshot = resolved.snapshot();
        assertEquals("CARD", snapshot.get("itemType"));
        assertEquals(2, snapshot.get("imageCount"));
        assertEquals("TWO_COLUMNS", snapshot.get("imageLayout"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cover = (Map<String, Object>) snapshot.get("cover");
        assertEquals("https://assets.example/a.png", cover.get("url"));
        @SuppressWarnings("unchecked")
        Map<String, Object> target = (Map<String, Object>) snapshot.get("target");
        assertEquals("CARD", target.get("type"));
        assertEquals("cd_01", target.get("cardId"));
        assertEquals("cr_01", target.get("revisionId"));
    }

    @Test
    @DisplayName("卡片直达模式：外部目标透传到条目与展示快照")
    void 卡片直达模式解析() {
        ExploreTarget target = ExploreTarget.builder()
                .type(ExploreTargetType.ARTICLE)
                .refId("at_01")
                .revisionId("arv_01")
                .build();
        stubCard(card(target));
        stubPublishedArticle();
        when(cardRepository.findRevisionImages("cr_01")).thenReturn(List.of());

        ExplorePageContentService.Resolved resolved = contentService.resolve(
                ExploreItemType.CARD, "cd_01", "cr_01", true, true);

        assertEquals(ExploreTargetType.ARTICLE, resolved.target().getType());
        @SuppressWarnings("unchecked")
        Map<String, Object> snapshotTarget = (Map<String, Object>) resolved.snapshot().get("target");
        assertEquals("ARTICLE", snapshotTarget.get("type"));
        assertEquals("arv_01", snapshotTarget.get("revisionId"));
    }

    @Test
    @DisplayName("轮播样式引用详情模式卡片：保存与发布均拒绝")
    void 轮播引用详情模式卡片拒绝() {
        stubCard(card(null));
        when(cardRepository.findRevisionImages("cr_01")).thenReturn(List.of());

        ExploreException exception = assertThrows(ExploreException.class, () ->
                contentService.resolve(ExploreItemType.CARD, "cd_01", "cr_01", true, true));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("卡片展示快照按详情子集计算数量与布局，封面仍取完整首图")
    void 卡片快照详情子集() {
        stubCard(card(null));
        when(cardRepository.findRevisionImages("cr_01")).thenReturn(List.of(
                image("a.png"),
                image("b.png").toBuilder().showInDetail(false).build(),
                image("c.png").toBuilder().showInDetail(true).build()));

        ExplorePageContentService.Resolved resolved = contentService.resolve(
                ExploreItemType.CARD, "cd_01", "cr_01", true, false);

        Map<String, Object> snapshot = resolved.snapshot();
        assertEquals(2, snapshot.get("imageCount"));
        assertEquals("TWO_COLUMNS", snapshot.get("imageLayout"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> images = (List<Map<String, Object>>) snapshot.get("images");
        assertEquals(2, images.size());
        assertEquals("https://assets.example/a.png", images.get(0).get("url"));
        assertEquals("https://assets.example/c.png", images.get(1).get("url"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cover = (Map<String, Object>) snapshot.get("cover");
        assertEquals("https://assets.example/a.png", cover.get("url"));
    }

    @Test
    @DisplayName("卡片详情全部隐藏时快照显式空集合，不回退封面")
    void 卡片快照详情全隐藏() {
        stubCard(card(null));
        when(cardRepository.findRevisionImages("cr_01")).thenReturn(List.of(
                image("a.png").toBuilder().showInDetail(false).build()));

        ExplorePageContentService.Resolved resolved = contentService.resolve(
                ExploreItemType.CARD, "cd_01", "cr_01", true, false);

        Map<String, Object> snapshot = resolved.snapshot();
        assertEquals(0, snapshot.get("imageCount"));
        assertEquals("SINGLE", snapshot.get("imageLayout"));
        assertEquals(List.of(), snapshot.get("images"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cover = (Map<String, Object>) snapshot.get("cover");
        assertEquals("https://assets.example/a.png", cover.get("url"));
    }

    private void stubPublishedArticle() {
        when(articleRepository.findRevision("arv_01")).thenReturn(Optional.of(
                net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision.builder()
                        .revisionId("arv_01")
                        .articleId("at_01")
                        .revisionNo(1)
                        .status(ExploreRevisionStatus.PUBLISHED)
                        .title("文章")
                        .build()));
        when(articleRepository.findByArticleId("at_01")).thenReturn(Optional.of(
                net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle.builder()
                        .articleId("at_01")
                        .status(ExploreContentStatus.PUBLISHED)
                        .lockVersion(0)
                        .build()));
    }

    private void stubCard(ExploreCardRevision revision) {
        when(cardRepository.findByCardId("cd_01")).thenReturn(Optional.of(ExploreCard.builder()
                .cardId("cd_01")
                .status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("cr_01")
                .lockVersion(1)
                .build()));
        when(cardRepository.findRevision("cr_01")).thenReturn(Optional.of(revision));
    }

    private ExploreCardRevision card(ExploreTarget target) {
        return ExploreCardRevision.builder()
                .revisionId("cr_01")
                .cardId("cd_01")
                .revisionNo(1)
                .status(ExploreRevisionStatus.PUBLISHED)
                .name("卡片")
                .summary("摘要")
                .target(target)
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
}
