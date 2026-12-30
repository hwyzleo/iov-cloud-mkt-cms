package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePagePublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageCurrent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceConditionValidator;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceMediaValidator;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.NativeRouteProperties;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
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
import java.util.HashSet;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 服务页发布事务对 SERVICE_AFTER_SALES 的二次校验、物化与调度路径测试
 * （MKT-CMS-DSN-CR-016 §9 / AT-056 / AT-057）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("发布事务 - SERVICE_AFTER_SALES 二次校验与物化")
class ServicePublishTxServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final String OPERATOR = "tester";
    private static final String IMAGE_URL = "https://assets.example/after-sales.png";

    @Mock
    private ServicePageRepository pageRepository;
    @Mock
    private ServicePageCurrentRepository currentRepository;
    @Mock
    private ServicePageOperationRepository operationRepository;
    @Mock
    private ServicePageContentService contentService;

    private ServicePageValidator validator;
    private ServicePublishTxService publishTxService;

    @BeforeEach
    void setUp() {
        ServiceProperties properties = new ServiceProperties();
        properties.setAllowedAssetHosts(List.of("assets.example"));
        properties.setAllowedH5Origins(List.of("https://h5.example"));
        NativeRouteProperties nativeProperties = new NativeRouteProperties();
        nativeProperties.setRouteCodes(List.of("service.aftersales.store"));
        nativeProperties.setParamKeys(List.of("dealershipCode"));
        ServiceMediaValidator media = new ServiceMediaValidator(
                new HashSet<>(properties.getAllowedAssetHosts()),
                new HashSet<>(properties.getAllowedH5Origins()),
                new HashSet<>(nativeProperties.getRouteCodes()),
                new HashSet<>(nativeProperties.getParamKeys()),
                new HashSet<>(properties.getAllowedResourceKeys()));
        ServiceConditionValidator conditions = new ServiceConditionValidator(
                new HashSet<>(properties.getRegionCodes()), properties.getTargeting().getBucketCount());
        validator = new ServicePageValidator(properties, media, conditions);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        publishTxService = new ServicePublishTxService(pageRepository, currentRepository,
                operationRepository, contentService, validator, clock);
    }

    @Test
    @DisplayName("立即发布：二次校验通过、物化售后配置与空 items、切换指针并写审计")
    void 立即发布物化售后组件配置() {
        Map<String, Object> afterSalesConfig = new LinkedHashMap<>();
        afterSalesConfig.put("titleKey", "");
        afterSalesConfig.put("imageUrl", IMAGE_URL);
        afterSalesConfig.put("visible", false);
        afterSalesConfig.put("radiusMeters", 8000);
        afterSalesConfig.put("imageTarget", Map.of("type", "H5", "url", "https://h5.example/after-sales/image"));
        afterSalesConfig.put("storeTarget", Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", Map.of("dealershipCode", "D001")));
        afterSalesConfig.put("bookingTarget", Map.of("type", "NONE"));
        afterSalesConfig.put("moreTarget", Map.of("type", "NONE"));
        ServicePageValidator.ValidatedContent validated = validator.validateAndBuild("sp_1", "SERVICE",
                null, List.of(gridComponent(), afterSalesComponent(afterSalesConfig)), OPERATOR, NOW);
        ServicePage draft = draft();
        when(pageRepository.findByRequestId("req-1")).thenReturn(Optional.empty());
        when(currentRepository.lock("SERVICE")).thenReturn(Optional.of(
                ServicePageCurrent.builder().pageCode("SERVICE").releaseId(null).lockVersion(0).build()));
        when(pageRepository.findScheduled("SERVICE")).thenReturn(Optional.empty());
        when(pageRepository.findDraftForUpdate("SERVICE")).thenReturn(Optional.of(draft));
        when(contentService.load("sp_1")).thenReturn(validated.components());
        when(pageRepository.maxPageVersion("SERVICE")).thenReturn(0);
        when(currentRepository.switchPointer(eq("SERVICE"), eq(0), anyString(), eq(NOW))).thenReturn(1);

        ServicePage release = publishTxService.publish(immediateCmd("req-1"), "hash-1");

        assertEquals(ServicePageStatus.PUBLISHED, release.getStatus());
        assertEquals(1, release.getPageVersion());
        assertEquals(validated.contentHash(), release.getContentHash());
        verify(currentRepository).switchPointer("SERVICE", 0, release.getPageId(), NOW);
        verify(pageRepository).insert(release);
        ArgumentCaptor<ServicePageComponent> componentCaptor =
                ArgumentCaptor.forClass(ServicePageComponent.class);
        verify(pageRepository, times(2)).insertComponent(componentCaptor.capture());
        ServicePageComponent afterSales = componentCaptor.getAllValues().stream()
                .filter(c -> c.getComponentType() == ServiceComponentType.SERVICE_AFTER_SALES)
                .findFirst().orElseThrow();
        assertEquals(release.getPageId(), afterSales.getPageId());
        assertEquals(40, afterSales.getSortNo());
        assertEquals("", afterSales.getConfig().get("titleKey"));
        assertEquals(afterSalesConfig.get("imageUrl"), afterSales.getConfig().get("imageUrl"));
        assertEquals(false, afterSales.getConfig().get("visible"));
        assertEquals(8000, afterSales.getConfig().get("radiusMeters"));
        assertEquals(Map.of("type", "H5", "url", "https://h5.example/after-sales/image"),
                afterSales.getConfig().get("imageTarget"));
        assertEquals(Map.of("type", "NATIVE", "routeCode", "service.aftersales.store",
                "params", Map.of("dealershipCode", "D001")), afterSales.getConfig().get("storeTarget"));
        assertFalse(afterSales.getConfig().containsKey("sortNo"));
        ArgumentCaptor<ServicePageItem> itemCaptor = ArgumentCaptor.forClass(ServicePageItem.class);
        verify(pageRepository).insertItem(itemCaptor.capture());
        assertEquals("roadside_assistance", itemCaptor.getValue().getEntryKey());
        verify(operationRepository).insert(any());
    }

    @Test
    @DisplayName("定时发布：复用既有调度事务，不切换当前指针，售后配置仍物化")
    void 定时发布不切指针() {
        ServicePageValidator.ValidatedContent validated = validator.validateAndBuild("sp_1", "SERVICE",
                null, List.of(gridComponent(), afterSalesComponent(Map.of("imageUrl", IMAGE_URL))),
                OPERATOR, NOW);
        ServicePage draft = draft();
        when(pageRepository.findByRequestId("req-sched")).thenReturn(Optional.empty());
        when(currentRepository.lock("SERVICE")).thenReturn(Optional.of(
                ServicePageCurrent.builder().pageCode("SERVICE").releaseId(null).lockVersion(0).build()));
        when(pageRepository.findScheduled("SERVICE")).thenReturn(Optional.empty());
        when(pageRepository.findDraftForUpdate("SERVICE")).thenReturn(Optional.of(draft));
        when(contentService.load("sp_1")).thenReturn(validated.components());
        when(pageRepository.maxPageVersion("SERVICE")).thenReturn(0);

        ServicePagePublishCmd cmd = ServicePagePublishCmd.builder()
                .pageCode("SERVICE").requestId("req-sched").expectedReleaseId(null).lockVersion(1)
                .publishType("SCHEDULED").effectiveAt(NOW.plusSeconds(3600))
                .operator(OPERATOR).build();
        ServicePage release = publishTxService.publish(cmd, "hash-sched");

        assertEquals(ServicePageStatus.SCHEDULED, release.getStatus());
        verify(currentRepository, never()).switchPointer(anyString(), anyInt(), anyString(), any());
        ArgumentCaptor<ServicePageComponent> componentCaptor =
                ArgumentCaptor.forClass(ServicePageComponent.class);
        verify(pageRepository, times(2)).insertComponent(componentCaptor.capture());
        ServicePageComponent afterSales = componentCaptor.getAllValues().stream()
                .filter(c -> c.getComponentType() == ServiceComponentType.SERVICE_AFTER_SALES)
                .findFirst().orElseThrow();
        assertEquals("service_after_sales_title", afterSales.getConfig().get("titleKey"));
        assertEquals(5000, afterSales.getConfig().get("radiusMeters"));
        assertEquals(true, afterSales.getConfig().get("visible"));
        assertEquals(Map.of("type", "NONE"), afterSales.getConfig().get("imageTarget"));
    }

    @Test
    @DisplayName("发布前二次校验：历史非法售后配置（非法 imageUrl/未知字段）返回 105024 且整体不写入")
    void 发布二次校验拦截历史非法售后配置() {
        ServicePageValidator.ValidatedContent validated = validator.validateAndBuild("sp_1", "SERVICE",
                null, List.of(gridComponent(), afterSalesComponent(Map.of("imageUrl", IMAGE_URL))),
                OPERATOR, NOW);
        ServiceComponentData storedAfterSales = validated.components().stream()
                .filter(c -> c.getComponent().getComponentType() == ServiceComponentType.SERVICE_AFTER_SALES)
                .findFirst().orElseThrow();
        Map<String, Object> corruptConfig = new LinkedHashMap<>(storedAfterSales.getComponent().getConfig());
        corruptConfig.put("titleKey", "foo");
        corruptConfig.put("imageUrl", "http://assets.example/bad.png");
        corruptConfig.put("sortNo", 40);
        ServiceComponentData corrupt = new ServiceComponentData(
                storedAfterSales.getComponent().toBuilder().config(corruptConfig).build(), List.of());
        ServicePage draft = draft();
        when(pageRepository.findByRequestId("req-bad")).thenReturn(Optional.empty());
        when(currentRepository.lock("SERVICE")).thenReturn(Optional.of(
                ServicePageCurrent.builder().pageCode("SERVICE").releaseId(null).lockVersion(0).build()));
        when(pageRepository.findScheduled("SERVICE")).thenReturn(Optional.empty());
        when(pageRepository.findDraftForUpdate("SERVICE")).thenReturn(Optional.of(draft));
        when(contentService.load("sp_1")).thenReturn(List.of(validated.components().get(0), corrupt));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> publishTxService.publish(immediateCmd("req-bad"), "hash-bad"));
        assertEquals(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, exception.getErrorCode());
        verify(pageRepository, never()).insert(any(ServicePage.class));
        verify(pageRepository, never()).insertComponent(any());
        verify(pageRepository, never()).insertItem(any());
        verify(currentRepository, never()).switchPointer(anyString(), anyInt(), anyString(), any());
        verify(operationRepository, never()).insert(any());
    }

    private ServicePage draft() {
        return ServicePage.builder().pageId("sp_1").pageCode("SERVICE").pageVersion(0)
                .status(ServicePageStatus.DRAFT).targeting(List.of()).lockVersion(1).build();
    }

    private ServicePagePublishCmd immediateCmd(String requestId) {
        return ServicePagePublishCmd.builder()
                .pageCode("SERVICE").requestId(requestId).expectedReleaseId(null).lockVersion(1)
                .publishType("IMMEDIATE").operator(OPERATOR).build();
    }

    private ServicePageSaveCmd.Component afterSalesComponent(Map<String, Object> config) {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_AFTER_SALES").sortNo(40).config(config).build();
    }

    private ServicePageSaveCmd.Component gridComponent() {
        return ServicePageSaveCmd.Component.builder()
                .type("SERVICE_GRID").sortNo(10)
                .config(Map.of("titleKey", "convenient_service", "columns", 4))
                .items(List.of(ServicePageSaveCmd.Item.builder()
                        .entryKey("roadside_assistance").titleKey("roadside_assistance").sortNo(10)
                        .icon(ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY)
                                .value("roadside_assistance").build())
                        .target(ServiceTarget.none()).build()))
                .build();
    }
}
