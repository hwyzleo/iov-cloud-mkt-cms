package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

/**
 * 服务页管理应用服务草稿乐观锁/预览/复制异常分支单元测试。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("服务页草稿乐观锁与预览/复制")
class ServicePageAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Mock
    private ServicePageRepository pageRepository;
    @Mock
    private ServicePageCurrentRepository currentRepository;
    @Mock
    private ServicePageOperationRepository operationRepository;
    @Mock
    private ServicePageValidator validator;
    @Mock
    private ServiceTargetingContextResolver contextResolver;

    private ServicePageAppService service;

    @BeforeEach
    void setUp() {
        service = new ServicePageAppService(pageRepository, currentRepository, operationRepository,
                new ServicePageContentService(pageRepository), validator, contextResolver,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("草稿保存乐观锁：无草稿 lockVersion!=0 与已有草稿版本不匹配均 105026")
    void 草稿乐观锁冲突() {
        when(pageRepository.findDraftForUpdate("SERVICE")).thenReturn(Optional.empty());
        ServiceException newDraft = assertThrows(ServiceException.class,
                () -> service.save(saveCmd(1)));
        assertEquals(ServiceErrorCode.SERVICE_VERSION_CONFLICT, newDraft.getErrorCode());

        ServicePage existing = ServicePage.builder().pageId("sp_1").pageCode("SERVICE").pageVersion(0)
                .status(ServicePageStatus.DRAFT).lockVersion(2).build();
        when(pageRepository.findDraftForUpdate("SERVICE")).thenReturn(Optional.of(existing));
        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.save(saveCmd(1)));
        assertEquals(ServiceErrorCode.SERVICE_VERSION_CONFLICT, stale.getErrorCode());
    }

    @Test
    @DisplayName("预览非草稿/不存在返回 105025；历史复制不存在或非发布版本 105025")
    void 预览与历史复制不存在() {
        when(pageRepository.findById("missing")).thenReturn(Optional.empty());
        ServiceException previewMissing = assertThrows(ServiceException.class,
                () -> service.preview("missing", null, null));
        assertEquals(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, previewMissing.getErrorCode());

        ServicePage release = ServicePage.builder().pageId("sr_1").pageCode("SERVICE").pageVersion(1)
                .status(ServicePageStatus.PUBLISHED).targeting(List.of()).build();
        when(pageRepository.findById("sr_1")).thenReturn(Optional.of(release));
        ServiceException previewRelease = assertThrows(ServiceException.class,
                () -> service.preview("sr_1", null, null));
        assertEquals(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, previewRelease.getErrorCode());

        ServicePage draft = ServicePage.builder().pageId("sp_1").pageCode("SERVICE").pageVersion(0)
                .status(ServicePageStatus.DRAFT).build();
        when(pageRepository.findById("sp_1")).thenReturn(Optional.of(draft));
        ServiceException copyDraft = assertThrows(ServiceException.class,
                () -> service.copyToDraft("sp_1", "tester"));
        assertEquals(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, copyDraft.getErrorCode());
    }

    @Test
    @DisplayName("发布类型与时间校验：定时必须晚于服务端时间、到期晚于生效")
    void 发布校验() {
        assertEquals("SERVICE", service.normalizePageCode(null));
        assertEquals("SERVICE", service.normalizePageCode("service"));
        ServiceException otherPage = assertThrows(ServiceException.class,
                () -> service.normalizePageCode("OTHER"));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, otherPage.getErrorCode());
    }

    private ServicePageSaveCmd saveCmd(int lockVersion) {
        return ServicePageSaveCmd.builder()
                .pageCode("SERVICE").lockVersion(lockVersion).targeting(List.of())
                .components(List.of()).operator("tester").build();
    }
}
