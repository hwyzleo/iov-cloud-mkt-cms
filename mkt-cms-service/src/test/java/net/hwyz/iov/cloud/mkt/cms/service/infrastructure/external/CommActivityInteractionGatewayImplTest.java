package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.external;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCounts;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityInteractionCountsResult;
import net.hwyz.iov.cloud.mkt.comm.api.service.InteractionService;
import net.hwyz.iov.cloud.mkt.comm.api.vo.response.InteractionCountResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 活动互动计数网关测试（MKT-CMS-DSN-CR-008 / AT-038）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("活动互动计数网关")
class CommActivityInteractionGatewayImplTest {

    @Mock
    private InteractionService interactionService;

    @Test
    @DisplayName("空集合短路不发起远程调用")
    void emptyShortCircuit() {
        CommActivityInteractionGatewayImpl gateway = new CommActivityInteractionGatewayImpl(interactionService);
        ActivityInteractionCountsResult result = gateway.counts(List.of());
        assertTrue(result.isAvailable());
        assertTrue(result.getCounts().isEmpty());
        verify(interactionService, never()).counts(eq("ACTIVITY"), anyList());
    }

    @Test
    @DisplayName("超过 200 条按批分片，去重保序并补零")
    void chunkingAndZeroFill() {
        List<String> ids = new ArrayList<>();
        for (int index = 0; index < 205; index++) {
            ids.add("act_" + index);
        }
        when(interactionService.counts(eq("ACTIVITY"), anyList())).thenAnswer(invocation -> {
            List<String> batch = invocation.getArgument(1);
            List<InteractionCountResponse> response = new ArrayList<>();
            for (String id : batch) {
                response.add(InteractionCountResponse.builder()
                        .bizId(id).likeCount(2L).commentCount(1L).build());
            }
            return response;
        });

        CommActivityInteractionGatewayImpl gateway = new CommActivityInteractionGatewayImpl(interactionService);
        ActivityInteractionCountsResult result = gateway.counts(ids);
        assertTrue(result.isAvailable());
        assertEquals(205, result.getCounts().size());
        assertEquals(2L, result.getCounts().get("act_0").getLikeCount());

        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(interactionService, times(2)).counts(eq("ACTIVITY"), captor.capture());
        assertEquals(200, captor.getAllValues().get(0).size());
        assertEquals(5, captor.getAllValues().get(1).size());
    }

    @Test
    @DisplayName("服务可用但目标缺失时按 0 返回")
    void missingTargetFallsBackToZero() {
        when(interactionService.counts(eq("ACTIVITY"), anyList())).thenReturn(List.of());
        CommActivityInteractionGatewayImpl gateway = new CommActivityInteractionGatewayImpl(interactionService);
        ActivityInteractionCountsResult result = gateway.counts(List.of("act_1"));
        assertTrue(result.isAvailable());
        assertEquals(0L, result.getCounts().get("act_1").getLikeCount());
    }

    @Test
    @DisplayName("远程异常返回不可用标记，不伪装 0")
    void failureReturnsUnavailable() {
        when(interactionService.counts(eq("ACTIVITY"), anyList()))
                .thenThrow(new IllegalStateException("mkt-comm down"));
        CommActivityInteractionGatewayImpl gateway = new CommActivityInteractionGatewayImpl(interactionService);
        ActivityInteractionCountsResult result = gateway.counts(List.of("act_1"));
        assertFalse(result.isAvailable());
        assertTrue(result.getCounts().isEmpty());
        assertEquals(false, result.getCounts().containsKey("act_1"));
    }

    @Test
    @DisplayName("返回空结构按不可用降级")
    void nullResponseIsUnavailable() {
        when(interactionService.counts(eq("ACTIVITY"), anyList())).thenReturn(null);
        CommActivityInteractionGatewayImpl gateway = new CommActivityInteractionGatewayImpl(interactionService);
        assertFalse(gateway.counts(List.of("act_1")).isAvailable());
    }

    @Test
    @DisplayName("计数映射保留服务端返回值")
    void mapsCounts() {
        when(interactionService.counts(eq("ACTIVITY"), anyList())).thenReturn(List.of(
                InteractionCountResponse.builder().bizId("act_1").likeCount(7L).commentCount(4L).build()));
        CommActivityInteractionGatewayImpl gateway = new CommActivityInteractionGatewayImpl(interactionService);
        ActivityInteractionCounts counts = gateway.counts(List.of("act_1")).getCounts().get("act_1");
        assertEquals(7L, counts.getLikeCount());
        assertEquals(4L, counts.getCommentCount());
    }
}
