package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import net.hwyz.iov.cloud.mkt.comm.api.fallback.CommunityFeedServiceFallbackFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 探索页社区只读 Feign 客户端降级工厂注册。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.5：`mkt-comm-api` 中的降级工厂位于 `net.hwyz.iov.cloud.mkt.comm.api`
 * 包下，不在本服务组件扫描范围，需显式注册；降级保持 fail-closed（抛错），
 * 由 {@code CommCommunityGatewayImpl} 归一为 105016 后由应用层按组件降级。
 *
 * @author hwyz_leo
 */
@Configuration
public class ExploreCommunityFeignConfig {

    /**
     * 社区只读客户端降级工厂
     *
     * @return 降级工厂
     */
    @Bean
    public CommunityFeedServiceFallbackFactory communityFeedServiceFallbackFactory() {
        return new CommunityFeedServiceFallbackFactory();
    }
}
