package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import java.util.List;

/**
 * 能源服务组件 {@code SERVICE_ENERGY} 受控配置与文案 key 唯一权威口径。
 * <p>
 * MKT-CMS-DSN-CR-014 §2 / §3：组件层平铺受控 Schema（titleKey/visible/radiusMeters/onlyAvailable/sourceScope），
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
}
