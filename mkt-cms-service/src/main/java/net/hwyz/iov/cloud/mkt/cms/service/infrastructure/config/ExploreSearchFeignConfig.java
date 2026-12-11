package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import net.hwyz.iov.cloud.mkt.comm.api.fallback.CommunitySearchServiceFallbackFactory;
import net.hwyz.iov.cloud.sec.ciam.api.fallback.CiamUserServiceFallbackFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 探索页聚合搜索 Feign 客户端降级工厂注册。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.3：`mkt-comm-api` 的
 * {@link CommunitySearchServiceFallbackFactory} 与 `sec-ciam-api` 的
 * {@link CiamUserServiceFallbackFactory} 均位于对方 API 包下，不在本服务组件扫描范围，需显式注册。
 * <p>
 * 降级语义：两个工厂均返回 {@code null} 表示「服务不可用」，与 Feign 直抛异常一致，
 * 由 {@code CommCommunitySearchGatewayImpl} / {@code CiamUserSearchGatewayImpl} 归一为域级
 * {@code unavailable=true}（AC-133、INV-042）。
 * <p>
 * 说明（实现对齐，2026-12-11）：本服务沿用仓库既有口径，
 * <b>不</b>全局开启 {@code spring.cloud.openfeign.circuitbreaker.enabled}
 * （mkt-comm 亦为此口径，避免改变既有 Feign 原始 HTTP 语义）；降级工厂在此注册，
 * 网关实现同时 try/catch 归一，二者语义一致。若后续启用熔断，无需再改代码。
 *
 * @author hwyz_leo
 */
@Configuration
public class ExploreSearchFeignConfig {

    /**
     * 社区聚合搜索客户端降级工厂
     *
     * @return 降级工厂
     */
    @Bean
    public CommunitySearchServiceFallbackFactory communitySearchServiceFallbackFactory() {
        return new CommunitySearchServiceFallbackFactory();
    }

    /**
     * 用户聚合搜索客户端降级工厂
     *
     * @return 降级工厂
     */
    @Bean
    public CiamUserServiceFallbackFactory ciamUserServiceFallbackFactory() {
        return new CiamUserServiceFallbackFactory();
    }
}
