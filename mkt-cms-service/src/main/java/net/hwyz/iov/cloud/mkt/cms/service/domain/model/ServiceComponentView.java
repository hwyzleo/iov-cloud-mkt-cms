package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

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
        view.put("titleKey", titleKey);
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
