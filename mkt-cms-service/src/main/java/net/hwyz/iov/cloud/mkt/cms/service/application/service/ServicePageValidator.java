package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceGuard;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceIdGenerator;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceConditionList;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceAfterSalesRules;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceConditionValidator;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceContentHash;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceEnergyRules;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceMediaValidator;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 服务页受控配置矩阵与服务端校验（保存草稿与发布共用同一规则）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.3 / AC-144：校验组件/条目字段、组件/条目上限、target 合法性、
 * 路由/图标/文案 key/entryKey 白名单、条件表达式白名单与强兜底入口 roadside_assistance 必填；
 * 违规一律 105024 并指出具体组件/条目；不静默纠正非法取值。
 *
 * @author hwyz_leo
 */
@Service
@RequiredArgsConstructor
public class ServicePageValidator {

    private static final Set<String> GRID_CONFIG_KEYS = Set.of("titleKey", "columns", "style", "props");
    private static final Set<String> BANNER_CONFIG_KEYS = Set.of("titleKey", "intervalSeconds");
    private static final Set<String> NOTICE_CONFIG_KEYS = Set.of("titleKey", "bodyKey");
    private static final Set<String> ENERGY_CONFIG_KEYS = Set.of("titleKey", "visible", "radiusMeters",
            "onlyAvailable", "sourceScope", "mapTarget", "stationTarget", "moreTarget");
    private static final Set<String> AFTER_SALES_CONFIG_KEYS = Set.of("titleKey", "imageUrl", "visible",
            "radiusMeters", "imageTarget", "storeTarget", "bookingTarget", "moreTarget");

    private final ServiceProperties properties;
    private final ServiceMediaValidator mediaValidator;
    private final ServiceConditionValidator conditionValidator;

    /**
     * 校验并规范化页面内容（生成新组件/条目标识、展示快照与内容哈希）
     *
     * @param pageId      目标页面标识（草稿或发布版本）
     * @param pageCode    页面编码
     * @param rawTargeting 原始定向条件
     * @param components  组件命令
     * @param operator    操作人
     * @param now         服务端时间
     * @return 校验并物化后的内容
     */
    public ValidatedContent validateAndBuild(String pageId, String pageCode,
                                             List<Map<String, Object>> rawTargeting,
                                             List<ServicePageSaveCmd.Component> components,
                                             String operator, Instant now) {
        List<Map<String, Object>> targeting = conditionValidator.normalize(rawTargeting, "targeting");
        List<ServicePageSaveCmd.Component> inputs = components == null ? List.of() : components;
        if (inputs.size() > properties.getMaxComponents()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    "每页最多 " + properties.getMaxComponents() + " 个组件");
        }
        Set<Integer> componentSorts = new HashSet<>();
        List<ServiceComponentData> result = new ArrayList<>();
        boolean hasFallback = false;
        int componentIndex = -1;
        for (ServicePageSaveCmd.Component cmd : inputs) {
            componentIndex++;
            if (cmd == null) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        "components[" + componentIndex + "] 组件不能为空");
            }
            ServiceComponentType type = ServiceComponentType.parse(cmd.getType());
            if (cmd.getSortNo() == null || cmd.getSortNo() < 0) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        "components[" + componentIndex + "].sortNo 不能为空且不得为负");
            }
            if (!componentSorts.add(cmd.getSortNo())) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        "components[" + componentIndex + "].sortNo 重复: " + cmd.getSortNo());
            }
            String path = "components[" + componentIndex + "](" + type.name() + ")";
            Map<String, Object> config = normalizeConfig(type, cmd.getConfig(), path);
            List<Map<String, Object>> conditions = conditionValidator.normalize(cmd.getConditions(),
                    path + ".conditions");
            String componentId = ServiceIdGenerator.componentId();
            List<ServicePageItem> items = buildItems(type, componentId, cmd.getItems(), path, conditions,
                    operator, now);
            if (type == ServiceComponentType.SERVICE_GRID && items.stream()
                    .anyMatch(item -> ServiceProperties.REQUIRED_ENTRY_KEY.equals(item.getEntryKey()))) {
                hasFallback = true;
            }
            ServicePageComponent component = ServicePageComponent.builder()
                    .componentId(componentId)
                    .pageId(pageId)
                    .componentType(type)
                    .sortNo(cmd.getSortNo())
                    .config(config)
                    .conditions(conditions)
                    .createBy(operator)
                    .createTime(now)
                    .modifyBy(operator)
                    .modifyTime(now)
                    .build();
            component = component.toBuilder()
                    .contentHash(ServiceContentHash.componentHash(component, items))
                    .build();
            result.add(new ServiceComponentData(component, items));
        }
        if (!hasFallback) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    "服务页必须包含强兜底入口 " + ServiceProperties.REQUIRED_ENTRY_KEY
                            + "（SERVICE_GRID 条目）");
        }
        result.sort(Comparator.comparingInt(data -> data.getComponent().getSortNo()));
        List<String> componentHashes = result.stream().map(data -> data.getComponent().getContentHash()).toList();
        String pageHash = ServiceContentHash.pageHash(ServicePage.builder()
                .pageCode(pageCode).targeting(targeting).build(), componentHashes);
        return new ValidatedContent(targeting, result, pageHash);
    }

    /**
     * 将已持久化草稿内容还原为保存命令（发布前二次校验，防止历史非法草稿绕过）
     *
     * @param page     页面
     * @param content  已持久化组件与条目
     * @return 保存命令
     */
    public ServicePageSaveCmd toSaveCmd(ServicePage page, List<ServiceComponentData> content) {
        List<ServicePageSaveCmd.Component> components = new ArrayList<>();
        for (ServiceComponentData data : content) {
            ServicePageComponent component = data.getComponent();
            List<ServicePageSaveCmd.Item> items = new ArrayList<>();
            for (ServicePageItem item : data.getItems()) {
                Map<String, Object> snapshot = item.snapshotView();
                Object imageUrl = snapshot.get("imageUrl");
                items.add(ServicePageSaveCmd.Item.builder()
                        .entryKey(item.getEntryKey())
                        .titleKey(item.getTitleKey())
                        .subtitleKey(item.getSubtitleKey())
                        .icon(item.icon())
                        .target(item.getTarget())
                        .badge(item.getBadge())
                        .loginRequired(item.isLoginRequired())
                        .conditions(item.conditionView())
                        .sortNo(item.getSortNo())
                        .imageUrl(imageUrl == null ? null : String.valueOf(imageUrl))
                        .build());
            }
            components.add(ServicePageSaveCmd.Component.builder()
                    .type(component.getComponentType() == null ? null : component.getComponentType().name())
                    .sortNo(component.getSortNo())
                    .config(component.configView())
                    .conditions(component.conditionView())
                    .items(items)
                    .build());
        }
        return ServicePageSaveCmd.builder()
                .pageCode(page.getPageCode())
                .lockVersion(page.getLockVersion())
                .targeting(ServiceConditionList.copy(page.getTargeting()))
                .components(components)
                .build();
    }

    private List<ServicePageItem> buildItems(ServiceComponentType type, String componentId,
                                             List<ServicePageSaveCmd.Item> rawItems, String path,
                                             List<Map<String, Object>> componentConditions,
                                             String operator, Instant now) {
        List<ServicePageSaveCmd.Item> inputs = rawItems == null ? List.of() : rawItems;
        if (type.zeroItem()) {
            if (!inputs.isEmpty()) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        path + " 组件不支持 items，items 必须为空");
            }
            return new ArrayList<>();
        }
        if (inputs.size() > properties.getMaxItemsPerComponent()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " 单个组件条目不得超过 " + properties.getMaxItemsPerComponent());
        }
        Set<Integer> sortNos = new HashSet<>();
        List<ServicePageItem> items = new ArrayList<>();
        int itemIndex = -1;
        for (ServicePageSaveCmd.Item cmd : inputs) {
            itemIndex++;
            if (cmd == null) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        path + ".items[" + itemIndex + "] 条目不能为空");
            }
            String entryKeyPreview = cmd.getEntryKey() == null ? "null" : cmd.getEntryKey().trim();
            String itemPath = path + ".items[" + itemIndex + "](entryKey=" + entryKeyPreview + ")";
            if (cmd.getSortNo() == null || cmd.getSortNo() < 0) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        itemPath + ".sortNo 不能为空且不得为负");
            }
            if (!sortNos.add(cmd.getSortNo())) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        itemPath + ".sortNo 重复: " + cmd.getSortNo());
            }
            ServicePageItem item = type == ServiceComponentType.SERVICE_BANNER
                    ? buildBannerItem(componentId, cmd, itemPath, operator, now)
                    : buildGridItem(componentId, cmd, itemPath, operator, now);
            items.add(item);
        }
        items.sort(Comparator.comparingInt(ServicePageItem::getSortNo));
        return items;
    }

    private ServicePageItem buildGridItem(String componentId, ServicePageSaveCmd.Item cmd,
                                          String path, String operator, Instant now) {
        if (cmd.getImageUrl() != null && !cmd.getImageUrl().trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " SERVICE_GRID 条目不支持 imageUrl");
        }
        String entryKey = requireEntryKey(cmd.getEntryKey(), path);
        String titleKey = requireTitleKey(cmd.getTitleKey(), path + ".titleKey");
        String subtitleKey = optionalKey(cmd.getSubtitleKey(), path + ".subtitleKey",
                properties.keySet(properties.getAllowedSubtitleKeys()), "副标题文案 key");
        ServiceIcon icon = mediaValidator.validateIcon(cmd.getIcon());
        ServiceTarget target = mediaValidator.validateTarget(cmd.getTarget());
        String badge = ServiceGuard.optionalText(cmd.getBadge(), path + ".badge", 64);
        boolean loginRequired = Boolean.TRUE.equals(cmd.getLoginRequired());
        List<Map<String, Object>> conditions = conditionValidator.normalize(cmd.getConditions(),
                path + ".conditions");
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("entryKey", entryKey);
        snapshot.put("titleKey", titleKey);
        snapshot.put("subtitleKey", subtitleKey);
        snapshot.put("icon", icon.toView());
        snapshot.put("target", target.toView());
        snapshot.put("badge", badge);
        snapshot.put("loginRequired", loginRequired);
        ServicePageItem item = ServicePageItem.builder()
                .itemId(ServiceIdGenerator.itemId())
                .componentId(componentId)
                .entryKey(entryKey)
                .titleKey(titleKey)
                .subtitleKey(subtitleKey)
                .iconKind(icon.getKind())
                .iconValue(icon.getValue())
                .target(target)
                .badge(badge)
                .loginRequired(loginRequired)
                .conditions(conditions)
                .sortNo(cmd.getSortNo())
                .displaySnapshot(snapshot)
                .createBy(operator)
                .createTime(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        return item.toBuilder().contentHash(ServiceContentHash.itemHash(item)).build();
    }

    private ServicePageItem buildBannerItem(String componentId, ServicePageSaveCmd.Item cmd,
                                            String path, String operator, Instant now) {
        if (cmd.getIcon() != null) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " SERVICE_BANNER 条目不支持 icon");
        }
        if (cmd.getSubtitleKey() != null && !cmd.getSubtitleKey().trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " SERVICE_BANNER 条目不支持 subtitleKey");
        }
        if (cmd.getBadge() != null && !cmd.getBadge().trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " SERVICE_BANNER 条目不支持 badge");
        }
        if (Boolean.TRUE.equals(cmd.getLoginRequired())) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " SERVICE_BANNER 条目不支持 loginRequired=true");
        }
        String entryKey = requireEntryKey(cmd.getEntryKey(), path);
        String titleKey = optionalKey(cmd.getTitleKey(), path + ".titleKey",
                properties.keySet(properties.getAllowedTitleKeys()), "标题文案 key");
        String imageUrl = cmd.getImageUrl();
        mediaValidator.validateAssetUrl(imageUrl, path + ".imageUrl");
        imageUrl = imageUrl.trim();
        ServiceTarget target = mediaValidator.validateTarget(cmd.getTarget());
        List<Map<String, Object>> conditions = conditionValidator.normalize(cmd.getConditions(),
                path + ".conditions");
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("entryKey", entryKey);
        snapshot.put("titleKey", titleKey);
        snapshot.put("imageUrl", imageUrl);
        snapshot.put("target", target.toView());
        ServicePageItem item = ServicePageItem.builder()
                .itemId(ServiceIdGenerator.itemId())
                .componentId(componentId)
                .entryKey(entryKey)
                .titleKey(titleKey)
                .subtitleKey(null)
                .iconKind(null)
                .iconValue(null)
                .target(target)
                .badge(null)
                .loginRequired(false)
                .conditions(conditions)
                .sortNo(cmd.getSortNo())
                .displaySnapshot(snapshot)
                .createBy(operator)
                .createTime(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        return item.toBuilder().contentHash(ServiceContentHash.itemHash(item)).build();
    }

    private String requireEntryKey(String value, String path) {
        String entryKey = ServiceGuard.requireText(value, path + ".entryKey", 64);
        if (!properties.keySet(properties.getAllowedEntryKeys()).contains(entryKey)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + ".entryKey 不在白名单: " + entryKey);
        }
        return entryKey;
    }

    private String requireTitleKey(String value, String path) {
        String titleKey = ServiceGuard.requireText(value, path, 64);
        if (!properties.keySet(properties.getAllowedTitleKeys()).contains(titleKey)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " 不在文案 key 白名单: " + titleKey);
        }
        return titleKey;
    }

    private String optionalKey(String value, String path, Set<String> allowed, String label) {
        String key = ServiceGuard.optionalText(value, path, 64);
        if (key == null) {
            return null;
        }
        if (!allowed.contains(key)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " 不在" + label + "白名单: " + key);
        }
        return key;
    }

    private Map<String, Object> normalizeConfig(ServiceComponentType type, Map<String, Object> raw,
                                                String path) {
        Map<String, Object> config = raw == null ? new LinkedHashMap<>() : new LinkedHashMap<>(raw);
        Set<String> allowed = switch (type) {
            case SERVICE_GRID -> GRID_CONFIG_KEYS;
            case SERVICE_BANNER -> BANNER_CONFIG_KEYS;
            case SERVICE_NOTICE -> NOTICE_CONFIG_KEYS;
            case SERVICE_ENERGY -> ENERGY_CONFIG_KEYS;
            case SERVICE_AFTER_SALES -> AFTER_SALES_CONFIG_KEYS;
        };
        for (String key : config.keySet()) {
            if (!allowed.contains(key)) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        path + ".config 包含不支持的配置项: " + key);
            }
        }
        Map<String, Object> normalized = new LinkedHashMap<>();
        switch (type) {
            case SERVICE_GRID -> {
                String titleKey = optionalKey(config.get("titleKey") == null
                                ? null : String.valueOf(config.get("titleKey")),
                        path + ".config.titleKey", properties.keySet(properties.getAllowedTitleKeys()), "标题文案 key");
                if (titleKey != null) {
                    normalized.put("titleKey", titleKey);
                }
                int columns = configInt(config.get("columns"), properties.getGridColumnsDefault(),
                        path + ".config.columns");
                if (columns < 2 || columns > 4) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            path + ".config.columns 仅支持 2/3/4");
                }
                normalized.put("columns", columns);
                Object rawStyle = config.get("style");
                if (rawStyle != null && !String.valueOf(rawStyle).trim().isEmpty()) {
                    String style = String.valueOf(rawStyle).trim().toUpperCase(Locale.ROOT);
                    if (!properties.keySet(properties.getGridStyles()).contains(style)) {
                        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                path + ".config.style 不在白名单: " + rawStyle);
                    }
                    normalized.put("style", style);
                }
                if (config.containsKey("props") && config.get("props") != null) {
                    if (!(config.get("props") instanceof Map<?, ?> props)) {
                        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                path + ".config.props 必须为对象");
                    }
                    Set<String> propKeys = properties.keySet(properties.getGridPropKeys());
                    Map<String, Object> normalizedProps = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> entry : props.entrySet()) {
                        String key = String.valueOf(entry.getKey());
                        if (!propKeys.contains(key)) {
                            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                    path + ".config.props 包含不支持的键: " + key);
                        }
                        Object value = entry.getValue();
                        if (value != null && !(value instanceof String) && !(value instanceof Number)
                                && !(value instanceof Boolean)) {
                            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                    path + ".config.props." + key + " 仅支持标量值");
                        }
                        String text = value == null ? null : String.valueOf(value);
                        if (text != null && text.length() > 128) {
                            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                    path + ".config.props." + key + " 长度不得超过 128");
                        }
                        normalizedProps.put(key, value);
                    }
                    if (!normalizedProps.isEmpty()) {
                        normalized.put("props", normalizedProps);
                    }
                }
            }
            case SERVICE_BANNER -> {
                String titleKey = optionalKey(config.get("titleKey") == null
                                ? null : String.valueOf(config.get("titleKey")),
                        path + ".config.titleKey", properties.keySet(properties.getAllowedTitleKeys()), "标题文案 key");
                if (titleKey != null) {
                    normalized.put("titleKey", titleKey);
                }
                int interval = configInt(config.get("intervalSeconds"), properties.getBannerIntervalDefault(),
                        path + ".config.intervalSeconds");
                if (interval < properties.getBannerIntervalMin() || interval > properties.getBannerIntervalMax()) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            path + ".config.intervalSeconds 仅支持 " + properties.getBannerIntervalMin()
                                    + "～" + properties.getBannerIntervalMax() + " 秒");
                }
                normalized.put("intervalSeconds", interval);
            }
            case SERVICE_NOTICE -> {
                String titleKey = requireTitleKey(config.get("titleKey") == null
                        ? null : String.valueOf(config.get("titleKey")), path + ".config.titleKey");
                String bodyKey = ServiceGuard.requireText(config.get("bodyKey") == null
                        ? null : String.valueOf(config.get("bodyKey")), path + ".config.bodyKey", 512);
                if (!properties.keySet(properties.getAllowedBodyKeys()).contains(bodyKey)) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            path + ".config.bodyKey 不在文案 key 白名单: " + bodyKey);
                }
                normalized.put("titleKey", titleKey);
                normalized.put("bodyKey", bodyKey);
            }
            case SERVICE_ENERGY -> normalizeEnergyConfig(config, path, normalized);
            case SERVICE_AFTER_SALES -> normalizeAfterSalesConfig(config, path, normalized);
        }
        return normalized;
    }

    /**
     * 售后服务组件受控配置校验与缺省补齐（MKT-CMS-DSN-CR-016 §3）。
     * <p>
     * imageUrl 必填且经素材白名单校验；visible 严格布尔缺省 true；radiusMeters 严格整数
     * 100～50000 缺省 5000；四个跳转位缺省/null/type=NONE 归一 {type:"NONE"}，非法 105024。
     * 缺省值仅在字段缺失或为 null 时补齐；任何非法/越界取值直接 105024，不静默纠正。
     *
     * @param config     原始配置
     * @param path       错误路径
     * @param normalized 规范化输出
     */
    private void normalizeAfterSalesConfig(Map<String, Object> config, String path,
                                           Map<String, Object> normalized) {
        // MKT-CMS-DSN-CR-016 §13：titleKey 缺省/null 归一默认 key；显式空白归一 ""；其他值严格 105024
        Object rawTitleKey = config.get("titleKey");
        if (rawTitleKey == null) {
            normalized.put("titleKey", ServiceAfterSalesRules.TITLE_KEY);
        } else if (rawTitleKey instanceof String titleText) {
            String trimmedTitle = titleText.trim();
            if (trimmedTitle.isEmpty()) {
                normalized.put("titleKey", "");
            } else if (ServiceAfterSalesRules.TITLE_KEY.equals(trimmedTitle)) {
                normalized.put("titleKey", ServiceAfterSalesRules.TITLE_KEY);
            } else {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        path + ".config.titleKey 仅支持 " + ServiceAfterSalesRules.TITLE_KEYS
                                + ": " + titleText);
            }
        } else {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + ".config.titleKey 必须为字符串");
        }
        Object rawImageUrl = config.get("imageUrl");
        if (rawImageUrl != null && !(rawImageUrl instanceof String)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + ".config.imageUrl 必须为字符串");
        }
        String imageUrl = rawImageUrl == null ? null : (String) rawImageUrl;
        mediaValidator.validateAssetUrl(imageUrl, "售后组件 imageUrl");
        normalized.put("imageUrl", imageUrl.trim());
        normalized.put("visible", energyBoolean(config.get("visible"),
                ServiceAfterSalesRules.VISIBLE_DEFAULT, path + ".config.visible"));
        int radius = energyInt(config.get("radiusMeters"), ServiceAfterSalesRules.RADIUS_DEFAULT,
                path + ".config.radiusMeters");
        if (radius < ServiceAfterSalesRules.RADIUS_MIN || radius > ServiceAfterSalesRules.RADIUS_MAX) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + ".config.radiusMeters 必须在 " + ServiceAfterSalesRules.RADIUS_MIN + "～"
                            + ServiceAfterSalesRules.RADIUS_MAX + " 米之间");
        }
        normalized.put("radiusMeters", radius);
        // MKT-CMS-DSN-CR-016 §3：四个可选跳转位缺省/null/type=NONE 归一 {type:"NONE"}，非法 105024
        normalized.put("imageTarget", normalizeEnergyTarget(config.get("imageTarget"),
                path + ".config.imageTarget"));
        normalized.put("storeTarget", normalizeEnergyTarget(config.get("storeTarget"),
                path + ".config.storeTarget"));
        normalized.put("bookingTarget", normalizeEnergyTarget(config.get("bookingTarget"),
                path + ".config.bookingTarget"));
        normalized.put("moreTarget", normalizeEnergyTarget(config.get("moreTarget"),
                path + ".config.moreTarget"));
    }

    /**
     * 能源服务组件受控配置校验与缺省补齐（MKT-CMS-DSN-CR-014 §2）。
     * <p>
     * 缺省值仅在字段缺失或为 null 时补齐；任何非法/越界取值直接 105024，不静默纠正。
     *
     * @param config     原始配置
     * @param path       错误路径
     * @param normalized 规范化输出
     */
    private void normalizeEnergyConfig(Map<String, Object> config, String path,
                                       Map<String, Object> normalized) {
        String titleKey = optionalKey(config.get("titleKey") == null
                        ? null : String.valueOf(config.get("titleKey")),
                path + ".config.titleKey", Set.copyOf(ServiceEnergyRules.TITLE_KEYS), "能源组件标题文案 key");
        if (titleKey != null) {
            normalized.put("titleKey", titleKey);
        }
        normalized.put("visible", energyBoolean(config.get("visible"),
                ServiceEnergyRules.VISIBLE_DEFAULT, path + ".config.visible"));
        int radius = energyInt(config.get("radiusMeters"), ServiceEnergyRules.RADIUS_DEFAULT,
                path + ".config.radiusMeters");
        if (radius < ServiceEnergyRules.RADIUS_MIN || radius > ServiceEnergyRules.RADIUS_MAX) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + ".config.radiusMeters 必须在 " + ServiceEnergyRules.RADIUS_MIN + "～"
                            + ServiceEnergyRules.RADIUS_MAX + " 米之间");
        }
        normalized.put("radiusMeters", radius);
        normalized.put("onlyAvailable", energyBoolean(config.get("onlyAvailable"),
                ServiceEnergyRules.ONLY_AVAILABLE_DEFAULT, path + ".config.onlyAvailable"));
        normalized.put("sourceScope", energySourceScope(config.get("sourceScope"),
                path + ".config.sourceScope"));
        // MKT-CMS-DSN-CR-014 §11：三个可选跳转位缺省/null/type=NONE 归一 {type:"NONE"}，非法 105024
        normalized.put("mapTarget", normalizeEnergyTarget(config.get("mapTarget"),
                path + ".config.mapTarget"));
        normalized.put("stationTarget", normalizeEnergyTarget(config.get("stationTarget"),
                path + ".config.stationTarget"));
        normalized.put("moreTarget", normalizeEnergyTarget(config.get("moreTarget"),
                path + ".config.moreTarget"));
    }

    /**
     * 能源组件跳转位严格解析与校验（复用既有 ServiceTarget 判别联合与白名单口径）。
     * <p>
     * 缺省/null 归一 NONE；非对象、未知/缺失 type、按类型多余字段、字段类型错误、
     * 非白名单 H5/NATIVE 与敏感/非法参数均 105024，不静默纠正。
     *
     * @param raw  原始配置值
     * @param path 错误路径
     * @return 规范化目标视图（仅必要字段）
     */
    private Map<String, Object> normalizeEnergyTarget(Object raw, String path) {
        if (raw == null) {
            return ServiceTarget.none().toView();
        }
        if (!(raw instanceof Map<?, ?> map)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, path + " 必须为对象");
        }
        Object rawType = map.get("type");
        if (!(rawType instanceof String typeText) || typeText.trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + ".type 必须为 NATIVE/H5/NONE");
        }
        ServiceTargetType type;
        try {
            type = ServiceTargetType.parse(typeText);
        } catch (ServiceException e) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + ".type 仅支持 " + ServiceEnergyRules.TARGET_TYPES + ": " + typeText);
        }
        Set<String> allowedKeys = switch (type) {
            case NONE -> Set.of("type");
            case H5 -> Set.of("type", "url");
            case NATIVE -> Set.of("type", "routeCode", "params");
        };
        for (Object rawKey : map.keySet()) {
            if (!(rawKey instanceof String key) || !allowedKeys.contains(key)) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        path + " 包含不支持的字段: " + rawKey);
            }
        }
        ServiceTarget target = switch (type) {
            case NONE -> ServiceTarget.none();
            case H5 -> {
                Object rawUrl = map.get("url");
                if (rawUrl != null && !(rawUrl instanceof String)) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            path + ".url 必须为字符串");
                }
                yield ServiceTarget.builder().type(ServiceTargetType.H5).url((String) rawUrl).build();
            }
            case NATIVE -> {
                Object rawRoute = map.get("routeCode");
                if (rawRoute != null && !(rawRoute instanceof String)) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            path + ".routeCode 必须为字符串");
                }
                Map<String, String> params = new LinkedHashMap<>();
                Object rawParams = map.get("params");
                if (rawParams != null) {
                    if (!(rawParams instanceof Map<?, ?> paramMap)) {
                        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                path + ".params 必须为对象");
                    }
                    for (Map.Entry<?, ?> entry : paramMap.entrySet()) {
                        if (!(entry.getKey() instanceof String key)) {
                            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                    path + ".params 键必须为字符串");
                        }
                        if (!(entry.getValue() instanceof String value)) {
                            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                    path + ".params." + key + " 值必须为字符串");
                        }
                        params.put(key, value);
                    }
                }
                yield ServiceTarget.builder().type(ServiceTargetType.NATIVE)
                        .routeCode((String) rawRoute).params(params).build();
            }
        };
        try {
            return mediaValidator.validateTarget(target).toView();
        } catch (ServiceException e) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + ": " + e.getMessage());
        }
    }

    private boolean energyBoolean(Object value, boolean defaultValue, String path) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, path + " 必须为布尔值");
    }

    private String energySourceScope(Object value, String path) {
        if (value == null) {
            return ServiceEnergyRules.SOURCE_SCOPE_DEFAULT;
        }
        if (!(value instanceof String text)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " 必须为字符串枚举: " + ServiceEnergyRules.SOURCE_SCOPES);
        }
        String normalized = text.trim().toUpperCase(Locale.ROOT);
        if (!ServiceEnergyRules.SOURCE_SCOPES.contains(normalized)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    path + " 仅支持 " + ServiceEnergyRules.SOURCE_SCOPES + ": " + text);
        }
        return normalized;
    }

    /**
     * 严格整数解析：仅缺失/null 时取缺省；非整数（含小数/字符串非数字/其他类型）直接 105024。
     */
    private int energyInt(Object value, int defaultValue, String path) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            double asDouble = number.doubleValue();
            if (Double.isNaN(asDouble) || Double.isInfinite(asDouble)
                    || asDouble != number.intValue()) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, path + " 必须为整数");
            }
            return number.intValue();
        }
        if (value instanceof String text) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException e) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, path + " 必须为整数");
            }
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, path + " 必须为整数");
    }

    private int configInt(Object value, int defaultValue, String path) {
        if (value == null || (value instanceof String text && text.trim().isEmpty())) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            if (number.doubleValue() != number.intValue()) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, path + " 必须为整数");
            }
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, path + " 必须为整数");
        }
    }

    /**
     * 校验与物化结果
     */
    public static final class ValidatedContent {

        private final List<Map<String, Object>> targeting;
        private final List<ServiceComponentData> components;
        private final String contentHash;

        public ValidatedContent(List<Map<String, Object>> targeting,
                                List<ServiceComponentData> components, String contentHash) {
            this.targeting = targeting;
            this.components = components;
            this.contentHash = contentHash;
        }

        public List<Map<String, Object>> targeting() {
            return targeting;
        }

        public List<ServiceComponentData> components() {
            return components;
        }

        public String contentHash() {
            return contentHash;
        }
    }
}
