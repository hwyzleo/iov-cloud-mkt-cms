package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ExploreProperties;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.NativeRouteProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 探索页元数据下发测试（MKT-CMS-DSN-CR-007 §20.7 / AT-033）。
 *
 * @author hwyz_leo
 */
@DisplayName("探索页元数据 - 社区组件类型与只读目标类型")
class ExploreMetadataAppServiceTest {

    private final ExploreMetadataAppService service =
            new ExploreMetadataAppService(new ExploreProperties(), new NativeRouteProperties());

    @Test
    @DisplayName("下发社区组件类型、社区约束与目标类型区分")
    @SuppressWarnings("unchecked")
    void 社区元数据() {
        Map<String, Object> metadata = service.metadata();

        List<String> componentTypes = (List<String>) metadata.get("componentTypes");
        assertTrue(componentTypes.contains("COMMUNITY_FEED"));
        assertTrue(componentTypes.contains("COMMUNITY_GROUP"));
        assertTrue(componentTypes.contains("CARD_GRID"));
        assertTrue(componentTypes.contains("ARTICLE_FEED"));

        List<String> targetTypes = (List<String>) metadata.get("targetTypes");
        assertTrue(targetTypes.contains("POST"));
        assertTrue(targetTypes.contains("GROUP"));

        List<String> configurable = (List<String>) metadata.get("configurableTargetTypes");
        assertEquals(List.of("ARTICLE", "CARD", "ACTIVITY", "H5", "NATIVE"), configurable);
        assertFalse(configurable.contains("POST"));
        assertFalse(configurable.contains("GROUP"));

        Map<String, Object> constraints = (Map<String, Object>) metadata.get("constraints");
        assertEquals(List.of("latest", "hot"), constraints.get("communityFeedSorts"));
        assertEquals(List.of("CAR_FRIEND", "INTEREST"), constraints.get("communityGroupTypes"));
        assertEquals(List.of("ADAPTIVE_GRID", "HORIZONTAL_SCROLL", "IMAGE_TEXT_LIST"),
                constraints.get("communityGroupStyles"));
        assertEquals(List.of(2, 3, 4), constraints.get("communityGroupColumns"));
        assertEquals(10, constraints.get("communityFeedPageSizeDefault"));
        assertEquals(20, constraints.get("communityFeedPageSizeMax"));
    }

    @Test
    @DisplayName("下发活动列表组件类型与受控配置约束（MKT-CMS-DSN-CR-009 §22.7）")
    @SuppressWarnings("unchecked")
    void 活动列表元数据() {
        Map<String, Object> metadata = service.metadata();

        List<String> componentTypes = (List<String>) metadata.get("componentTypes");
        assertTrue(componentTypes.contains("ACTIVITY_FEED"));
        assertEquals(List.of("CARD_GRID", "ARTICLE_FEED", "COMMUNITY_FEED", "COMMUNITY_GROUP",
                "ACTIVITY_FEED"), componentTypes);

        List<String> configurable = (List<String>) metadata.get("configurableTargetTypes");
        assertTrue(configurable.contains("ACTIVITY"));

        Map<String, Object> constraints = (Map<String, Object>) metadata.get("constraints");
        assertEquals(List.of("ADAPTIVE_GRID", "HORIZONTAL_SCROLL", "IMAGE_TEXT_LIST"),
                constraints.get("activityFeedStyles"));
        assertEquals(List.of(2, 3, 4), constraints.get("activityFeedColumns"));
        assertEquals(10, constraints.get("activityFeedMaxItemsDefault"));
        assertEquals(20, constraints.get("activityFeedMaxItemsMax"));
    }

    @Test
    @DisplayName("NATIVE 路由白名单由全局配置统一下发")
    @SuppressWarnings("unchecked")
    void 全局NATIVE白名单() {
        NativeRouteProperties nativeProperties = new NativeRouteProperties();
        nativeProperties.setRouteCodes(List.of("marketing.index", "service.aftersales.storeList"));
        nativeProperties.setParamKeys(List.of("dealershipCode"));
        Map<String, Object> metadata = new ExploreMetadataAppService(new ExploreProperties(), nativeProperties)
                .metadata();
        assertEquals(List.of("marketing.index", "service.aftersales.storeList"),
                metadata.get("nativeRouteCodes"));
        assertEquals(List.of("dealershipCode"), metadata.get("nativeParamKeys"));
    }
}
