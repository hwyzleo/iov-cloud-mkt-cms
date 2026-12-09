package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import net.hwyz.iov.cloud.mkt.comm.api.fallback.InteractionServiceFallbackFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 活动互动计数 Feign 客户端降级工厂注册。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.6：`mkt-comm-api` 的降级工厂位于 `net.hwyz.iov.cloud.mkt.comm.api` 包下，
 * 不在本服务组件扫描范围，需显式注册；降级保持 fail-closed（抛错），
 * 由 {@code CommActivityInteractionGatewayImpl} 归一为「计数不可用」。
 *
 * @author hwyz_leo
 */
@Configuration
public class ActivityInteractionFeignConfig {

    /**
     * 互动计数客户端降级工厂
     *
     * @return 降级工厂
     */
    @Bean
    public InteractionServiceFallbackFactory interactionServiceFallbackFactory() {
        return new InteractionServiceFallbackFactory();
    }
}
