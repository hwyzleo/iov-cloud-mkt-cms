package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 能源服务组件 {@code SERVICE_ENERGY} 受控配置与文案 key 唯一权威口径。
 * <p>
 * MKT-CMS-DSN-CR-014 §2 / §3：组件层平铺受控 Schema（titleKey/visible/radiusMeters/onlyAvailable/sourceScope），
 * v0.3 追加三个可选跳转位（mapTarget/stationTarget/moreTarget），均沿用 ServiceTarget 判别联合契约；
 * 元数据下发与服务端保存/发布校验必须同源读取本类常量，禁止前后端或不同校验分支各写一套。
 *
 * @author hwyz_leo
 */
public final class ServiceEnergyRules {

    private ServiceEnergyRules() {
    }

    /**
     * 能源组件可配置标题文案 key（唯一白名单）
     */
    public static final String TITLE_KEY = "service_energy_title";

    /**
     * 能源组件可配置标题文案 key 白名单（仅 1 个；可空表示不显示标题行）
     */
    public static final List<String> TITLE_KEYS = List.of(TITLE_KEY);

    /**
     * 能源组件固定文案 key（不可配置为标题）
     */
    public static final List<String> FIXED_TEXT_KEYS = List.of(
            "service_energy_empty",
            "service_energy_no_available",
            "service_energy_error",
            "service_energy_simulated",
            "service_energy_more");

    /**
     * 组件文案 key 全集（标题 1 + 固定 5 = 6，中英 key 集合一致）
     */
    public static final List<String> ALL_TEXT_KEYS = List.of(
            TITLE_KEY,
            "service_energy_empty",
            "service_energy_no_available",
            "service_energy_error",
            "service_energy_simulated",
            "service_energy_more");

    /**
     * 搜索半径最小值（米）
     */
    public static final int RADIUS_MIN = 100;

    /**
     * 搜索半径最大值（米）
     */
    public static final int RADIUS_MAX = 50000;

    /**
     * 搜索半径缺省值（米）
     */
    public static final int RADIUS_DEFAULT = 5000;

    /**
     * 数据来源范围枚举（仅此三值）
     */
    public static final List<String> SOURCE_SCOPES = List.of("ALL", "REAL", "SIMULATED");

    /**
     * 数据来源范围缺省值
     */
    public static final String SOURCE_SCOPE_DEFAULT = "ALL";

    /**
     * 是否仅展示可用站点缺省值
     */
    public static final boolean ONLY_AVAILABLE_DEFAULT = false;

    /**
     * 是否展示缺省值（服务端求值基础值，仍受 conditions 控制）
     */
    public static final boolean VISIBLE_DEFAULT = true;

    /**
     * 能源组件三个可选跳转位字段名（保存/校验/下发统一顺序）
     */
    public static final List<String> TARGET_FIELDS = List.of("mapTarget", "stationTarget", "moreTarget");

    /**
     * 能源组件跳转目标允许的类型（与 ServiceTargetType 保持一致）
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
