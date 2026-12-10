package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExplorePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreChannel;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreComponentView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreChannelRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExplorePageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 探索页活动列表组件编排校验测试（MKT-CMS-DSN-CR-009 §22.3 / §22.6 / AT-040）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("页面编排 - 活动列表组件配置与零条目")
class ExplorePageAppServiceActivityTest {

    private static final String CHANNEL = "RECOMMEND";

    private static final Instant NOW = Instant.parse("2026-12-10T02:00:00Z");

    @Mock
    private ExplorePageRepository pageRepository;
    @Mock
    private ExploreChannelRepository channelRepository;
    @Mock
    private ExploreOperationRepository operationRepository;
    @Mock
    private ExplorePageContentService contentService;
    @Mock
    private ExploreCommunityComponentService communityComponentService;
    @Mock
    private ExploreActivityFeedService activityFeedService;

    private ExplorePageAppService service;

    @BeforeEach
    void setUp() {
        service = new ExplorePageAppService(pageRepository, channelRepository, operationRepository,
                contentService, communityComponentService, activityFeedService,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("活动列表配置缺省化为 ADAPTIVE_GRID/4 列/maxItems=10，不落任何条目")
    void 活动列表缺省配置() {
        stubDraft();

        service.save(cmd(List.of(component(ExploreComponentType.ACTIVITY_FEED, 10, Map.of()))));

        ArgumentCaptor<ExplorePageComponent> captor = ArgumentCaptor.forClass(ExplorePageComponent.class);
        verify(pageRepository).insertComponent(captor.capture());
        Map<String, Object> config = captor.getValue().getConfig();
        assertEquals("ADAPTIVE_GRID", config.get("style"));
        assertEquals(4, config.get("columns"));
        assertEquals(10, config.get("maxItems"));
        assertFalse(config.containsKey("sort"));
        assertFalse(config.containsKey("groupType"));
        verify(pageRepository, never()).insertItem(any());
    }

    @Test
    @DisplayName("活动列表配置矩阵：样式/列数/首屏条数取值合法且非网格样式剥离列数")
    void 活动列表配置矩阵() {
        stubDraft();

        service.save(cmd(List.of(
                component(ExploreComponentType.ACTIVITY_FEED, 10,
                        Map.of("title", " 热门活动 ", "style", "ADAPTIVE_GRID", "columns", 2,
                                "maxItems", 20)),
                component(ExploreComponentType.ACTIVITY_FEED, 20,
                        Map.of("style", "horizontal_scroll", "columns", 3, "maxItems", 6)),
                component(ExploreComponentType.ACTIVITY_FEED, 30,
                        Map.of("style", "IMAGE_TEXT_LIST", "maxItems", 1)))));

        ArgumentCaptor<ExplorePageComponent> captor = ArgumentCaptor.forClass(ExplorePageComponent.class);
        verify(pageRepository, times(3)).insertComponent(captor.capture());
        List<ExplorePageComponent> inserted = captor.getAllValues();

        Map<String, Object> grid = inserted.get(0).getConfig();
        assertEquals("热门活动", grid.get("title"));
        assertEquals("ADAPTIVE_GRID", grid.get("style"));
        assertEquals(2, grid.get("columns"));
        assertEquals(20, grid.get("maxItems"));

        Map<String, Object> horizontal = inserted.get(1).getConfig();
        assertEquals("HORIZONTAL_SCROLL", horizontal.get("style"));
        assertFalse(horizontal.containsKey("columns"));
        assertEquals(6, horizontal.get("maxItems"));

        Map<String, Object> list = inserted.get(2).getConfig();
        assertEquals("IMAGE_TEXT_LIST", list.get("style"));
        assertFalse(list.containsKey("columns"));
        assertEquals(1, list.get("maxItems"));
    }

    @Test
    @DisplayName("活动列表配置非法取值返回 105009，不静默纠正")
    void 活动列表配置非法() {
        stubDraft();

        assertInvalid(Map.of("style", "CAROUSEL"));
        assertInvalid(Map.of("columns", 5));
        assertInvalid(Map.of("columns", 1));
        assertInvalid(Map.of("maxItems", 0));
        assertInvalid(Map.of("maxItems", 21));
        assertInvalid(Map.of("maxItems", "abc"));
        assertInvalid(Map.of("title", "标题超过六十四字XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX"));
    }

    @Test
    @DisplayName("活动列表携带条目返回 105009，不静默丢弃")
    void 活动列表禁止条目() {
        stubDraft();

        ExplorePageSaveCmd.Item item = ExplorePageSaveCmd.Item.builder()
                .itemType("CARD")
                .refId("cd_01")
                .refRevisionId("cdr_01")
                .sortNo(10)
                .build();
        ExplorePageSaveCmd.Component component = ExplorePageSaveCmd.Component.builder()
                .type("ACTIVITY_FEED")
                .sortNo(10)
                .config(Map.of())
                .items(List.of(item))
                .build();

        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.save(cmd(List.of(component))));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
        verify(pageRepository, never()).insertItem(any());
    }

    @Test
    @DisplayName("五类组件混排保存，活动列表不产生条目行")
    void 五类组件混排() {
        stubDraft();

        List<ExplorePageSaveCmd.Component> components = new ArrayList<>();
        components.add(component(ExploreComponentType.CARD_GRID, 10, Map.of("style", "CAROUSEL")));
        components.add(component(ExploreComponentType.ARTICLE_FEED, 20, Map.of()));
        components.add(component(ExploreComponentType.COMMUNITY_FEED, 30, Map.of("sort", "hot")));
        components.add(component(ExploreComponentType.COMMUNITY_GROUP, 40, Map.of()));
        components.add(component(ExploreComponentType.ACTIVITY_FEED, 50, Map.of("maxItems", 8)));

        service.save(cmd(components));

        ArgumentCaptor<ExplorePageComponent> captor = ArgumentCaptor.forClass(ExplorePageComponent.class);
        verify(pageRepository, times(5)).insertComponent(captor.capture());
        List<ExplorePageComponent> inserted = captor.getAllValues();
        assertEquals(ExploreComponentType.ACTIVITY_FEED, inserted.get(4).getComponentType());
        assertEquals(50, inserted.get(4).getSortNo());
        assertEquals(8, inserted.get(4).getConfig().get("maxItems"));
        verify(pageRepository, never()).insertItem(any());
    }

    @Test
    @DisplayName("每页组件上限 20 对活动列表同样生效")
    void 组件数量上限() {
        stubDraft();

        List<ExplorePageSaveCmd.Component> components = new ArrayList<>();
        for (int index = 0; index < 21; index++) {
            components.add(component(ExploreComponentType.ACTIVITY_FEED, index * 10, Map.of()));
        }

        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.save(cmd(components)));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
        verify(pageRepository, never()).insertComponent(any());
    }

    @Test
    @DisplayName("手机预览对活动列表组件实时读取，与首页契约同构")
    @SuppressWarnings("unchecked")
    void 预览实时读取活动列表() {
        ExplorePage draft = ExplorePage.draft("pd_01", CHANNEL, "tester", NOW);
        lenient().when(pageRepository.findById("pd_01")).thenReturn(Optional.of(draft));
        lenient().when(channelRepository.findByCode(CHANNEL)).thenReturn(Optional.of(
                ExploreChannel.builder().channelCode(CHANNEL).name("推荐").build()));
        when(contentService.load("pd_01")).thenReturn(List.of(new net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreComponentData(
                ExplorePageComponent.builder()
                        .componentId("ecp_activity")
                        .pageId("pd_01")
                        .componentType(ExploreComponentType.ACTIVITY_FEED)
                        .sortNo(10)
                        .config(Map.of("maxItems", 5))
                        .build(), List.of())));
        when(activityFeedService.firstScreen(any())).thenReturn(ExploreComponentView.builder()
                .type("ACTIVITY_FEED")
                .componentId("ecp_activity")
                .sortNo(10)
                .items(List.of())
                .emitHasMore(true)
                .total(0L)
                .page(0)
                .size(5)
                .build());

        ExplorePageView view = service.preview("pd_01");

        assertTrue(view.isPreview());
        assertEquals(1, view.getComponents().size());
        assertEquals("ACTIVITY_FEED", view.getComponents().get(0).getType());
        assertEquals(0L, view.getComponents().get(0).getTotal().longValue());
        verify(activityFeedService).firstScreen(any());

        Map<String, Object> componentView = (Map<String, Object>)
                ((List<?>) view.toView().get("components")).get(0);
        assertEquals(false, componentView.get("hasMore"));
    }

    private void assertInvalid(Map<String, Object> config) {
        ExplorePageSaveCmd.Component component = ExplorePageSaveCmd.Component.builder()
                .type("ACTIVITY_FEED")
                .sortNo(10)
                .config(config)
                .items(List.of())
                .build();
        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.save(cmd(List.of(component))));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
    }

    private void stubDraft() {
        lenient().when(channelRepository.findByCode(CHANNEL)).thenReturn(Optional.of(
                ExploreChannel.builder().channelCode(CHANNEL).build()));
        ExplorePage draft = ExplorePage.draft("pd_01", CHANNEL, "tester", NOW);
        lenient().when(pageRepository.findDraftForUpdate(CHANNEL)).thenReturn(Optional.of(draft));
        lenient().when(pageRepository.updateDraft(any(), eq(draft.getLockVersion()))).thenReturn(1);
        lenient().when(pageRepository.findDraft(CHANNEL)).thenReturn(Optional.of(draft));
        lenient().when(contentService.load("pd_01")).thenReturn(List.of());
    }

    private ExplorePageSaveCmd cmd(List<ExplorePageSaveCmd.Component> components) {
        return ExplorePageSaveCmd.builder()
                .channelCode(CHANNEL)
                .lockVersion(0)
                .operator("tester")
                .components(components)
                .build();
    }

    private ExplorePageSaveCmd.Component component(ExploreComponentType type, int sortNo,
                                                   Map<String, Object> config) {
        return ExplorePageSaveCmd.Component.builder()
                .type(type.name())
                .sortNo(sortNo)
                .config(config)
                .items(List.of())
                .build();
    }
}
