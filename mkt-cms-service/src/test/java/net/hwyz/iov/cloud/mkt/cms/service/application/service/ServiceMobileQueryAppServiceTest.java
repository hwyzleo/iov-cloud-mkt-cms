package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageCurrent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 服务页手机只读查询单元测试（定向命中/默认兜底/视图契约/异常映射）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("服务页手机当前页查询与定向求值")
class ServiceMobileQueryAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    @Mock
    private ServicePageRepository pageRepository;
    @Mock
    private ServicePageCurrentRepository currentRepository;
    @Mock
    private ServiceTargetingContextResolver contextResolver;

    private ServiceMobileQueryAppService service;

    @BeforeEach
    void setUp() {
        ServicePageContentService contentService = new ServicePageContentService(pageRepository);
        service = new ServiceMobileQueryAppService(pageRepository, currentRepository, contentService,
                contextResolver, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("无当前指针或当前版本未生效返回 105025")
    void 无当前有效页面() {
        when(currentRepository.find("SERVICE")).thenReturn(Optional.empty());
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.current(ServiceTargetingContext.empty()));
        assertEquals(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, missing.getErrorCode());

        when(currentRepository.find("SERVICE")).thenReturn(Optional.of(ServicePageCurrent.builder()
                .pageCode("SERVICE").releaseId("sr_1").lockVersion(0).build()));
        when(pageRepository.findById("sr_1")).thenReturn(Optional.of(page("sr_1", 1,
                ServicePageStatus.PUBLISHED, List.of(), NOW.minusSeconds(60), null)));
        when(pageRepository.listComponents("sr_1")).thenReturn(List.of());
        // 未过期且有当前指针：应正常命中
        ServicePageView view = service.current(ServiceTargetingContext.empty());
        assertEquals("sr_1", view.getReleaseId());

        when(pageRepository.findById("sr_1")).thenReturn(Optional.of(page("sr_1", 1,
                ServicePageStatus.PUBLISHED, List.of(), NOW.minusSeconds(60), NOW.minusSeconds(1))));
        ServiceException expired = assertThrows(ServiceException.class,
                () -> service.current(ServiceTargetingContext.empty()));
        assertEquals(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, expired.getErrorCode());
    }

    @Test
    @DisplayName("定向版本命中时返回命中版本；不命中/无上下文回退默认版本且不跨身份")
    void 定向命中与默认兜底() {
        List<Map<String, Object>> targeting = List.of(Map.of(
                "dimension", "AB_BUCKET", "operator", "EQ", "values", List.of("7")));
        ServicePage defaultRelease = page("sr_default", 1, ServicePageStatus.PUBLISHED,
                List.of(), NOW.minusSeconds(600), null);
        ServicePage targetedRelease = page("sr_targeted", 2, ServicePageStatus.PUBLISHED,
                targeting, NOW.minusSeconds(300), null);
        when(currentRepository.find("SERVICE")).thenReturn(Optional.of(ServicePageCurrent.builder()
                .pageCode("SERVICE").releaseId("sr_targeted").lockVersion(2).build()));
        when(pageRepository.findById("sr_targeted")).thenReturn(Optional.of(targetedRelease));
        when(pageRepository.findPublishedReleases("SERVICE")).thenReturn(List.of(targetedRelease, defaultRelease));
        stubContent("sr_default", List.of());
        stubContent("sr_targeted", List.of());

        ServiceTargetingContext hitContext = ServiceTargetingContext.builder().login(false).abBucket("7").build();
        ServicePageView hit = service.current(hitContext);
        assertEquals("sr_targeted", hit.getReleaseId());
        assertTrue(hit.toView().get("components") instanceof List<?>);

        ServiceTargetingContext missContext = ServiceTargetingContext.builder().login(false).abBucket("8").build();
        ServicePageView fallback = service.current(missContext);
        assertEquals("sr_default", fallback.getReleaseId());

        ServiceTargetingContext noContext = ServiceTargetingContext.empty();
        assertEquals("sr_default", service.current(noContext).getReleaseId());
    }

    @Test
    @DisplayName("定向版本不命中且无默认版本返回 105030；数据库/求值异常返回 105030")
    void 无法安全回退映射105030() {
        ServicePage targetedRelease = page("sr_targeted", 1, ServicePageStatus.PUBLISHED,
                List.of(Map.of("dimension", "LOGIN", "operator", "EQ", "values", List.of("true"))),
                NOW.minusSeconds(60), null);
        when(currentRepository.find("SERVICE")).thenReturn(Optional.of(ServicePageCurrent.builder()
                .pageCode("SERVICE").releaseId("sr_targeted").lockVersion(1).build()));
        when(pageRepository.findById("sr_targeted")).thenReturn(Optional.of(targetedRelease));
        when(pageRepository.findPublishedReleases("SERVICE")).thenReturn(List.of(targetedRelease));
        ServiceException missingDefault = assertThrows(ServiceException.class,
                () -> service.current(ServiceTargetingContext.empty()));
        assertEquals(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE, missingDefault.getErrorCode());

        when(currentRepository.find("SERVICE")).thenThrow(new IllegalStateException("db down"));
        ServiceException unavailable = assertThrows(ServiceException.class,
                () -> service.current(ServiceTargetingContext.empty()));
        assertEquals(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE, unavailable.getErrorCode());
    }

    @Test
    @DisplayName("手机响应：只下发 visible 与命中条目，不下发 conditions/targeting；BANNER/NOTICE 契约")
    void 视图契约与条件过滤() {
        List<Map<String, Object>> componentConditions = List.of(Map.of(
                "dimension", "OWNER_BOUND", "operator", "EQ", "values", List.of("true")));
        ServicePageComponent grid = ServicePageComponent.builder()
                .componentId("sc_grid").pageId("sr_1").componentType(ServiceComponentType.SERVICE_GRID)
                .sortNo(10).config(new LinkedHashMap<>(Map.of("titleKey", "convenient_service", "columns", 4)))
                .conditions(componentConditions).build();
        ServicePageItem visibleItem = gridItem("si_1", "roadside_assistance", 10, List.of());
        ServicePageItem conditionalItem = gridItem("si_2", "edit", 20, List.of(
                Map.of("dimension", "LOGIN", "operator", "EQ", "values", List.of("true"))));
        ServicePageComponent banner = ServicePageComponent.builder()
                .componentId("sc_banner").pageId("sr_1").componentType(ServiceComponentType.SERVICE_BANNER)
                .sortNo(20).config(new LinkedHashMap<>(Map.of("titleKey", "vehicle_service", "intervalSeconds", 5)))
                .conditions(List.of()).build();
        ServicePageItem bannerItem = bannerItem("si_3", "edit", 10, "https://assets.example/b.png");
        ServicePageComponent notice = ServicePageComponent.builder()
                .componentId("sc_notice").pageId("sr_1").componentType(ServiceComponentType.SERVICE_NOTICE)
                .sortNo(30).config(new LinkedHashMap<>(Map.of("titleKey", "service_notice_title",
                        "bodyKey", "service_notice_body")))
                .conditions(List.of()).build();

        ServicePage release = page("sr_1", 1, ServicePageStatus.PUBLISHED, List.of(), NOW.minusSeconds(60), null);
        when(currentRepository.find("SERVICE")).thenReturn(Optional.of(ServicePageCurrent.builder()
                .pageCode("SERVICE").releaseId("sr_1").lockVersion(1).build()));
        when(pageRepository.findById("sr_1")).thenReturn(Optional.of(release));
        when(pageRepository.listComponents("sr_1")).thenReturn(List.of(grid, banner, notice));
        when(pageRepository.listItems("sc_grid")).thenReturn(List.of(visibleItem, conditionalItem));
        when(pageRepository.listItems("sc_banner")).thenReturn(List.of(bannerItem));
        when(pageRepository.listItems("sc_notice")).thenReturn(List.of());

        ServiceTargetingContext context = ServiceTargetingContext.builder()
                .login(false).ownerBound(false).build();
        Map<String, Object> view = service.current(context).toView();
        String json = net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceJson.write(view);
        assertFalse(json.contains("conditions"));
        assertFalse(json.contains("targeting"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> components = (List<Map<String, Object>>) view.get("components");
        Map<String, Object> gridView = components.get(0);
        assertEquals("SERVICE_GRID", gridView.get("type"));
        assertEquals(false, gridView.get("visible"));
        assertEquals(4, gridView.get("columns"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> gridItems = (List<Map<String, Object>>) gridView.get("items");
        // 条目条件 LOGIN=true 未命中被过滤，仅剩无条件条目
        assertEquals(1, gridItems.size());
        assertEquals("si_1", gridItems.get(0).get("itemId"));

        Map<String, Object> bannerView = components.get(1);
        assertEquals("SERVICE_BANNER", bannerView.get("type"));
        assertEquals(5, bannerView.get("intervalSeconds"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> bannerItems = (List<Map<String, Object>>) bannerView.get("items");
        assertEquals("https://assets.example/b.png", bannerItems.get(0).get("imageUrl"));
        assertEquals(Map.of("type", "NONE"), bannerItems.get(0).get("target"));

        Map<String, Object> noticeView = components.get(2);
        assertEquals("SERVICE_NOTICE", noticeView.get("type"));
        assertEquals("service_notice_body", noticeView.get("bodyKey"));
        assertEquals(List.of(), noticeView.get("items"));
        assertEquals(true, noticeView.get("visible"));

        ServiceTargetingContext loginContext = ServiceTargetingContext.builder()
                .login(true).ownerBound(true).build();
        Map<String, Object> visibleView = service.current(loginContext).toView();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> visibleComponents = (List<Map<String, Object>>) visibleView.get("components");
        assertEquals(true, visibleComponents.get(0).get("visible"));
        assertEquals(2, ((List<?>) visibleComponents.get(0).get("items")).size());
    }

    private void stubContent(String pageId, List<ServicePageComponent> components) {
        when(pageRepository.listComponents(pageId)).thenReturn(components);
        for (ServicePageComponent component : components) {
            when(pageRepository.listItems(component.getComponentId())).thenReturn(List.of());
        }
    }

    private ServicePage page(String pageId, int version, ServicePageStatus status,
                             List<Map<String, Object>> targeting, Instant effectiveAt, Instant expireAt) {
        return ServicePage.builder()
                .pageId(pageId).pageCode("SERVICE").pageVersion(version).status(status)
                .targeting(targeting).contentHash("hash")
                .effectiveAt(effectiveAt).expireAt(expireAt)
                .publishedAt(NOW.minusSeconds(60)).publishedBy("tester")
                .lockVersion(0).build();
    }

    private ServicePageItem gridItem(String itemId, String entryKey, int sortNo,
                                     List<Map<String, Object>> conditions) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("entryKey", entryKey);
        snapshot.put("titleKey", entryKey);
        snapshot.put("subtitleKey", null);
        snapshot.put("icon", Map.of("kind", "RESOURCE_KEY", "value", entryKey));
        snapshot.put("target", Map.of("type", "NONE"));
        snapshot.put("badge", null);
        snapshot.put("loginRequired", false);
        return ServicePageItem.builder()
                .itemId(itemId).componentId("sc_grid").entryKey(entryKey).titleKey(entryKey)
                .iconKind(ServiceIconKind.RESOURCE_KEY).iconValue(entryKey)
                .target(ServiceTarget.none()).conditions(conditions).sortNo(sortNo)
                .displaySnapshot(snapshot).contentHash("ih").build();
    }

    private ServicePageItem bannerItem(String itemId, String entryKey, int sortNo, String imageUrl) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("entryKey", entryKey);
        snapshot.put("titleKey", entryKey);
        snapshot.put("imageUrl", imageUrl);
        snapshot.put("target", Map.of("type", "NONE"));
        return ServicePageItem.builder()
                .itemId(itemId).componentId("sc_banner").entryKey(entryKey).titleKey(entryKey)
                .target(ServiceTarget.none()).conditions(List.of()).sortNo(sortNo)
                .displaySnapshot(snapshot).contentHash("ih2").build();
    }
}
