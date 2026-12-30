package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 售后服务组件 {@code SERVICE_AFTER_SALES} 受控配置与固定文案 key 唯一权威口径。
 * <p>
 * MKT-CMS-DSN-CR-016 §3 / §4：组件层平铺受控 Schema（imageUrl/visible/radiusMeters/四个跳转位），
 * 其中 sortNo 为组件层既有字段（不放入 config）；四个跳转位沿用 ServiceTarget 判别联合契约；
 * 元数据下发与服务端保存/发布校验必须同源读取本类常量，禁止前后端或不同校验分支各写一套。
 *
 * @author hwyz_leo
 */
public final class ServiceAfterSalesRules {

    private ServiceAfterSalesRules() {
    }

    /**
     * 售后服务组件固定文案 key（不可配置、不可作其它用途；顺序与需求/设计一致）
     */
    public static final List<String> FIXED_TEXT_KEYS = List.of(
            "service_after_sales_booking",
            "service_after_sales_paused",
            "service_after_sales_more",
            "service_after_sales_empty",
            "service_after_sales_error",
            "service_after_sales_login_required",
            "service_after_sales_unbound",
            "service_after_sales_location_unauthorized",
            "service_after_sales_location_unavailable",
            "service_after_sales_location_last_known");

    /**
     * 售后服务组件默认可配置标题文案 key（MKT-CMS-DSN-CR-016 §13）
     */
    public static final String TITLE_KEY = "service_after_sales_title";

    /**
     * 售后服务组件允许配置的标题文案 key 白名单（与保存/发布校验、元数据同源）
     */
    public static final List<String> TITLE_KEYS = List.of(TITLE_KEY);

    /**
     * 读取路径标题文案 key 兼容解析（旧配置缺字段/null 默认显示标题；显式空白隐藏；未知值安全回退默认）。
     *
     * @param storedRaw 持久化配置中的 titleKey 原始值
     * @return 规范化标题 key（绝不为 null；显式清空返回空串）
     */
    public static String titleKeyForView(Object storedRaw) {
        if (storedRaw == null) {
            return TITLE_KEY;
        }
        if (storedRaw instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return "";
            }
            // 合法值与未知脏数据均收敛到安全默认，绝不透传未知 key
            return TITLE_KEY;
        }
        // 非字符串脏数据容错，不输出未知值，回退安全默认
        return TITLE_KEY;
    }

    /**
     * 售后服务组件搜索半径最小值（米）
     */
    public static final int RADIUS_MIN = 100;

    /**
     * 售后服务组件搜索半径最大值（米）
     */
    public static final int RADIUS_MAX = 50000;

    /**
     * 售后服务组件搜索半径缺省值（米）
     */
    public static final int RADIUS_DEFAULT = 5000;

    /**
     * 是否展示缺省值（服务端求值基础值，仍受 conditions 控制）
     */
    public static final boolean VISIBLE_DEFAULT = true;

    /**
     * 售后服务组件四个可选跳转位字段名（保存/校验/下发统一顺序）
     */
    public static final List<String> TARGET_FIELDS = List.of(
            "imageTarget", "storeTarget", "bookingTarget", "moreTarget");

    /**
     * 售后服务组件跳转目标允许的类型（与 ServiceTargetType 保持一致）
     */
    public static final List<String> TARGET_TYPES = List.of("NATIVE", "H5", "NONE");

    /**
     * 读取路径目标视图（仅输出必要字段；缺失/非法/旧数据容错为 NONE）
     * <p>
     * NONE 仅 {@code type}；H5 仅 {@code type,url}；NATIVE 仅 {@code type,routeCode,params}。
     *
     * @param raw 已持久化或配置中的目标对象
     * @return 有序目标视图
     */
    public static Map<String, Object> targetView(Object raw) {
        Map<String, Object> none = new LinkedHashMap<>();
        none.put("type", "NONE");
        if (!(raw instanceof Map<?, ?> map)) {
            return none;
        }
        Object rawType = map.get("type");
        if (!(rawType instanceof String typeText)) {
            return none;
        }
        String type = typeText.trim().toUpperCase(Locale.ROOT);
        if ("H5".equals(type)) {
            Object rawUrl = map.get("url");
            if (!(rawUrl instanceof String url) || url.trim().isEmpty()) {
                return none;
            }
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("type", "H5");
            view.put("url", url);
            return view;
        }
        if ("NATIVE".equals(type)) {
            Object rawRoute = map.get("routeCode");
            if (!(rawRoute instanceof String routeCode) || routeCode.trim().isEmpty()) {
                return none;
            }
            Map<String, Object> params = new LinkedHashMap<>();
            Object rawParams = map.get("params");
            if (rawParams instanceof Map<?, ?> paramMap) {
                for (Map.Entry<?, ?> entry : paramMap.entrySet()) {
                    if (entry.getKey() instanceof String key && entry.getValue() instanceof String value) {
                        params.put(key, value);
                    }
                }
            }
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("type", "NATIVE");
            view.put("routeCode", routeCode);
            view.put("params", params);
            return view;
        }
        return none;
    }
}
