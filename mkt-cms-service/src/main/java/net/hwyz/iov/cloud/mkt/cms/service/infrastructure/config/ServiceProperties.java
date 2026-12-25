package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 服务页编排子域配置（白名单、上限、调度与定向缓存参数）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27 / D-032：路由、图标、文案 key、条件取值均使用服务端白名单；
 * 白名单默认收敛（H5/NATIVE 默认空表示不允许任何外链），由部署环境显式配置，避免安全默认被绕过。
 *
 * @author hwyz_leo
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "cms.service")
public class ServiceProperties {

    /**
     * 服务页固定页面编码
     */
    public static final String PAGE_CODE = "SERVICE";

    /**
     * 唯一强兜底入口 key
     */
    public static final String REQUIRED_ENTRY_KEY = "roadside_assistance";

    /**
     * 默认入口 key 白名单（12 个唯一 key，13 个默认入口项中 roadside_assistance 在两区块复用）
     */
    public static final List<String> DEFAULT_ENTRY_KEYS = List.of(
            "pickup_delivery", "data_service", "roadside_assistance", "edit",
            "service_booking", "pickup_service", "vehicle_damage_report", "maintenance_report",
            "user_manual", "warranty_policy", "indicator_lights_explanation", "about_vehicle");

    /**
     * 默认文案 key 白名单（沿用 iOS 现有本地化 key：三区块标题 + 入口文案 key + 公告标题/正文占位 key；
     * 其中 pickup_delivery/pickup_service 仅为 entryKey/resourceKey，文案 key 分别为
     * pick_up_and_drop_off / pick_up_service）
     */
    public static final List<String> DEFAULT_TEXT_KEYS = List.of(
            "convenient_service", "vehicle_service", "vehicle_tools",
            "pick_up_and_drop_off", "data_service", "roadside_assistance", "edit",
            "service_booking", "pick_up_service", "vehicle_damage_report", "maintenance_report",
            "user_manual", "warranty_policy", "indicator_lights_explanation", "about_vehicle",
            "service_notice_title", "service_notice_body");

    /**
     * 素材/图标图片域名白名单（HTTPS host，可含端口）
     */
    private List<String> allowedAssetHosts = new ArrayList<>(
            List.of("openiov-1471221926.cos.ap-guangzhou.myqcloud.com"));

    /**
     * H5 origin 白名单（scheme://host[:port]）
     */
    private List<String> allowedH5Origins = new ArrayList<>();

    /**
     * NATIVE routeCode 白名单（本期线上不配置 NATIVE）
     */
    private List<String> nativeRouteCodes = new ArrayList<>();

    /**
     * NATIVE 受控参数键白名单
     */
    private List<String> nativeParamKeys = new ArrayList<>();

    /**
     * 入口 key 白名单
     */
    private List<String> allowedEntryKeys = new ArrayList<>(DEFAULT_ENTRY_KEYS);

    /**
     * 标题/副标题文案 key 白名单
     */
    private List<String> allowedTitleKeys = new ArrayList<>(DEFAULT_TEXT_KEYS);

    /**
     * 副标题文案 key 白名单（缺省沿用标题 key 白名单；null 始终允许）
     */
    private List<String> allowedSubtitleKeys = new ArrayList<>(DEFAULT_TEXT_KEYS);

    /**
     * 公告正文文案 key 白名单
     */
    private List<String> allowedBodyKeys = new ArrayList<>(DEFAULT_TEXT_KEYS);

    /**
     * 图标稳定资源 key 白名单（默认与入口 key 白名单对齐）
     */
    private List<String> allowedResourceKeys = new ArrayList<>(DEFAULT_ENTRY_KEYS);

    /**
     * 省级行政区划码白名单（regionCode 条件取值；空表示本期不开放地域条件）
     */
    private List<String> regionCodes = new ArrayList<>();

    /**
     * 服务宫格受控 style 白名单（不传 style 时保持未设置）
     */
    private List<String> gridStyles = new ArrayList<>(List.of("ICON_GRID"));

    /**
     * 服务宫格受控 props 键白名单
     */
    private List<String> gridPropKeys = new ArrayList<>();

    /**
     * 每页最多组件数（与探索页对齐）
     */
    private int maxComponents = 20;

    /**
     * 单组件最多条目数（与探索页对齐）
     */
    private int maxItemsPerComponent = 200;

    /**
     * 轮播间隔默认值（秒）
     */
    private int bannerIntervalDefault = 5;

    /**
     * 轮播间隔最小值（秒）
     */
    private int bannerIntervalMin = 3;

    /**
     * 轮播间隔最大值（秒）
     */
    private int bannerIntervalMax = 10;

    /**
     * 宫格列数默认值
     */
    private int gridColumnsDefault = 4;

    /**
     * 是否启用数据库调度器
     */
    private boolean schedulerEnabled = true;

    /**
     * 调度扫描间隔（毫秒，默认 30 秒，最长 60 秒验收边界内）
     */
    private long schedulerIntervalMs = 30000L;

    /**
     * 单批扫描上限
     */
    private int schedulerBatchSize = 50;

    /**
     * 定向/灰度上下文参数
     */
    private Targeting targeting = new Targeting();

    /**
     * 定向/灰度上下文缓存与超时。
     */
    @Data
    public static class Targeting {

        /**
         * 上下文查询结果短时缓存（秒），30~60 秒可配
         */
        private long cacheTtlSeconds = 45L;

        /**
         * 外部上下文查询超时（毫秒），超时 fail-open 默认版本
         */
        private long contextTimeoutMs = 300L;

        /**
         * AB 分桶总数（稳定哈希映射 0..bucketCount-1）
         */
        private int bucketCount = 100;
    }

    /**
     * 取允许的 title/subtitle/body key 集合
     *
     * @param keys 配置列表
     * @return 去重集合
     */
    public Set<String> keySet(List<String> keys) {
        Set<String> result = new LinkedHashSet<>();
        if (keys != null) {
            keys.stream().filter(value -> value != null && !value.trim().isEmpty())
                    .map(String::trim).forEach(result::add);
        }
        return result;
    }

    /**
     * 默认入口 key 列表（用于文档与测试）
     *
     * @return 入口 key 列表
     */
    public static List<String> defaultEntryKeys() {
        return Arrays.asList("pickup_delivery", "data_service", "roadside_assistance", "edit",
                "service_booking", "pickup_service", "vehicle_damage_report", "maintenance_report",
                "user_manual", "warranty_policy", "indicator_lights_explanation", "about_vehicle");
    }
}
