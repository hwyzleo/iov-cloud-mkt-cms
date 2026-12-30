package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceIdGenerator;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceAfterSalesRules;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceConditionMatcher;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceEnergyRules;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 服务页内容读取与视图装配（手机端当前页与管理预览共用）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.5 / INV-046 / INV-048：只输出命中版本的物化快照；
 * 服务端求值组件/条目条件后仅输出 visible 布尔与过滤后的条目，绝不下发 conditions/targeting。
 *
 * @author hwyz_leo
 */
@Service
@RequiredArgsConstructor
public class ServicePageContentService {

    private final ServicePageRepository pageRepository;

    /**
     * 读取页面组件与条目（按显式排序）
     *
     * @param pageId 页面标识
     * @return 组件与条目
     */
    public List<ServiceComponentData> load(String pageId) {
        List<ServiceComponentData> data = new ArrayList<>();
        for (ServicePageComponent component : pageRepository.listComponents(pageId)) {
            data.add(new ServiceComponentData(component,
                    pageRepository.listItems(component.getComponentId())));
        }
        return data;
    }

    /**
     * 复制发布版本内容为新草稿内容（保留展示快照与内容哈希，生成新标识）
     *
     * @param content      源内容
     * @param draftPageId  目标草稿页面标识
     * @return 复制后的组件与条目
     */
    public List<ServiceComponentData> copyContent(List<ServiceComponentData> content, String draftPageId) {
        List<ServiceComponentData> result = new ArrayList<>();
        for (ServiceComponentData data : content) {
            String componentId = ServiceIdGenerator.componentId();
            ServicePageComponent component = data.getComponent().toBuilder()
                    .id(null)
                    .componentId(componentId)
                    .pageId(draftPageId)
                    .build();
            List<ServicePageItem> items = new ArrayList<>();
            for (ServicePageItem item : data.getItems()) {
                items.add(item.toBuilder()
                        .id(null)
                        .itemId(ServiceIdGenerator.itemId())
                        .componentId(componentId)
                        .build());
            }
            result.add(new ServiceComponentData(component, items));
        }
        return result;
    }

    /**
     * 组装手机契约/管理预览视图（服务端求值组件与条目条件）
     *
     * @param page     页面版本
     * @param content  物化内容
     * @param context  可信上下文（无上下文时按空上下文处理）
     * @param preview  是否管理预览（输出 preview=true）
     * @return 视图
     */
    public net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView toPageView(
            ServicePage page, List<ServiceComponentData> content,
            ServiceTargetingContext context, boolean preview) {
        ServiceTargetingContext safeContext = context == null ? ServiceTargetingContext.empty() : context;
        List<net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceComponentView> components = new ArrayList<>();
        for (ServiceComponentData data : content) {
            ServicePageComponent component = data.getComponent();
            Map<String, Object> config = component.configView();
            boolean conditionMatched = ServiceConditionMatcher.matches(component.getConditions(), safeContext);
            boolean energy = component.getComponentType() == ServiceComponentType.SERVICE_ENERGY;
            boolean afterSales = component.getComponentType() == ServiceComponentType.SERVICE_AFTER_SALES;
            // 能源/售后组件配置层可见开关仅作为服务端求值基础值，仍与定向条件取交集；不下发 conditions
            boolean visible = energy
                    ? conditionMatched && configBoolean(config.get("visible"), ServiceEnergyRules.VISIBLE_DEFAULT)
                    : afterSales
                    ? conditionMatched && configBoolean(config.get("visible"), ServiceAfterSalesRules.VISIBLE_DEFAULT)
                    : conditionMatched;
            List<Map<String, Object>> items = new ArrayList<>();
            if (!energy && !afterSales) {
                for (ServicePageItem item : data.getItems()) {
                    if (!ServiceConditionMatcher.matches(item.getConditions(), safeContext)) {
                        continue;
                    }
                    items.add(itemView(component, item));
                }
            }
            components.add(net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceComponentView.builder()
                    .type(component.getComponentType() == null ? null : component.getComponentType().name())
                    .componentId(component.getComponentId())
                    .sortNo(component.getSortNo())
                    .titleKey(afterSales
                            ? ServiceAfterSalesRules.titleKeyForView(config.get("titleKey"))
                            : configText(config, "titleKey"))
                    .style(energy || afterSales ? null : configText(config, "style"))
                    .columns(component.getComponentType() == null || energy || afterSales ? null
                            : configInteger(config, "columns",
                            component.getComponentType().name().equals("SERVICE_GRID") ? 4 : null))
                    .intervalSeconds(configInteger(config, "intervalSeconds",
                            component.getComponentType() == ServiceComponentType.SERVICE_BANNER ? 5 : null))
                    .bodyKey(energy || afterSales ? null : configText(config, "bodyKey"))
                    .radiusMeters(afterSales
                            ? configInteger(config, "radiusMeters", ServiceAfterSalesRules.RADIUS_DEFAULT)
                            : energy
                            ? configInteger(config, "radiusMeters", ServiceEnergyRules.RADIUS_DEFAULT) : null)
                    .onlyAvailable(energy
                            ? configBoolean(config.get("onlyAvailable"),
                            ServiceEnergyRules.ONLY_AVAILABLE_DEFAULT) : null)
                    .sourceScope(energy ? configTextOrDefault(config.get("sourceScope"),
                            ServiceEnergyRules.SOURCE_SCOPE_DEFAULT) : null)
                    .mapTarget(energy ? ServiceEnergyRules.targetView(config.get("mapTarget")) : null)
                    .stationTarget(energy ? ServiceEnergyRules.targetView(config.get("stationTarget")) : null)
                    .moreTarget(energy ? ServiceEnergyRules.targetView(config.get("moreTarget"))
                            : afterSales ? ServiceAfterSalesRules.targetView(config.get("moreTarget")) : null)
                    .imageUrl(afterSales ? configText(config, "imageUrl") : null)
                    .imageTarget(afterSales
                            ? ServiceAfterSalesRules.targetView(config.get("imageTarget")) : null)
                    .storeTarget(afterSales
                            ? ServiceAfterSalesRules.targetView(config.get("storeTarget")) : null)
                    .bookingTarget(afterSales
                            ? ServiceAfterSalesRules.targetView(config.get("bookingTarget")) : null)
                    .visible(visible)
                    .items(items)
                    .build());
        }
        return net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView.builder()
                .pageCode(page.getPageCode())
                .releaseId(page.getPageId())
                .publishedAt(iso(page.getPublishedAt()))
                .preview(preview)
                .components(components)
                .build();
    }

    private Map<String, Object> itemView(ServicePageComponent component, ServicePageItem item) {
        boolean banner = component.getComponentType() != null
                && component.getComponentType().name().equals("SERVICE_BANNER");
        Map<String, Object> snapshot = item.snapshotView();
        Map<String, Object> view = new java.util.LinkedHashMap<>();
        view.put("itemId", item.getItemId());
        view.put("entryKey", snapshot.get("entryKey") != null
                ? snapshot.get("entryKey") : item.getEntryKey());
        view.put("sortNo", item.getSortNo());
        if (banner) {
            view.put("imageUrl", snapshot.get("imageUrl"));
            view.put("titleKey", snapshot.containsKey("titleKey")
                    ? snapshot.get("titleKey") : item.getTitleKey());
            view.put("target", snapshot.get("target") != null
                    ? snapshot.get("target") : (item.getTarget() == null ? Map.of() : item.getTarget().toView()));
            return view;
        }
        view.put("titleKey", snapshot.containsKey("titleKey") ? snapshot.get("titleKey") : item.getTitleKey());
        view.put("subtitleKey", snapshot.containsKey("subtitleKey")
                ? snapshot.get("subtitleKey") : item.getSubtitleKey());
        view.put("icon", snapshot.get("icon") != null ? snapshot.get("icon")
                : (item.icon() == null ? null : item.icon().toView()));
        view.put("target", snapshot.get("target") != null
                ? snapshot.get("target") : (item.getTarget() == null ? Map.of() : item.getTarget().toView()));
        view.put("badge", snapshot.containsKey("badge") ? snapshot.get("badge") : item.getBadge());
        view.put("loginRequired", snapshot.containsKey("loginRequired")
                ? snapshot.get("loginRequired") : item.isLoginRequired());
        return view;
    }

    private String configText(Map<String, Object> config, String key) {
        Object value = config.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private String configTextOrDefault(Object value, String defaultValue) {
        return value == null || String.valueOf(value).trim().isEmpty()
                ? defaultValue : String.valueOf(value);
    }

    private boolean configBoolean(Object value, boolean defaultValue) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String text) {
            if ("true".equalsIgnoreCase(text.trim())) {
                return true;
            }
            if ("false".equalsIgnoreCase(text.trim())) {
                return false;
            }
        }
        return defaultValue;
    }

    private Integer configInteger(Map<String, Object> config, String key, Integer defaultValue) {
        Object value = config.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private String iso(Instant value) {
        return value == null ? null : java.time.format.DateTimeFormatter.ISO_INSTANT.format(value);
    }
}
