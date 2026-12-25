package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务页视图（手机端当前页与管理预览共用）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.5：schemaVersion + pageCode + releaseId + publishedAt + components；
 * 响应仅下发服务端已求值的组件 visible 与命中版本快照，不下发 conditions/targeting。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServicePageView {

    /**
     * 契约版本（前向兼容，客户端遇未知组件类型忽略）
     */
    public static final int SCHEMA_VERSION = 1;

    private String pageCode;

    private String releaseId;

    private String publishedAt;

    private boolean preview;

    private List<ServiceComponentView> components;

    /**
     * 对外 Map
     *
     * @return 有序 Map
     */
    public Map<String, Object> toView() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("schemaVersion", SCHEMA_VERSION);
        view.put("pageCode", pageCode);
        view.put("releaseId", releaseId);
        view.put("publishedAt", publishedAt);
        if (preview) {
            view.put("preview", true);
        }
        view.put("components", components == null ? List.of()
                : components.stream().map(ServiceComponentView::toView).toList());
        return view;
    }
}
