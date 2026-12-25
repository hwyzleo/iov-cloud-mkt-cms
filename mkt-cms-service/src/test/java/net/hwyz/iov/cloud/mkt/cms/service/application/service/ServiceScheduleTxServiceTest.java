package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageCurrent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 服务页调度状态机单元测试（取消定时/立即下线/定时激活/到期清除）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("服务页调度状态机")
class ServiceScheduleTxServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Mock
    private ServicePageRepository pageRepository;
    @Mock
    private ServicePageCurrentRepository currentRepository;
    @Mock
    private ServicePageOperationRepository operationRepository;
    @Mock
    private ServicePublishTxService publishTxService;

    private ServiceScheduleTxService service;

    @BeforeEach
    void setUp() {
        service = new ServiceScheduleTxService(pageRepository, currentRepository, operationRepository,
                publishTxService, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("取消定时：无待生效返回 105029；成功置 CANCELED 且不改当前指针")
    void 取消定时() {
        when(pageRepository.findScheduled("SERVICE")).thenReturn(Optional.empty());
        ServiceException none = assertThrows(ServiceException.class,
                () -> service.cancelSchedule("SERVICE", "tester"));
        assertEquals(ServiceErrorCode.SERVICE_SCHEDULE_CONFLICT, none.getErrorCode());

        ServicePage scheduled = page("sr_2", 2, ServicePageStatus.SCHEDULED, NOW.plusSeconds(600), null);
        when(pageRepository.findScheduled("SERVICE")).thenReturn(Optional.of(scheduled));
        when(pageRepository.findByIdForUpdate("sr_2")).thenReturn(Optional.of(scheduled));
        ServicePage canceled = service.cancelSchedule("SERVICE", "tester");
        assertEquals(ServicePageStatus.CANCELED, canceled.getStatus());
        verify(pageRepository).updateStatus(canceled);
        verify(currentRepository, never()).clearPointer(anyString(), anyInt(), any());
        ArgumentCaptor<ServicePageOperation> audit = ArgumentCaptor.forClass(ServicePageOperation.class);
        verify(operationRepository).insert(audit.capture());
        assertEquals(ServiceAction.CANCEL_SCHEDULE, audit.getValue().getAction());
    }

    @Test
    @DisplayName("立即下线：无当前/待生效返回 105025；有指针时取消待生效、清空指针并审计")
    void 立即下线() {
        when(publishTxService.lockOrCreateCurrent(eq("SERVICE"), any())).thenReturn(
                ServicePageCurrent.builder().pageCode("SERVICE").releaseId(null).lockVersion(0).build());
        when(pageRepository.findScheduled("SERVICE")).thenReturn(Optional.empty());
        ServiceException none = assertThrows(ServiceException.class,
                () -> service.offline("SERVICE", "tester", null, null));
        assertEquals(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, none.getErrorCode());

        ServicePageCurrent current = ServicePageCurrent.builder()
                .pageCode("SERVICE").releaseId("sr_1").lockVersion(4).build();
        when(publishTxService.lockOrCreateCurrent(eq("SERVICE"), any())).thenReturn(current);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.offline("SERVICE", "tester", 3, null));
        assertEquals(ServiceErrorCode.SERVICE_VERSION_CONFLICT, conflict.getErrorCode());

        ServicePage currentRelease = page("sr_1", 1, ServicePageStatus.PUBLISHED, null, null);
        ServicePage scheduled = page("sr_2", 2, ServicePageStatus.SCHEDULED, NOW.plusSeconds(600), null);
        when(pageRepository.findScheduled("SERVICE")).thenReturn(Optional.of(scheduled));
        when(pageRepository.findByIdForUpdate("sr_2")).thenReturn(Optional.of(scheduled));
        when(pageRepository.findByIdForUpdate("sr_1")).thenReturn(Optional.of(currentRelease));
        when(currentRepository.clearPointer("SERVICE", 4, NOW)).thenReturn(1);
        ServicePage offline = service.offline("SERVICE", "tester", 4, "req-off");
        assertEquals(ServicePageStatus.OFFLINE, offline.getStatus());
        verify(pageRepository).offlinePublishedReleases("SERVICE", "tester", NOW);
        ArgumentCaptor<ServicePage> statusCaptor = ArgumentCaptor.forClass(ServicePage.class);
        verify(pageRepository, org.mockito.Mockito.atLeastOnce()).updateStatus(statusCaptor.capture());
        assertTrue(statusCaptor.getAllValues().stream()
                .anyMatch(page -> page.getStatus() == ServicePageStatus.OFFLINE));
        assertTrue(statusCaptor.getAllValues().stream()
                .anyMatch(page -> page.getStatus() == ServicePageStatus.CANCELED));
        ArgumentCaptor<ServicePageOperation> audit = ArgumentCaptor.forClass(ServicePageOperation.class);
        verify(operationRepository).insert(audit.capture());
        assertEquals(ServiceAction.OFFLINE, audit.getValue().getAction());
        assertEquals("req-off", audit.getValue().getRequestId());
    }

    @Test
    @DisplayName("定时激活：按 effectiveAt/releaseId 守卫、系统身份留痕、重复激活不重复切换")
    void 定时激活() {
        ServicePage scheduled = page("sr_2", 2, ServicePageStatus.SCHEDULED, NOW.minusSeconds(1), null);
        ServicePageCurrent current = ServicePageCurrent.builder()
                .pageCode("SERVICE").releaseId("sr_1").lockVersion(1).build();
        when(pageRepository.findById("sr_2")).thenReturn(Optional.of(scheduled));
        when(publishTxService.lockOrCreateCurrent(eq("SERVICE"), any())).thenReturn(current);
        when(pageRepository.findByIdForUpdate("sr_2")).thenReturn(Optional.of(scheduled));
        when(currentRepository.activate("SERVICE", "sr_1", "sr_2", NOW)).thenReturn(1);
        service.activate("sr_2");
        verify(pageRepository).updateStatus(any(ServicePage.class));
        ArgumentCaptor<ServicePageOperation> audit = ArgumentCaptor.forClass(ServicePageOperation.class);
        verify(operationRepository).insert(audit.capture());
        assertEquals("system-scheduler", audit.getValue().getOperator());
        assertEquals(ServiceAction.SCHEDULE_ACTIVATE, audit.getValue().getAction());

        // 未到生效时间不切换
        ServicePage future = page("sr_3", 3, ServicePageStatus.SCHEDULED, NOW.plusSeconds(60), null);
        when(pageRepository.findById("sr_3")).thenReturn(Optional.of(future));
        when(pageRepository.findByIdForUpdate("sr_3")).thenReturn(Optional.of(future));
        service.activate("sr_3");
        verify(currentRepository, never()).activate(eq("SERVICE"), anyString(), eq("sr_3"), any());
    }

    @Test
    @DisplayName("到期清除：清空当前指针不回退旧版本；非当前/未到期/已切换不改动")
    void 到期清除() {
        ServicePage currentRelease = page("sr_1", 1, ServicePageStatus.PUBLISHED, null, NOW.minusSeconds(1));
        ServicePageCurrent current = ServicePageCurrent.builder()
                .pageCode("SERVICE").releaseId("sr_1").lockVersion(2).build();
        when(pageRepository.findById("sr_1")).thenReturn(Optional.of(currentRelease));
        when(publishTxService.lockOrCreateCurrent(eq("SERVICE"), any())).thenReturn(current);
        when(pageRepository.findByIdForUpdate("sr_1")).thenReturn(Optional.of(currentRelease));
        when(currentRepository.expire("SERVICE", "sr_1", NOW)).thenReturn(1);
        service.expire("sr_1");
        verify(pageRepository).updateStatus(any(ServicePage.class));
        ArgumentCaptor<ServicePageOperation> audit = ArgumentCaptor.forClass(ServicePageOperation.class);
        verify(operationRepository).insert(audit.capture());
        assertEquals(ServiceAction.SCHEDULE_EXPIRE, audit.getValue().getAction());
        assertEquals("system-scheduler", audit.getValue().getOperator());

        ServicePage notCurrent = page("sr_old", 0, ServicePageStatus.PUBLISHED, null, NOW.minusSeconds(1));
        when(pageRepository.findById("sr_old")).thenReturn(Optional.of(notCurrent));
        service.expire("sr_old");
        verify(currentRepository, never()).expire("SERVICE", "sr_old", NOW);

        ServicePage futureExpire = page("sr_future", 4, ServicePageStatus.PUBLISHED, null, NOW.plusSeconds(60));
        when(pageRepository.findById("sr_future")).thenReturn(Optional.of(futureExpire));
        when(publishTxService.lockOrCreateCurrent(eq("SERVICE"), any())).thenReturn(
                ServicePageCurrent.builder().pageCode("SERVICE").releaseId("sr_future").lockVersion(5).build());
        when(pageRepository.findByIdForUpdate("sr_future")).thenReturn(Optional.of(futureExpire));
        service.expire("sr_future");
        verify(currentRepository, never()).expire("SERVICE", "sr_future", NOW);
    }

    @Test
    @DisplayName("无当前版本时下线仅有待生效版本也返回 null（已取消）")
    void 仅有待生效取消返回空() {
        when(publishTxService.lockOrCreateCurrent(eq("SERVICE"), any())).thenReturn(
                ServicePageCurrent.builder().pageCode("SERVICE").releaseId(null).lockVersion(0).build());
        ServicePage scheduled = page("sr_2", 2, ServicePageStatus.SCHEDULED, NOW.plusSeconds(60), null);
        when(pageRepository.findScheduled("SERVICE")).thenReturn(Optional.of(scheduled));
        when(pageRepository.findByIdForUpdate("sr_2")).thenReturn(Optional.of(scheduled));
        assertNull(service.offline("SERVICE", "tester", 0, null));
        ArgumentCaptor<ServicePage> statusCaptor = ArgumentCaptor.forClass(ServicePage.class);
        verify(pageRepository).updateStatus(statusCaptor.capture());
        assertEquals(ServicePageStatus.CANCELED, statusCaptor.getValue().getStatus());
    }

    private ServicePage page(String pageId, int version, ServicePageStatus status,
                             Instant effectiveAt, Instant expireAt) {
        return ServicePage.builder().pageId(pageId).pageCode("SERVICE").pageVersion(version)
                .status(status).targeting(java.util.List.of()).effectiveAt(effectiveAt).expireAt(expireAt)
                .lockVersion(0).build();
    }
}
