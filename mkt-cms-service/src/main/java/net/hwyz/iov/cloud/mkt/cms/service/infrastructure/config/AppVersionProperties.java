package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * App 版本管理子域配置（平台/渠道白名单与商店域名白名单）。
 * <p>
 * MKT-CMS-DSN-CR-017 §4 / §10：扩展平台与渠道仅调整白名单配置，不改表结构；
 * 商店 URL 仅允许配置白名单内的 HTTPS host。
 *
 * @author hwyz_leo
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "cms.app-version")
public class AppVersionProperties {

    /**
     * 允许的平台+渠道组合（PLATFORM:CHANNEL），默认仅 iOS 的 App Store
     */
    private List<String> allowedPlatformChannels = new ArrayList<>(List.of("IOS:APP_STORE"));

    /**
     * 允许的 App Store 域名白名单（HTTPS Absolute URL host）
     */
    private List<String> allowedStoreHosts = new ArrayList<>(
            List.of("apps.apple.com", "itunes.apple.com"));
}
