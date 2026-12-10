package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreChannelStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExplorePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreChannel;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreChannelRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreComponentView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreChannelRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExplorePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreCardRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreCursorCodec;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ExploreProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
 * 探索页手机端文章流组件定位测试。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("手机探索页 - 多文章流翻页")
class ExploreMobileQueryAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-26T10:00:00Z");

    @Mock
    private ExploreChannelRepository channelRepository;
    @Mock
    private ExplorePageRepository pageRepository;
    @Mock
    private ExploreArticleRepository articleRepository;
    @Mock
    private ExploreCardRepository cardRepository;
    @Mock
    private ExplorePageContentService contentService;
    @Mock
    private ExploreCommunityComponentService communityComponentService;
    @Mock
    private ExploreActivityFeedService activityFeedService;
    @Mock
    private ExploreCursorCodec cursorCodec;

    private ExploreMobileQueryAppService mobileQueryAppService;

    @BeforeEach
    void setUp() {
        mobileQueryAppService = new ExploreMobileQueryAppService(channelRepository, pageRepository,
                articleRepository, cardRepository, contentService, communityComponentService,
                activityFeedService, cursorCodec, new ExploreProperties(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("首页按社区组件类型装配首屏，社区不可用时保留其余组件")
    void 首页装配社区组件() {
        stubCurrentPage();
        when(contentService.load("er_01")).thenReturn(List.of(
                component("ecp_card", ExploreComponentType.CARD_GRID),
                component("ecp_feed", ExploreComponentType.COMMUNITY_FEED),
                component("ecp_group", ExploreComponentType.COMMUNITY_GROUP)));
        when(communityComponentService.firstScreen(any(), anyString(), anyInt()))
                .thenReturn(ExploreComponentView.builder()
                                .type("COMMUNITY_FEED")
                                .componentId("ecp_feed")
                                .unavailable(true)
                                .items(List.of())
                                .build(),
                        ExploreComponentView.builder()
                                .type("COMMUNITY_GROUP")
                                .componentId("ecp_group")
                                .items(List.of())
                                .build());

        ExplorePageView view = mobileQueryAppService.currentPage("RECOMMEND", null);

        assertEquals(3, view.getComponents().size());
        assertEquals("CARD_GRID", view.getComponents().get(0).getType());
        assertEquals("COMMUNITY_FEED", view.getComponents().get(1).getType());
        assertEquals("COMMUNITY_GROUP", view.getComponents().get(2).getType());
        assertTrue(view.getComponents().get(1).isUnavailable());
        assertFalse(view.getComponents().get(2).isUnavailable());
        verify(communityComponentService, org.mockito.Mockito.times(2))
                .firstScreen(any(), eq("er_01"), eq(10));
    }

    @Test
    @DisplayName("社区信息流翻页按 componentId 定位并委派，发布版本不符返回 105017")
    void 社区信息流翻页定位() {
        stubCurrentPage();
        when(contentService.load("er_01")).thenReturn(List.of(
                component("ecp_feed", ExploreComponentType.COMMUNITY_FEED),
                component("ecp_group", ExploreComponentType.COMMUNITY_GROUP)));
        when(communityComponentService.feedPage(any(), anyString(), any(), anyInt()))
                .thenReturn(Map.of("componentId", "ecp_feed", "hasMore", false));

        Map<String, Object> result = mobileQueryAppService.communityFeed(
                "RECOMMEND", "ecp_feed", "er_01", "cursor", 5);

        assertEquals("ecp_feed", result.get("componentId"));
        verify(communityComponentService).feedPage(any(), eq("er_01"), eq("cursor"), eq(5));

        ExploreException mismatch = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.communityFeed("RECOMMEND", "ecp_feed", "er_old", null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_RELEASE_CHANGED, mismatch.getErrorCode());
    }

    @Test
    @DisplayName("社区翻页拒绝组件类型不匹配、组件不存在与非法页码")
    void 社区翻页组件校验() {
        stubCurrentPage();
        when(contentService.load("er_01")).thenReturn(List.of(
                component("ecp_feed", ExploreComponentType.COMMUNITY_FEED),
                component("ecp_card", ExploreComponentType.CARD_GRID)));

        ExploreException wrongType = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.communityGroups("RECOMMEND", "ecp_feed", "er_01", 0, 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, wrongType.getErrorCode());

        ExploreException missing = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.communityFeed("RECOMMEND", "ecp_unknown", "er_01", null, 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, missing.getErrorCode());

        ExploreException negative = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.communityGroups("RECOMMEND", "ecp_feed", "er_01", -1, 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, negative.getErrorCode());
    }

    @Test
    @DisplayName("首页按活动列表组件类型实时装配首屏，与既有组件同构混排")
    void 首页装配活动列表组件() {
        stubCurrentPage();
        when(contentService.load("er_01")).thenReturn(List.of(
                component("ecp_card", ExploreComponentType.CARD_GRID),
                component("ecp_activity", ExploreComponentType.ACTIVITY_FEED)));
        when(activityFeedService.firstScreen(any())).thenReturn(ExploreComponentView.builder()
                .type("ACTIVITY_FEED")
                .componentId("ecp_activity")
                .items(List.of())
                .emitHasMore(true)
                .total(0L)
                .page(0)
                .size(10)
                .build());

        ExplorePageView view = mobileQueryAppService.currentPage("RECOMMEND", null);

        assertEquals(2, view.getComponents().size());
        assertEquals("ACTIVITY_FEED", view.getComponents().get(1).getType());
        assertFalse(view.getComponents().get(1).isUnavailable());
        assertEquals(0L, view.getComponents().get(1).getTotal());
        verify(activityFeedService).firstScreen(any());
    }

    @Test
    @DisplayName("活动列表翻页按 componentId 定位并委派，发布版本不符 105017、类型不符与不存在 105009")
    void 活动列表翻页定位() {
        stubCurrentPage();
        when(contentService.load("er_01")).thenReturn(List.of(
                component("ecp_activity", ExploreComponentType.ACTIVITY_FEED),
                component("ecp_feed", ExploreComponentType.COMMUNITY_FEED)));
        when(activityFeedService.feedPage(any(), anyString(), anyInt(), anyInt()))
                .thenReturn(Map.of("componentId", "ecp_activity", "total", 23L, "page", 1,
                        "size", 10, "hasMore", true, "items", List.of()));

        Map<String, Object> result = mobileQueryAppService.activityFeed(
                "RECOMMEND", "ecp_activity", "er_01", 1, 10);

        assertEquals("ecp_activity", result.get("componentId"));
        assertEquals(23L, result.get("total"));
        verify(activityFeedService).feedPage(any(), eq("er_01"), eq(1), eq(10));

        ExploreException changed = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.activityFeed("RECOMMEND", "ecp_activity", "er_old", 0, 10));
        assertEquals(ExploreErrorCode.EXPLORE_RELEASE_CHANGED, changed.getErrorCode());

        ExploreException wrongType = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.activityFeed("RECOMMEND", "ecp_feed", "er_01", 0, 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, wrongType.getErrorCode());

        ExploreException missing = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.activityFeed("RECOMMEND", "ecp_unknown", "er_01", 0, 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, missing.getErrorCode());

        ExploreException negative = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.activityFeed("RECOMMEND", "ecp_activity", "er_01", -1, 10));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, negative.getErrorCode());

        verify(activityFeedService, org.mockito.Mockito.times(1))
                .feedPage(any(), anyString(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("按 componentId 选择目标文章流，不回退到第一个文章流")
    void 按组件选择文章流() {
        stubCurrentPage();
        when(contentService.load("er_01")).thenReturn(List.of(
                component("ecp_01", ExploreComponentType.ARTICLE_FEED),
                component("ecp_02", ExploreComponentType.ARTICLE_FEED)));
        when(pageRepository.feedPage("ecp_02", null, null, 11)).thenReturn(List.of());

        Map<String, Object> result = mobileQueryAppService.articleFeed(
                "RECOMMEND", "ecp_02", "er_01", null, null);

        assertEquals("ecp_02", result.get("componentId"));
        assertFalse((Boolean) result.get("hasMore"));
        verify(pageRepository).feedPage("ecp_02", null, null, 11);
        verify(pageRepository, never()).feedPage("ecp_01", null, null, 11);
    }

    @Test
    @DisplayName("componentId 不是当前发布版本的文章流时返回参数错误")
    void 拒绝非文章流组件() {
        stubCurrentPage();
        when(contentService.load("er_01")).thenReturn(List.of(
                component("ecp_card", ExploreComponentType.CARD_GRID),
                component("ecp_feed", ExploreComponentType.ARTICLE_FEED)));

        ExploreException exception = assertThrows(ExploreException.class,
                () -> mobileQueryAppService.articleFeed(
                        "RECOMMEND", "ecp_card", "er_01", null, null));

        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
        verify(pageRepository, never()).feedPage(anyString(), any(), any(), anyInt());
    }

    @Test
    @DisplayName("卡片详情返回图集、数量与布局，封面取首图")
    void 卡片详情图集契约() {
        when(cardRepository.findByCardId("cd_01")).thenReturn(Optional.of(ExploreCard.builder()
                .cardId("cd_01")
                .status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("cr_01")
                .lockVersion(1)
                .build()));
        when(cardRepository.findRevision("cr_01")).thenReturn(Optional.of(ExploreCardRevision.builder()
                .revisionId("cr_01")
                .cardId("cd_01")
                .revisionNo(1)
                .status(ExploreRevisionStatus.PUBLISHED)
                .name("卡片")
                .summary("摘要")
                .build()));
        when(cardRepository.findRevisionImages("cr_01"))
                .thenReturn(List.of(image("a.png"), image("b.png"), image("c.png")));
        when(cardRepository.listItemsAfter("cr_01", null, 11)).thenReturn(List.of());

        Map<String, Object> detail = mobileQueryAppService.cardDetail("cd_01", "cr_01", null, 10);

        assertEquals(3, detail.get("imageCount"));
        assertEquals("ONE_LARGE_TWO_SMALL", detail.get("imageLayout"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> images = (List<Map<String, Object>>) detail.get("images");
        assertEquals(3, images.size());
        assertEquals("https://assets.example/a.png", images.get(0).get("url"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cover = (Map<String, Object>) detail.get("cover");
        assertEquals("https://assets.example/a.png", cover.get("url"));
        assertFalse((Boolean) detail.get("hasMore"));
    }

    @Test
    @DisplayName("卡片详情非空文章条目携带 itemId 与 sortNo，避免手机端全量丢弃")
    void 卡片详情文章条目契约() {
        when(cardRepository.findByCardId("cd_01")).thenReturn(Optional.of(ExploreCard.builder()
                .cardId("cd_01")
                .status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("cr_01")
                .lockVersion(1)
                .build()));
        when(cardRepository.findRevision("cr_01")).thenReturn(Optional.of(ExploreCardRevision.builder()
                .revisionId("cr_01")
                .cardId("cd_01")
                .revisionNo(1)
                .status(ExploreRevisionStatus.PUBLISHED)
                .name("卡片")
                .summary("摘要")
                .build()));
        when(cardRepository.findRevisionImages("cr_01")).thenReturn(List.of(image("a.png")));
        when(cardRepository.listItemsAfter("cr_01", null, 11)).thenReturn(List.of(
                cardItem("arv_01", "ar_01", 10, "文章一"),
                cardItem("arv_02", "ar_02", 20, "文章二")));
        when(articleRepository.findByIds(any())).thenReturn(List.of(
                ExploreArticle.builder().articleId("ar_01").status(ExploreContentStatus.PUBLISHED).build(),
                ExploreArticle.builder().articleId("ar_02").status(ExploreContentStatus.PUBLISHED).build()));

        Map<String, Object> detail = mobileQueryAppService.cardDetail("cd_01", "cr_01", null, 10);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("items");
        assertEquals(2, items.size());
        assertEquals("arv_01", items.get(0).get("itemId"));
        assertEquals("ARTICLE", items.get(0).get("itemType"));
        assertEquals("ar_01", items.get(0).get("articleId"));
        assertEquals(10, items.get(0).get("sortNo"));
        assertEquals("文章一", items.get(0).get("title"));
        assertEquals("arv_02", items.get(1).get("itemId"));
        assertEquals(20, items.get(1).get("sortNo"));
        assertFalse((Boolean) detail.get("hasMore"));
    }

    @Test
    @DisplayName("卡片详情 images/imageCount/imageLayout 只按 showInDetail=true 子集计算")
    void 卡片详情仅返回详情可见子集() {
        stubPublishedCardRevision();
        when(cardRepository.findRevisionImages("cr_01")).thenReturn(List.of(
                image("a.png"),
                image("b.png").toBuilder().showInDetail(false).build(),
                image("c.png").toBuilder().showInDetail(true).build()));
        when(cardRepository.listItemsAfter("cr_01", null, 11)).thenReturn(List.of());

        Map<String, Object> detail = mobileQueryAppService.cardDetail("cd_01", "cr_01", null, 10);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> images = (List<Map<String, Object>>) detail.get("images");
        assertEquals(2, images.size());
        assertEquals("https://assets.example/a.png", images.get(0).get("url"));
        assertEquals("https://assets.example/c.png", images.get(1).get("url"));
        assertEquals(2, detail.get("imageCount"));
        assertEquals("TWO_COLUMNS", detail.get("imageLayout"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cover = (Map<String, Object>) detail.get("cover");
        assertEquals("https://assets.example/a.png", cover.get("url"));
    }

    @Test
    @DisplayName("全部图片 showInDetail=false 时详情显式为空，不回退封面")
    void 详情全隐藏时为空集合() {
        stubPublishedCardRevision();
        when(cardRepository.findRevisionImages("cr_01")).thenReturn(List.of(
                image("a.png").toBuilder().showInDetail(false).build(),
                image("b.png").toBuilder().showInDetail(false).build()));
        when(cardRepository.listItemsAfter("cr_01", null, 11)).thenReturn(List.of());

        Map<String, Object> detail = mobileQueryAppService.cardDetail("cd_01", "cr_01", null, 10);

        assertEquals(0, detail.get("imageCount"));
        assertEquals("SINGLE", detail.get("imageLayout"));
        assertEquals(List.of(), detail.get("images"));
        @SuppressWarnings("unchecked")
        Map<String, Object> cover = (Map<String, Object>) detail.get("cover");
        assertEquals("https://assets.example/a.png", cover.get("url"));
    }

    private void stubPublishedCardRevision() {
        when(cardRepository.findByCardId("cd_01")).thenReturn(Optional.of(ExploreCard.builder()
                .cardId("cd_01")
                .status(ExploreContentStatus.PUBLISHED)
                .currentRevisionId("cr_01")
                .lockVersion(1)
                .build()));
        when(cardRepository.findRevision("cr_01")).thenReturn(Optional.of(ExploreCardRevision.builder()
                .revisionId("cr_01")
                .cardId("cd_01")
                .revisionNo(1)
                .status(ExploreRevisionStatus.PUBLISHED)
                .name("卡片")
                .summary("摘要")
                .build()));
    }

    private ExploreCardItem cardItem(String articleRevisionId, String articleId, int sortNo,
                                       String title) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("schemaVersion", 1);
        snapshot.put("itemType", "ARTICLE");
        snapshot.put("articleId", articleId);
        snapshot.put("title", title);
        return ExploreCardItem.builder()
                .cardRevisionId("cr_01")
                .articleRevisionId(articleRevisionId)
                .sortNo(sortNo)
                .displaySnapshot(snapshot)
                .build();
    }

    private void stubCurrentPage() {
        when(channelRepository.findByCode("RECOMMEND")).thenReturn(Optional.of(ExploreChannel.builder()
                .channelCode("RECOMMEND")
                .status(ExploreChannelStatus.ENABLED)
                .build()));
        when(channelRepository.findCurrentPublishedRevision("RECOMMEND"))
                .thenReturn(Optional.of(ExploreChannelRevision.builder()
                        .revisionId("ecr_01")
                        .channelCode("RECOMMEND")
                        .revisionNo(1)
                        .name("推荐")
                        .sortNo(10)
                        .status(ExploreChannelStatus.ENABLED)
                        .revisionStatus(ExploreRevisionStatus.PUBLISHED)
                        .build()));
        when(pageRepository.findCurrentPage("RECOMMEND")).thenReturn(Optional.of(ExplorePage.builder()
                .pageId("er_01")
                .channelCode("RECOMMEND")
                .status(ExplorePageStatus.PUBLISHED)
                .effectiveAt(NOW.minusSeconds(60))
                .build()));
    }

    private ExploreComponentData component(String componentId, ExploreComponentType type) {
        return new ExploreComponentData(ExplorePageComponent.builder()
                .componentId(componentId)
                .pageId("er_01")
                .componentType(type)
                .config(Map.of())
                .build(), List.of());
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
