package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExplorePublishType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreSourceType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ExploreProperties;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.NativeRouteProperties;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 探索页管理元数据应用服务。
 * <p>
 * MKT-CMS-DSN-CR-003 §6.1 / MKT-CMS-DSN-CR-006 §19.4：下发组件、来源/目标类型、卡片样式、
 * 资源白名单、routeCode、约束和契约版本；
 * 管理端不得硬编码白名单或取值范围。
 *
 * @author hwyz_leo
 */
@Service
@RequiredArgsConstructor
public class ExploreMetadataAppService {

    private final ExploreProperties properties;

    private final NativeRouteProperties nativeRouteProperties;

    /**
     * 元数据
     *
     * @return 元数据视图
     */
    public Map<String, Object> metadata() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("schemaVersion", 1);
        view.put("componentTypes", names(ExploreComponentType.values()));
        view.put("sourceTypes", names(ExploreSourceType.values()));
        view.put("targetTypes", names(ExploreTargetType.values()));
        // 管理端可选的目标类型：排除只读生成的 POST / GROUP（MKT-CMS-DSN-CR-007 §20.7）
        view.put("configurableTargetTypes", java.util.Arrays.stream(ExploreTargetType.values())
                .filter(type -> !type.readOnlyGenerated())
                .map(Enum::name)
                .collect(Collectors.toList()));
        view.put("publishTypes", names(ExplorePublishType.values()));
        view.put("assetHosts", sorted(properties.getAllowedAssetHosts()));
        view.put("h5Origins", sorted(properties.getAllowedH5Origins()));
        view.put("nativeRouteCodes", sorted(nativeRouteProperties.getRouteCodes()));
        view.put("nativeParamKeys", sorted(nativeRouteProperties.getParamKeys()));
        view.put("imageMimeTypes", List.of("image/jpeg", "image/png", "image/webp"));
        view.put("cardStyles", List.of("CAROUSEL", "ADAPTIVE_GRID", "HORIZONTAL_SCROLL", "IMAGE_TEXT_LIST"));
        view.put("articleImageLayouts", List.of("SINGLE", "TWO_COLUMNS", "ONE_LARGE_TWO_SMALL",
                "TWO_BY_TWO", "THREE_COLUMNS", "NINE_GRID_WITH_COUNT"));

        Map<String, Object> constraints = new LinkedHashMap<>();
        constraints.put("maxTitleLength", 255);
        constraints.put("maxSummaryLength", 1024);
        constraints.put("maxPageComponents", 20);
        constraints.put("maxArticleImages", 9);
        constraints.put("maxCardImages", 9);
        constraints.put("cardColumns", List.of(2, 3, 4));
        constraints.put("feedPageSizeDefault", properties.getFeedPageSizeDefault());
        constraints.put("feedPageSizeMax", properties.getFeedPageSizeMax());
        // 社区动态组件（MKT-CMS-DSN-CR-007 §20.7）
        constraints.put("communityFeedSorts", List.of("latest", "hot"));
        constraints.put("communityGroupTypes", List.of("CAR_FRIEND", "INTEREST"));
        constraints.put("communityGroupStyles", List.of("ADAPTIVE_GRID", "HORIZONTAL_SCROLL",
                "IMAGE_TEXT_LIST"));
        constraints.put("communityGroupColumns", List.of(2, 3, 4));
        constraints.put("communityFeedPageSizeDefault", properties.getFeedPageSizeDefault());
        constraints.put("communityFeedPageSizeMax", properties.getFeedPageSizeMax());
        // 活动列表组件（MKT-CMS-DSN-CR-009 §22.7 / D-028）
        constraints.put("activityFeedStyles", List.of("ADAPTIVE_GRID", "HORIZONTAL_SCROLL",
                "IMAGE_TEXT_LIST"));
        constraints.put("activityFeedColumns", List.of(2, 3, 4));
        constraints.put("activityFeedMaxItemsDefault", ExploreActivityFeedService.MAX_ITEMS_DEFAULT);
        constraints.put("activityFeedMaxItemsMax", ExploreActivityFeedService.MAX_ITEMS_MAX);
        constraints.put("itemTimeRule", "endAt 必须晚于 startAt；endAt 不含");
        view.put("constraints", constraints);
        return view;
    }

    private List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).collect(Collectors.toList());
    }

    private List<String> sorted(List<String> values) {
        return values == null ? List.of() : values.stream()
                .filter(value -> value != null && !value.trim().isEmpty())
                .sorted()
                .collect(Collectors.toList());
    }
}
