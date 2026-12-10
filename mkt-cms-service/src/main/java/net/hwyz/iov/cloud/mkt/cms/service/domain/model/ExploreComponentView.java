package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 探索页组件视图（手机端与管理预览共用）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExploreComponentView {

    private String type;

    private String componentId;

    private int sortNo;

    private Map<String, Object> config;

    private List<Map<String, Object>> items;

    private boolean hasMore;

    /**
     * 是否总是输出 hasMore（活动列表组件：空列表也需显式输出 hasMore=false，MKT-CMS-DSN-CR-009 AC-117）
     */
    private boolean emitHasMore;

    private String nextCursor;

    /**
     * 社区动态组件降级标记（MKT-CMS-DSN-CR-007 §20.4）：
     * 社区服务不可用时为 true，仅首页与预览使用，翻页失败一律 105016
     */
    private boolean unavailable;

    /**
     * 社区群组首页总数（仅 COMMUNITY_GROUP 首页使用）
     */
    private Long total;

    private Integer page;

    private Integer size;

    /**
     * 对外 Map（省略空扩展字段，保持契约稳定）
     *
     * @return 有序 Map
     */
    public Map<String, Object> toView() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("type", type);
        view.put("componentId", componentId);
        view.put("sortNo", sortNo);
        if (config != null && !config.isEmpty()) {
            view.putAll(config);
        }
        view.put("items", items);
        if (hasMore || emitHasMore) {
            view.put("hasMore", hasMore);
            if (nextCursor != null) {
                view.put("nextCursor", nextCursor);
            }
        }
        if (unavailable) {
            view.put("unavailable", true);
        }
        if (total != null) {
            view.put("total", total);
        }
        if (page != null) {
            view.put("page", page);
        }
        if (size != null) {
            view.put("size", size);
        }
        return view;
    }
}
