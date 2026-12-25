package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePagePublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePublishResult;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 服务页发布编排、幂等与并发分支单元测试（AT-051 / AT-052）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("服务页发布编排与幂等分支")
class ServicePublishAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Mock
    private ServicePageRepository pageRepository;
    @Mock
    private ServicePageContentService contentService;
    @Mock
    private ServicePublishTxService publishTxService;
    @Mock
    private ServiceScheduleTxService scheduleTxService;
    @Mock
    private ServicePageValidator validator;
    @Mock
    private ServiceTargetingContextResolver contextResolver;
    @Mock
    private ServicePageOperationRepository operationRepository;
    @Mock
    private ServicePageCurrentRepository currentRepository;

    private ServicePageAppService pageAppService;
    private ServicePublishAppService publishAppService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        pageAppService = new ServicePageAppService(pageRepository, currentRepository, operationRepository,
                contentService, validator, contextResolver, clock);
        publishAppService = new ServicePublishAppService(pageRepository, contentService,
                publishTxService, scheduleTxService, pageAppService);
    }

    @Test
    @DisplayName("发布命令成功并返回版本")
    void 发布成功() {
        ServicePage draft = draft();
        when(pageRepository.findDraft("SERVICE")).thenReturn(Optional.of(draft));
        ServicePage release = ServicePage.builder().pageId("sr_1").pageCode("SERVICE")
                .pageVersion(1).status(ServicePageStatus.PUBLISHED).requestId("req-1").build();
        when(publishTxService.publish(any(), anyString())).thenReturn(release);

        ServicePublishResult result = publishAppService.publish(cmd("req-1", "IMMEDIATE", null, null));
        assertNotNull(result);
        assertEquals("sr_1", result.getPage().getPageId());
    }

    @Test
    @DisplayName("同 requestId 并发重试：同哈希返回胜出结果，异哈希 105028，重试耗尽 105030")
    void 并发与幂等分支() {
        ServicePage draft = draft();
        when(pageRepository.findDraft("SERVICE")).thenReturn(Optional.of(draft));
        // 同 requestId 异命令（命令字段不一致）-> 105028
        ServicePage conflicting = ServicePage.builder().pageId("sr_conflict").pageCode("SERVICE")
                .pageVersion(1).status(ServicePageStatus.PUBLISHED).requestId("req-dup")
                .expectedReleaseId("er_other").requestHash("mismatch").build();
        when(pageRepository.findByRequestId("req-dup")).thenReturn(Optional.of(conflicting));
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> publishAppService.publish(cmd("req-dup", "IMMEDIATE", null, null)));
        assertEquals(ServiceErrorCode.SERVICE_IDEMPOTENCY_CONFLICT, conflict.getErrorCode());

        // 同命令重试（字段一致，即使草稿/指针已变化）直接返回既有结果
        ServicePage same = ServicePage.builder().pageId("sr_same").pageCode("SERVICE")
                .pageVersion(1).status(ServicePageStatus.PUBLISHED).requestId("req-same")
                .requestHash(cmdHash("SERVICE", 1, null, "IMMEDIATE", null, null)).build();
        when(pageRepository.findByRequestId("req-same")).thenReturn(Optional.of(same));
        ServicePublishResult replay = publishAppService.publish(cmd("req-same", "IMMEDIATE", null, null));
        assertEquals("sr_same", replay.getPage().getPageId());

        // 并发竞争落败后按同哈希返回胜出结果（预检查为空，事务内唯一键冲突后重读）
        AtomicReference<String> hashRef = new AtomicReference<>();
        java.util.concurrent.atomic.AtomicInteger lookups = new java.util.concurrent.atomic.AtomicInteger();
        ServicePage sameRace = ServicePage.builder().pageId("sr_race").pageCode("SERVICE")
                .pageVersion(1).status(ServicePageStatus.PUBLISHED).requestId("req-race").build();
        when(pageRepository.findByRequestId("req-race")).thenAnswer(invocation -> {
            if (lookups.getAndIncrement() == 0) {
                return Optional.empty();
            }
            return Optional.of(sameRace.toBuilder().requestHash(hashRef.get()).build());
        });
        when(publishTxService.publish(any(), anyString())).thenAnswer(invocation -> {
            hashRef.set(invocation.getArgument(1));
            throw new DataIntegrityViolationException("duplicate request_id");
        });
        ServicePublishResult race = publishAppService.publish(cmd("req-race", "IMMEDIATE", null, null));
        assertEquals("sr_race", race.getPage().getPageId());

        // 重试耗尽映射 105030
        when(pageRepository.findByRequestId("req-retry")).thenReturn(Optional.empty());
        ServiceException exhausted = assertThrows(ServiceException.class,
                () -> publishAppService.publish(cmd("req-retry", "IMMEDIATE", null, null)));
        assertEquals(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE, exhausted.getErrorCode());
    }

    @Test
    @DisplayName("参数与时间校验：lockVersion 必填、发布类型/时间非法 105024")
    void 参数与时间校验() {
        assertThrows(ServiceException.class, () -> publishAppService.publish(ServicePagePublishCmd.builder()
                .pageCode("SERVICE").requestId("req").expectedReleaseId(null).lockVersion(null)
                .publishType("IMMEDIATE").operator("tester").build()));
        assertThrows(ServiceException.class, () -> publishAppService.publish(ServicePagePublishCmd.builder()
                .pageCode("SERVICE").requestId("req").lockVersion(1)
                .publishType("UNKNOWN").operator("tester").build()));
        assertThrows(ServiceException.class, () -> publishAppService.publish(cmd(
                "req-past", "SCHEDULED", NOW.minusSeconds(1), null)));
        assertThrows(ServiceException.class, () -> publishAppService.publish(cmd(
                "req-expire", "SCHEDULED", NOW.plusSeconds(60), NOW.plusSeconds(30))));
        assertThrows(ServiceException.class, () -> publishAppService.publish(cmd(
                "req-future-immediate", "IMMEDIATE", NOW.plusSeconds(60), null)));
        assertThrows(ServiceException.class, () -> publishAppService.publish(cmd(
                "req-non-service", "IMMEDIATE", null, null, "OTHER")));
    }

    @Test
    @DisplayName("取消定时与立即下线委派调度事务；操作人缺失 105024")
    void 取消定时与下线() {
        ServicePage canceled = ServicePage.builder().pageId("sr_2").pageCode("SERVICE").pageVersion(2)
                .status(ServicePageStatus.CANCELED).build();
        when(scheduleTxService.cancelSchedule("SERVICE", "tester")).thenReturn(canceled);
        assertEquals("sr_2", publishAppService.cancelSchedule("SERVICE", "tester").getPageId());

        ServicePage offline = ServicePage.builder().pageId("sr_1").pageCode("SERVICE").pageVersion(1)
                .status(ServicePageStatus.OFFLINE).build();
        when(scheduleTxService.offline("SERVICE", "tester", 3, "req-off")).thenReturn(offline);
        assertEquals("sr_1", publishAppService.offline("SERVICE", "tester", 3, "req-off").getPageId());
        verify(scheduleTxService).offline("SERVICE", "tester", 3, "req-off");

        assertThrows(ServiceException.class, () -> publishAppService.cancelSchedule("SERVICE", " "));
        assertThrows(ServiceException.class, () -> publishAppService.offline("SERVICE", null, null, null));
    }

    private String cmdHash(String pageCode, int lockVersion, String expectedReleaseId,
                           String publishType, Instant effectiveAt, Instant expireAt) {
        java.util.Map<String, Object> root = new java.util.LinkedHashMap<>();
        root.put("pageCode", pageCode);
        root.put("lockVersion", lockVersion);
        root.put("publishType", publishType);
        root.put("effectiveAt", effectiveAt == null ? null
                : java.time.format.DateTimeFormatter.ISO_INSTANT.format(effectiveAt));
        root.put("expireAt", expireAt == null ? null
                : java.time.format.DateTimeFormatter.ISO_INSTANT.format(expireAt));
        root.put("expectedReleaseId", expectedReleaseId);
        return net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256.ofUtf8(
                net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceJson.write(root));
    }

    private ServicePage draft() {
        return ServicePage.builder().pageId("sp_1").pageCode("SERVICE").pageVersion(0)
                .status(ServicePageStatus.DRAFT).targeting(List.of()).lockVersion(1).build();
    }

    private ServicePagePublishCmd cmd(String requestId, String publishType, Instant effectiveAt,
                                      Instant expireAt) {
        return cmd(requestId, publishType, effectiveAt, expireAt, "SERVICE");
    }

    private ServicePagePublishCmd cmd(String requestId, String publishType, Instant effectiveAt,
                                      Instant expireAt, String pageCode) {
        return ServicePagePublishCmd.builder()
                .pageCode(pageCode).requestId(requestId).expectedReleaseId(null).lockVersion(1)
                .publishType(publishType).effectiveAt(effectiveAt).expireAt(expireAt)
                .operator("tester").build();
    }
}
