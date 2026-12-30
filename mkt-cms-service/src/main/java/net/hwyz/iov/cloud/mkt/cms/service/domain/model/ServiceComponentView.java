package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceAfterSalesRules;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceEnergyRules;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务页组件视图（手机端与预览共用；不含 conditions/targeting）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceComponentView {

    private String type;

    private String componentId;

    private int sortNo;

    private String titleKey;

    private String style;

    private Integer columns;

    private Integer intervalSeconds;

    private String bodyKey;

    /**
     * 搜索半径（米，SERVICE_ENERGY / SERVICE_AFTER_SALES 专用）
     */
    private Integer radiusMeters;

    /**
     * 能源组件是否仅展示可用站点（SERVICE_ENERGY 专用）
     */
    private Boolean onlyAvailable;

    /**
     * 能源组件数据来源范围（SERVICE_ENERGY 专用）
     */
    private String sourceScope;

    /**
     * 能源组件点击地图跳转目标（SERVICE_ENERGY 专用）
     */
    private Map<String, Object> mapTarget;

    /**
     * 能源组件点击最近站点卡片跳转目标（SERVICE_ENERGY 专用）
     */
    private Map<String, Object> stationTarget;

    /**
     * 能源组件点击「更多站点」跳转目标（SERVICE_ENERGY 专用）
     */
    private Map<String, Object> moreTarget;

    /**
     * 售后服务组件展示图片 URL（SERVICE_AFTER_SALES 专用）
     */
    private String imageUrl;

    /**
     * 售后服务组件点击图片区域跳转目标（SERVICE_AFTER_SALES 专用）
     */
    private Map<String, Object> imageTarget;

    /**
     * 售后服务组件点击门店信息区域跳转目标（SERVICE_AFTER_SALES 专用）
     */
    private Map<String, Object> storeTarget;

    /**
     * 售后服务组件点击预约按钮跳转目标（SERVICE_AFTER_SALES 专用）
     */
    private Map<String, Object> bookingTarget;

    private boolean visible;

    private List<Map<String, Object>> items;

    /**
     * 对外 Map（按契约字段输出，绝不包含 conditions/targeting）
     *
     * @return 有序 Map
     */
    public Map<String, Object> toView() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("componentId", componentId);
        view.put("type", type);
        view.put("sortNo", sortNo);
        if ("SERVICE_AFTER_SALES".equals(type)) {
            // MKT-CMS-DSN-CR-016 §13：平铺输出可配置 titleKey（缺省/null 默认，显式空串隐藏），
            // 零条目无 items，不输出 conditions/targeting
            view.put("titleKey", ServiceAfterSalesRules.titleKeyForView(titleKey));
            view.put("imageUrl", imageUrl);
            view.put("visible", visible);
            view.put("radiusMeters", radiusMeters == null
                    ? ServiceAfterSalesRules.RADIUS_DEFAULT : radiusMeters);
            view.put("imageTarget", ServiceAfterSalesRules.targetView(imageTarget));
            view.put("storeTarget", ServiceAfterSalesRules.targetView(storeTarget));
            view.put("bookingTarget", ServiceAfterSalesRules.targetView(bookingTarget));
            view.put("moreTarget", ServiceAfterSalesRules.targetView(moreTarget));
            return view;
        }
        view.put("titleKey", titleKey);
        if ("SERVICE_ENERGY".equals(type)) {
            // MKT-CMS-DSN-CR-014 §4：组件层平铺字段、零条目无 items，绝不下发 conditions
            view.put("radiusMeters", radiusMeters == null ? ServiceEnergyRules.RADIUS_DEFAULT : radiusMeters);
            view.put("onlyAvailable", onlyAvailable == null
                    ? ServiceEnergyRules.ONLY_AVAILABLE_DEFAULT : onlyAvailable);
            view.put("sourceScope", sourceScope == null
                    ? ServiceEnergyRules.SOURCE_SCOPE_DEFAULT : sourceScope);
            view.put("visible", visible);
            // MKT-CMS-DSN-CR-014 §11：三个跳转位平铺追加，仅含必要字段（缺失/旧配置输出 NONE）
            view.put("mapTarget", ServiceEnergyRules.targetView(mapTarget));
            view.put("stationTarget", ServiceEnergyRules.targetView(stationTarget));
            view.put("moreTarget", ServiceEnergyRules.targetView(moreTarget));
            return view;
        }
        if ("SERVICE_GRID".equals(type)) {
            view.put("style", style);
            view.put("columns", columns);
        } else if ("SERVICE_BANNER".equals(type)) {
            view.put("intervalSeconds", intervalSeconds);
        } else if ("SERVICE_NOTICE".equals(type)) {
            view.put("bodyKey", bodyKey);
        }
        view.put("visible", visible);
        view.put("items", items == null ? List.of() : items);
        return view;
    }
}
