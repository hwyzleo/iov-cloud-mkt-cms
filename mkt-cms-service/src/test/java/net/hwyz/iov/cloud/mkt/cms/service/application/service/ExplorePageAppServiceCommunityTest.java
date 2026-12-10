package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExplorePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageComponent;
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
 * 探索页社区组件编排校验测试（MKT-CMS-DSN-CR-007 §20.2 / AT-033）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("页面编排 - 社区组件配置与零条目")
class ExplorePageAppServiceCommunityTest {

    private static final String CHANNEL = "RECOMMEND";

    private static final Instant NOW = Instant.parse("2026-12-08T02:00:00Z");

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
    @DisplayName("社区组件配置按受控 Schema 规范化且不落条目")
    void 社区组件配置规范化() {
        stubDraft();

        service.save(cmd(List.of(
                component(ExploreComponentType.COMMUNITY_FEED, 10,
                        Map.of("sort", "HOT", "style", "CAROUSEL", "title", " 社区热帖 ")),
                component(ExploreComponentType.COMMUNITY_GROUP, 20,
                        Map.of("groupType", "car_friend", "columns", 3)))));

        ArgumentCaptor<ExplorePageComponent> captor = ArgumentCaptor.forClass(ExplorePageComponent.class);
        verify(pageRepository, org.mockito.Mockito.times(2)).insertComponent(captor.capture());
        List<ExplorePageComponent> inserted = captor.getAllValues();

        Map<String, Object> feedConfig = inserted.get(0).getConfig();
        assertEquals("hot", feedConfig.get("sort"));
        assertEquals("社区热帖", feedConfig.get("title"));
        assertFalse(feedConfig.containsKey("style"));

        Map<String, Object> groupConfig = inserted.get(1).getConfig();
        assertEquals("CAR_FRIEND", groupConfig.get("groupType"));
        assertEquals("ADAPTIVE_GRID", groupConfig.get("style"));
        assertEquals(3, groupConfig.get("columns"));

        verify(pageRepository, never()).insertItem(any());
    }

    @Test
    @DisplayName("社区组件携带条目返回 105009，不静默丢弃")
    void 社区组件禁止条目() {
        stubDraft();

        ExplorePageSaveCmd.Item item = ExplorePageSaveCmd.Item.builder()
                .itemType("ARTICLE")
                .refId("ar_01")
                .refRevisionId("arv_01")
                .sortNo(10)
                .build();
        ExplorePageSaveCmd.Component component = ExplorePageSaveCmd.Component.builder()
                .type("COMMUNITY_FEED")
                .sortNo(10)
                .config(Map.of())
                .items(List.of(item))
                .build();

        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.save(cmd(List.of(component))));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("社区组件配置非法取值返回 105009")
    void 社区组件配置非法() {
        stubDraft();

        assertInvalid("COMMUNITY_FEED", Map.of("sort", "random"));
        assertInvalid("COMMUNITY_GROUP", Map.of("groupType", "PRIVATE"));
        assertInvalid("COMMUNITY_GROUP", Map.of("style", "CAROUSEL"));
        assertInvalid("COMMUNITY_GROUP", Map.of("columns", 5));
    }

    @Test
    @DisplayName("社区群组非网格样式移除 columns")
    void 非网格样式移除列数() {
        stubDraft();

        service.save(cmd(List.of(component(ExploreComponentType.COMMUNITY_GROUP, 10,
                Map.of("style", "HORIZONTAL_SCROLL", "columns", 4)))));

        ArgumentCaptor<ExplorePageComponent> captor = ArgumentCaptor.forClass(ExplorePageComponent.class);
        verify(pageRepository).insertComponent(captor.capture());
        Map<String, Object> config = captor.getValue().getConfig();
        assertEquals("HORIZONTAL_SCROLL", config.get("style"));
        assertFalse(config.containsKey("columns"));
    }

    private void assertInvalid(String type, Map<String, Object> config) {
        ExplorePageSaveCmd.Component component = ExplorePageSaveCmd.Component.builder()
                .type(type)
                .sortNo(10)
                .config(config)
                .items(List.of())
                .build();
        ExploreException exception = assertThrows(ExploreException.class,
                () -> service.save(cmd(List.of(component))));
        assertEquals(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, exception.getErrorCode());
    }

    private void stubDraft() {
        org.mockito.Mockito.lenient().when(channelRepository.findByCode(CHANNEL))
                .thenReturn(Optional.of(net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreChannel
                        .builder().channelCode(CHANNEL).build()));
        ExplorePage draft = ExplorePage.draft("pd_01", CHANNEL, "tester", NOW);
        org.mockito.Mockito.lenient().when(pageRepository.findDraftForUpdate(CHANNEL))
                .thenReturn(Optional.of(draft));
        org.mockito.Mockito.lenient().when(pageRepository.updateDraft(any(), eq(draft.getLockVersion())))
                .thenReturn(1);
        org.mockito.Mockito.lenient().when(pageRepository.findDraft(CHANNEL))
                .thenReturn(Optional.of(draft));
        org.mockito.Mockito.lenient().when(contentService.load("pd_01")).thenReturn(List.of());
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
