package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceConditionOperator;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePublishType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceAfterSalesRules;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceEnergyRules;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.NativeRouteProperties;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    private final NativeRouteProperties nativeRouteProperties;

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
        view.put("conditionDimensions", conditionDimensions());
        view.put("conditionOperators", names(ServiceConditionOperator.values()));
        view.put("requiredEntryKeys", List.of(ServiceProperties.REQUIRED_ENTRY_KEY));
        view.put("allowedEntryKeys", sorted(properties.getAllowedEntryKeys()));
        view.put("allowedTitleKeys", sorted(properties.getAllowedTitleKeys()));
        view.put("allowedSubtitleKeys", sorted(properties.getAllowedSubtitleKeys()));
        view.put("allowedBodyKeys", sorted(properties.getAllowedBodyKeys()));
        view.put("allowedResourceKeys", sorted(properties.getAllowedResourceKeys()));
        view.put("allowedAssetHosts", sorted(properties.getAllowedAssetHosts()));
        view.put("allowedH5Origins", sorted(properties.getAllowedH5Origins()));
        view.put("nativeRouteCodes", sorted(nativeRouteProperties.getRouteCodes()));
        view.put("nativeParamKeys", sorted(nativeRouteProperties.getParamKeys()));
        view.put("regionCodes", sorted(properties.getRegionCodes()));
        view.put("gridStyles", sorted(properties.getGridStyles()));
        view.put("gridPropKeys", sorted(properties.getGridPropKeys()));
        // MKT-CMS-DSN-CR-014 §3：能源组件固定文案 key（不可配置为标题），与服务端校验同源
        view.put("energyFixedTextKeys", new ArrayList<>(ServiceEnergyRules.FIXED_TEXT_KEYS));
        // MKT-CMS-DSN-CR-016 §4：售后服务组件固定文案 key，与校验同源
        view.put("afterSalesFixedTextKeys", new ArrayList<>(ServiceAfterSalesRules.FIXED_TEXT_KEYS));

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
        // MKT-CMS-DSN-CR-014 §3：能源组件约束与标题白名单（与 ServiceEnergyRules 同源）
        Map<String, Object> energyRadiusMeters = new LinkedHashMap<>();
        energyRadiusMeters.put("min", ServiceEnergyRules.RADIUS_MIN);
        energyRadiusMeters.put("max", ServiceEnergyRules.RADIUS_MAX);
        energyRadiusMeters.put("default", ServiceEnergyRules.RADIUS_DEFAULT);
        constraints.put("energyRadiusMeters", energyRadiusMeters);
        constraints.put("energySourceScopes", new ArrayList<>(ServiceEnergyRules.SOURCE_SCOPES));
        constraints.put("energyOnlyAvailableDefault", ServiceEnergyRules.ONLY_AVAILABLE_DEFAULT);
        constraints.put("energyTitleKeys", new ArrayList<>(ServiceEnergyRules.TITLE_KEYS));
        // MKT-CMS-DSN-CR-014 v0.3 §3：三个跳转位允许的目标类型（白名单继续复用 allowedH5Origins/nativeRouteCodes/nativeParamKeys）
        constraints.put("energyTargetTypes", new ArrayList<>(ServiceEnergyRules.TARGET_TYPES));
        // MKT-CMS-DSN-CR-016 §4：售后服务组件约束与目标类型（与 ServiceAfterSalesRules 同源）
        Map<String, Object> afterSalesRadiusMeters = new LinkedHashMap<>();
        afterSalesRadiusMeters.put("min", ServiceAfterSalesRules.RADIUS_MIN);
        afterSalesRadiusMeters.put("max", ServiceAfterSalesRules.RADIUS_MAX);
        afterSalesRadiusMeters.put("default", ServiceAfterSalesRules.RADIUS_DEFAULT);
        constraints.put("afterSalesRadiusMeters", afterSalesRadiusMeters);
        constraints.put("afterSalesTargetTypes", new ArrayList<>(ServiceAfterSalesRules.TARGET_TYPES));
        // MKT-CMS-DSN-CR-016 §13：售后服务组件可配置标题文案 key 白名单（与保存/发布校验同源）
        constraints.put("afterSalesTitleKeys", new ArrayList<>(ServiceAfterSalesRules.TITLE_KEYS));
        view.put("constraints", constraints);
        return view;
    }


    /**
     * 受控条件维度对象数组（MKT-CMS 为权威口径）。
     * <p>
     * 字段：{@code key,label,type,operators,options}；key 使用 canonical 枚举名，
     * operators 与 {@code conditionOperators} 一致，options 的 value 与服务端校验取值一致（字符串化）。
     *
     * @return 条件维度定义列表
     */
    private List<Map<String, Object>> conditionDimensions() {
        List<String> operators = names(ServiceConditionOperator.values());
        List<Map<String, Object>> dimensions = new ArrayList<>();
        dimensions.add(dimension("APP_VERSION", "App 版本", "version", List.of(), operators));
        dimensions.add(dimension("CHANNEL", "渠道", "enum", List.of(), operators));
        dimensions.add(dimension("LOGIN", "登录态", "enum", List.of(
                option("true", "已登录"), option("false", "匿名")), operators));
        dimensions.add(dimension("OWNER_BOUND", "车主/是否绑定车辆", "enum", List.of(
                option("true", "车主/已绑定"), option("false", "非车主/未绑定")), operators));
        dimensions.add(dimension("VEHICLE_MODEL", "车型", "enum", List.of(), operators));
        dimensions.add(dimension("REGION_CODE", "地域（省级）", "region", regionOptions(), operators));
        dimensions.add(dimension("AB_BUCKET", "AB 分桶", "bucket", bucketOptions(), operators));
        return dimensions;
    }

    private Map<String, Object> dimension(String key, String label, String type,
                                          List<Map<String, String>> options, List<String> operators) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("key", key);
        view.put("label", label);
        view.put("type", type);
        view.put("operators", new ArrayList<>(operators));
        view.put("options", new ArrayList<>(options));
        return view;
    }

    private Map<String, String> option(String value, String label) {
        Map<String, String> option = new LinkedHashMap<>();
        option.put("value", value);
        option.put("label", label);
        return option;
    }

    private List<Map<String, String>> regionOptions() {
        Set<String> codes = new LinkedHashSet<>();
        if (properties.getRegionCodes() != null) {
            for (String code : properties.getRegionCodes()) {
                if (code != null && !code.trim().isEmpty()) {
                    codes.add(code.trim());
                }
            }
        }
        List<Map<String, String>> options = new ArrayList<>();
        for (String code : codes) {
            options.add(option(code, code));
        }
        return options;
    }

    private List<Map<String, String>> bucketOptions() {
        int bucketCount = Math.max(1, properties.getTargeting().getBucketCount());
        List<Map<String, String>> options = new ArrayList<>();
        for (int bucket = 0; bucket < bucketCount; bucket++) {
            options.add(option(String.valueOf(bucket), "桶 " + bucket));
        }
        return options;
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
