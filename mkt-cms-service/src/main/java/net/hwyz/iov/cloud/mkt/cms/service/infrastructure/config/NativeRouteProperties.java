package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * APP 原生路由全局白名单配置（探索页、服务页共用）。
 * <p>
 * NATIVE 路由属于 APP 能力，不再由探索页/服务页子域分别维护；
 * 探索页与服务页的元数据下发和保存校验均以本配置为唯一来源。
 * 白名单默认空表示不允许任何 NATIVE 跳转，由部署环境显式配置，保持安全默认。
 *
 * @author hwyz_leo
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "cms.native")
public class NativeRouteProperties {

    /**
     * NATIVE 路由编码白名单（APP 已登记的既有原生路由）
     */
    private List<String> routeCodes = new ArrayList<>();

    /**
     * NATIVE 受控参数键白名单
     */
    private List<String> paramKeys = new ArrayList<>();
}
