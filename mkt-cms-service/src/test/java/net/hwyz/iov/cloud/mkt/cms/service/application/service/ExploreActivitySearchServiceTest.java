package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchActivityItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ActivityInteractionGateway;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 探索页聚合搜索活动域装配测试（MKT-CMS-DSN-CR-011 §25.1.3 / AT-050）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("聚合搜索活动域 - 关键词检索、分页、展示状态与计数降级")
class ExploreActivitySearchServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T02:00:00Z");

    @Mock
    private ActivityRepository activityRepository;

    @Mock
    private ActivityInteractionGateway interactionGateway;

    private ExploreActivitySearchService service;

    @BeforeEach
    void setUp() {
        service = new ExploreActivitySearchService(activityRepository, interactionGateway,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("关键词与物理分页下推仓储，条目含封面/时间/展示状态与互动计数")
    void 活动域装配() {
        when(activityRepository.countSearchVisible("星舰", NOW)).thenReturn(12L);
        when(activityRepository.findSearchVisiblePage("星舰", NOW, 0L, 10)).thenReturn(List.of(
                revision("a1", "r1", "星舰上海站", NOW.plusSeconds(3600), NOW.plusSeconds(7200)),
                revision("a2", "r2", "星舰北京站", NOW.minusSeconds(600), NOW.plusSeconds(3600))));
        when(activityRepository.findImages(any())).thenReturn(Map.of(
                "r1", List.of(ActivityImage.builder().url("https://assets.example/a1.png")
                        .width(1200).height(600).mime("image/png").size(1024L).build()),
                "r2", List.of()));
        when(interactionGateway.counts(any())).thenReturn(ActivityInteractionCountsResult.available(Map.of(
                "a1", new ActivityInteractionCounts("a1", 7L, 3L),
                "a2", new ActivityInteractionCounts("a2", 1L, 0L))));

        ExploreSearchPage<ExploreSearchActivityItem> page = service.search("星舰", 0, 10);

        assertEquals(12L, page.getTotal());
        assertEquals(0, page.getPage());
        assertEquals(10, page.getSize());
        assertTrue(page.isHasMore());
        assertFalse(page.isUnavailable());
        assertEquals(2, page.getItems().size());
        ExploreSearchActivityItem first = page.getItems().get(0);
        assertEquals("a1", first.getActivityId());
        assertEquals("星舰上海站", first.getTitle());
        assertEquals("UPCOMING", first.getPhase());
        assertEquals("https://assets.example/a1.png", first.getCover().get("url"));
        assertEquals(7L, first.getLikeCount());
        assertFalse(first.isInteractionsUnavailable());
        assertEquals("ONGOING", page.getItems().get(1).getPhase());
        assertNull(page.getItems().get(1).getCover());
    }

    @Test
    @DisplayName("互动计数不可用：likeCount/commentCount 为 null 且 interactionsUnavailable=true，不伪造 0")
    void 计数降级() {
        when(activityRepository.countSearchVisible("星舰", NOW)).thenReturn(1L);
        when(activityRepository.findSearchVisiblePage("星舰", NOW, 0L, 10)).thenReturn(List.of(
                revision("a1", "r1", "星舰上海站", NOW.plusSeconds(3600), NOW.plusSeconds(7200))));
        when(activityRepository.findImages(any())).thenReturn(Map.of());
        when(interactionGateway.counts(any())).thenReturn(ActivityInteractionCountsResult.unavailable());

        ExploreSearchPage<ExploreSearchActivityItem> page = service.search("星舰", 0, 10);

        ExploreSearchActivityItem item = page.getItems().get(0);
        assertNull(item.getLikeCount());
        assertNull(item.getCommentCount());
        assertTrue(item.isInteractionsUnavailable());
        assertFalse(page.isUnavailable());
    }

    @Test
    @DisplayName("真无结果：total=0、items 空、不查明细、unavailable=false")
    void 真无结果() {
        when(activityRepository.countSearchVisible("星舰", NOW)).thenReturn(0L);

        ExploreSearchPage<ExploreSearchActivityItem> page = service.search("星舰", 0, 10);

        assertEquals(0L, page.getTotal());
        assertTrue(page.getItems().isEmpty());
        assertFalse(page.isHasMore());
        assertFalse(page.isUnavailable());
        verify(activityRepository, never()).findSearchVisiblePage(anyString(), any(), anyLong(), anyInt());
    }

    private ActivityRevision revision(String activityId, String revisionId, String title,
                                      Instant startAt, Instant endAt) {
        return ActivityRevision.builder()
                .activityId(activityId)
                .revisionId(revisionId)
                .title(title)
                .summary("简介")
                .regionText("上海")
                .startAt(startAt)
                .endAt(endAt)
                .build();
    }
}
