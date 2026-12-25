package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceConditionDimension;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceConditionOperator;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePublishType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 服务页管理元数据应用服务。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.7：下发组件类型、目标类型、图标资源 key、文案 key/entryKey 白名单、
 * 条件维度/运算符/约束、契约版本与组件/条目上限；供 MPT-UI 与契约测试使用，前端不得硬编码白名单。
 *
 * @author hwyz_leo
 */
@Service
@RequiredArgsConstructor
public class ServiceMetadataAppService {

    private final ServiceProperties properties;

    /**
     * 元数据
     *
     * @return 元数据视图
     */
    public Map<String, Object> metadata() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("schemaVersion", 1);
        view.put("contractVersion", "service-page-v1");
        view.put("pageCode", ServiceProperties.PAGE_CODE);
        view.put("componentTypes", names(ServiceComponentType.values()));
        view.put("targetTypes", names(ServiceTargetType.values()));
        view.put("publishTypes", names(ServicePublishType.values()));
        view.put("iconKinds", names(ServiceIconKind.values()));
        view.put("conditionDimensions", names(ServiceConditionDimension.values()));
        view.put("conditionOperators", names(ServiceConditionOperator.values()));
        view.put("requiredEntryKeys", List.of(ServiceProperties.REQUIRED_ENTRY_KEY));
        view.put("allowedEntryKeys", sorted(properties.getAllowedEntryKeys()));
        view.put("allowedTitleKeys", sorted(properties.getAllowedTitleKeys()));
        view.put("allowedSubtitleKeys", sorted(properties.getAllowedSubtitleKeys()));
        view.put("allowedBodyKeys", sorted(properties.getAllowedBodyKeys()));
        view.put("allowedResourceKeys", sorted(properties.getAllowedResourceKeys()));
        view.put("allowedAssetHosts", sorted(properties.getAllowedAssetHosts()));
        view.put("allowedH5Origins", sorted(properties.getAllowedH5Origins()));
        view.put("nativeRouteCodes", sorted(properties.getNativeRouteCodes()));
        view.put("nativeParamKeys", sorted(properties.getNativeParamKeys()));
        view.put("regionCodes", sorted(properties.getRegionCodes()));
        view.put("gridStyles", sorted(properties.getGridStyles()));
        view.put("gridPropKeys", sorted(properties.getGridPropKeys()));

        Map<String, Object> constraints = new LinkedHashMap<>();
        constraints.put("maxComponents", properties.getMaxComponents());
        constraints.put("maxItemsPerComponent", properties.getMaxItemsPerComponent());
        constraints.put("gridColumns", List.of(2, 3, 4));
        constraints.put("gridColumnsDefault", properties.getGridColumnsDefault());
        constraints.put("bannerIntervalSecondsMin", properties.getBannerIntervalMin());
        constraints.put("bannerIntervalSecondsMax", properties.getBannerIntervalMax());
        constraints.put("bannerIntervalSecondsDefault", properties.getBannerIntervalDefault());
        constraints.put("maxEntryKeyLength", 64);
        constraints.put("maxTitleKeyLength", 64);
        constraints.put("maxSubtitleKeyLength", 64);
        constraints.put("maxBodyKeyLength", 512);
        constraints.put("maxBadgeLength", 64);
        constraints.put("maxTargetingConditions", 20);
        constraints.put("targetingCacheTtlSeconds", properties.getTargeting().getCacheTtlSeconds());
        constraints.put("targetingBucketCount", properties.getTargeting().getBucketCount());
        view.put("constraints", constraints);
        return view;
    }

    private List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).collect(Collectors.toList());
    }

    private List<String> sorted(List<String> values) {
        return values == null ? List.of() : values.stream()
                .filter(value -> value != null && !value.trim().isEmpty())
                .map(String::trim)
                .sorted()
                .collect(Collectors.toList());
    }
}
