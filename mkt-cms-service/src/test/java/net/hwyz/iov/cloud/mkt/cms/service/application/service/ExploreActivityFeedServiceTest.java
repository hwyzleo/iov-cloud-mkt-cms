package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreComponentView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExplorePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ActivityInteractionGateway;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 探索页活动列表组件装配测试（MKT-CMS-DSN-CR-009 §22.4 / §22.5 / AT-041、AT-042）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("活动列表组件 - 实时读取、页码分页与计数降级")
class ExploreActivityFeedServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-10T02:00:00Z");

    @Mock
    private ActivityRepository activityRepository;

    @Mock
    private ActivityInteractionGateway interactionGateway;

    private ExploreActivityFeedService service;

    @BeforeEach
    void setUp() {
        service = new ExploreActivityFeedService(activityRepository, interactionGateway,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("首屏按受控配置组装条目：标题/摘要/封面/地区/时间/展示状态/计数/ACTIVITY 目标")
    @SuppressWarnings("unchecked")
    void 首屏条目契约() {
        stubVisible(2L, List.of(
                revision("act_1", "arv_1", "未开始活动", "UPCOMING-SUMMARY",
                        NOW.plusSeconds(3600), NOW.plusSeconds(7200)),
                revision("act_2", "arv_2", "进行中活动", null,
                        NOW.minusSeconds(3600), NOW.plusSeconds(3600))));
        when(activityRepository.findImages(any())).thenReturn(Map.of(
                "arv_1", List.of(ActivityImage.builder().url("https://assets.example/a.png")
                        .width(1200).height(600).mime("image/png").size(1024L).build()),
                "arv_2", List.of()));
        when(interactionGateway.counts(any())).thenReturn(ActivityInteractionCountsResult.available(Map.of(
                "act_1", new ActivityInteractionCounts("act_1", 7L, 3L),
                "act_2", new ActivityInteractionCounts("act_2", 1L, 0L))));

        ExploreComponentView view = service.firstScreen(component(Map.of("maxItems", 4)));

        assertEquals("ACTIVITY_FEED", view.getType());
        assertEquals(2L, view.getTotal().longValue());
        assertEquals(0, view.getPage().intValue());
        assertEquals(4, view.getSize().intValue());
        assertFalse(view.isUnavailable());
        assertFalse(view.isHasMore());
        List<Map<String, Object>> items = view.getItems();
        assertEquals(2, items.size());

        Map<String, Object> first = items.get(0);
        assertEquals("act_1", first.get("activityId"));
        assertEquals("未开始活动", first.get("title"));
        assertEquals("UPCOMING-SUMMARY", first.get("summary"));
        assertEquals("上海", first.get("regionText"));
        assertEquals("UPCOMING", first.get("phase"));
        assertEquals("2026-12-10T03:00:00Z", first.get("startAt"));
        assertEquals("2026-12-10T04:00:00Z", first.get("endAt"));
        assertEquals(Long.valueOf(7L), first.get("likeCount"));
        assertEquals(Long.valueOf(3L), first.get("commentCount"));
        assertEquals(false, first.get("interactionsUnavailable"));
        Map<String, Object> cover = (Map<String, Object>) first.get("cover");
        assertEquals("https://assets.example/a.png", cover.get("url"));
        Map<String, Object> target = (Map<String, Object>) first.get("target");
        assertEquals("ACTIVITY", target.get("type"));
        assertEquals("act_1", target.get("activityId"));

        Map<String, Object> second = items.get(1);
        assertEquals("ONGOING", second.get("phase"));
        assertNull(second.get("summary"));
        assertNull(second.get("cover"));
        assertEquals(false, second.get("interactionsUnavailable"));

        verify(activityRepository).countVisible(NOW);
        verify(activityRepository).findVisiblePage(NOW, 0L, 4);
        // 单次批量计数，无 N+1
        verify(interactionGateway).counts(any());
    }

    @Test
    @DisplayName("互动计数不可用时条目仍返回内容，计数为 null 且标记 interactionsUnavailable")
    void 计数降级() {
        stubVisible(1L, List.of(revision("act_1", "arv_1", "活动", null,
                NOW.minusSeconds(3600), NOW.plusSeconds(3600))));
        when(activityRepository.findImages(any())).thenReturn(Map.of());
        when(interactionGateway.counts(any())).thenReturn(ActivityInteractionCountsResult.unavailable());

        ExploreComponentView view = service.firstScreen(component(Map.of()));

        assertEquals(1, view.getItems().size());
        Map<String, Object> item = view.getItems().get(0);
        assertNull(item.get("likeCount"));
        assertNull(item.get("commentCount"));
        assertEquals(true, item.get("interactionsUnavailable"));
        assertEquals("活动", item.get("title"));
        // 列表本身无外部依赖，不因计数不可用而标记组件级 unavailable
        assertFalse(view.isUnavailable());
    }

    @Test
    @DisplayName("真实空列表返回 items=[] 与 hasMore=false，不标记 unavailable，且不发计数调用")
    void 空列表语义() {
        when(activityRepository.countVisible(NOW)).thenReturn(0L);

        ExploreComponentView view = service.firstScreen(component(Map.of()));

        assertEquals(List.of(), view.getItems());
        assertFalse(view.isHasMore());
        assertFalse(view.isUnavailable());
        assertEquals(0L, view.getTotal().longValue());
        verify(activityRepository, never()).findVisiblePage(any(), anyLong(), anyInt());
        verify(interactionGateway, never()).counts(any());
        // AC-117：空列表也显式输出 hasMore=false
        assertEquals(false, view.toView().get("hasMore"));
    }

    @Test
    @DisplayName("首屏条数受 maxItems 约束（缺省 10、上限 20），并据此计算 hasMore")
    void 首屏条数约束() {
        stubVisible(25L, List.of(
                revision("act_1", "arv_1", "活动一", null, NOW.minusSeconds(60), NOW.plusSeconds(3600)),
                revision("act_2", "arv_2", "活动二", null, NOW.minusSeconds(30), NOW.plusSeconds(3600))));
        when(activityRepository.findImages(any())).thenReturn(Map.of());
        when(interactionGateway.counts(any())).thenReturn(
                ActivityInteractionCountsResult.available(Map.of()));

        ExploreComponentView defaultView = service.firstScreen(component(Map.of()));
        assertEquals(10, defaultView.getSize().intValue());
        verify(activityRepository).findVisiblePage(NOW, 0L, 10);
        assertTrue(defaultView.isHasMore());

        ExploreComponentView clamped = service.firstScreen(component(Map.of("maxItems", 30)));
        assertEquals(20, clamped.getSize().intValue());
        verify(activityRepository).findVisiblePage(NOW, 0L, 20);
        assertEquals(Integer.valueOf(20), clamped.getConfig().get("maxItems"));
    }

    @Test
    @DisplayName("翻页使用页码物理分页：offset=page*size，返回 total/page/size/hasMore")
    void 页码物理分页() {
        when(activityRepository.countVisible(NOW)).thenReturn(23L);
        when(activityRepository.findVisiblePage(NOW, 20L, 10)).thenReturn(List.of(
                revision("act_21", "arv_21", "活动二十一", null,
                        NOW.minusSeconds(60), NOW.plusSeconds(3600))));
        when(activityRepository.findImages(any())).thenReturn(Map.of());
        when(interactionGateway.counts(any())).thenReturn(
                ActivityInteractionCountsResult.available(Map.of()));

        Map<String, Object> page = service.feedPage(component(Map.of("maxItems", 10)), "er_01", 2, 10);

        assertEquals("er_01", page.get("releaseId"));
        assertEquals(Long.valueOf(23L), page.get("total"));
        assertEquals(Integer.valueOf(2), page.get("page"));
        assertEquals(Integer.valueOf(10), page.get("size"));
        assertTrue((Boolean) page.get("hasMore"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) page.get("items");
        assertEquals(1, items.size());

        ArgumentCaptor<Long> offset = ArgumentCaptor.forClass(Long.class);
        verify(activityRepository).findVisiblePage(eq(NOW), offset.capture(), eq(10));
        assertEquals(20L, offset.getValue());
    }

    @Test
    @DisplayName("页码越界（offset 超出 total）返回空页且不再查库")
    void 页码越界() {
        when(activityRepository.countVisible(NOW)).thenReturn(5L);

        Map<String, Object> page = service.feedPage(component(Map.of()), "er_01", 3, 10);

        assertEquals(List.of(), page.get("items"));
        assertFalse((Boolean) page.get("hasMore"));
        assertEquals(Long.valueOf(5L), page.get("total"));
        verify(activityRepository, never()).findVisiblePage(any(), anyLong(), anyInt());
    }

    @Test
    @DisplayName("组件配置视图补齐缺省 style/columns/maxItems，非网格样式移除 columns")
    void 配置视图缺省与剥离() {
        assertEquals(Map.of("style", "ADAPTIVE_GRID", "columns", 4, "maxItems", 10),
                service.configOf(component(Map.of())));
        Map<String, Object> horizontal = service.configOf(
                component(Map.of("style", "HORIZONTAL_SCROLL", "columns", 3, "maxItems", 6)));
        assertEquals("HORIZONTAL_SCROLL", horizontal.get("style"));
        assertFalse(horizontal.containsKey("columns"));
        assertEquals(Integer.valueOf(6), horizontal.get("maxItems"));
    }

    private ExplorePageComponent component(Map<String, Object> config) {
        return ExplorePageComponent.builder()
                .componentId("ecp_activity")
                .pageId("er_01")
                .componentType(ExploreComponentType.ACTIVITY_FEED)
                .sortNo(10)
                .config(config)
                .build();
    }

    private ActivityRevision revision(String activityId, String revisionId, String title, String summary,
                                      Instant startAt, Instant endAt) {
        return ActivityRevision.builder()
                .revisionId(revisionId)
                .activityId(activityId)
                .revisionNo(1)
                .title(title)
                .summary(summary)
                .regionText("上海")
                .startAt(startAt)
                .endAt(endAt)
                .commentable(true)
                .likeable(true)
                .contentType("text/html; charset=utf-8")
                .body("<p>正文</p>")
                .contentHash("hash")
                .revisionStatus(ExploreRevisionStatus.PUBLISHED)
                .build();
    }

    private void stubVisible(long total, List<ActivityRevision> revisions) {
        when(activityRepository.countVisible(NOW)).thenReturn(total);
        when(activityRepository.findVisiblePage(eq(NOW), anyLong(), anyInt())).thenReturn(revisions);
    }
}
