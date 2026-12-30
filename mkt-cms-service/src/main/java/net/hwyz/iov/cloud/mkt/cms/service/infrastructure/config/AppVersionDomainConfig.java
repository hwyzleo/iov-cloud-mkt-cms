package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import net.hwyz.iov.cloud.mkt.cms.service.domain.service.AppVersionRules;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashSet;

/**
 * App 版本管理子域域层对象装配。
 *
 * @author hwyz_leo
 */
@Configuration
public class AppVersionDomainConfig {

    /**
     * 平台/渠道/商店域名白名单规则（域层不依赖 Spring）
     *
     * @param properties App 版本配置
     * @return 规则
     */
    @Bean
    public AppVersionRules appVersionRules(AppVersionProperties properties) {
        return new AppVersionRules(new HashSet<>(properties.getAllowedPlatformChannels()),
                new HashSet<>(properties.getAllowedStoreHosts()));
    }
}
