package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceConditionValidator;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceMediaValidator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 服务页子域域层对象装配。
 * <p>
 * 域层不依赖 Spring：白名单校验器与条件校验器由本配置按服务页配置显式装配；
 * 复用全局 UTC Clock（探索页域配置提供，便于集成测试使用可控时钟）。
 *
 * @author hwyz_leo
 */
@Configuration
public class ServiceDomainConfig {

    /**
     * 素材/图标/H5/NATIVE 白名单校验器
     *
     * @param properties       服务页配置
     * @param nativeProperties 全局 NATIVE 路由白名单配置
     * @return 校验器
     */
    @Bean
    public ServiceMediaValidator serviceMediaValidator(ServiceProperties properties,
                                                       NativeRouteProperties nativeProperties) {
        return new ServiceMediaValidator(new HashSet<>(properties.getAllowedAssetHosts()),
                new HashSet<>(properties.getAllowedH5Origins()),
                new HashSet<>(nativeProperties.getRouteCodes()),
                new HashSet<>(nativeProperties.getParamKeys()),
                new HashSet<>(properties.getAllowedResourceKeys()));
    }

    /**
     * 定向/灰度条件表达式白名单校验器
     *
     * @param properties 服务页配置
     * @return 校验器
     */
    @Bean
    public ServiceConditionValidator serviceConditionValidator(ServiceProperties properties) {
        return new ServiceConditionValidator(new HashSet<>(properties.getRegionCodes()),
                properties.getTargeting().getBucketCount());
    }

    /**
     * 定向上下文外部查询线程池（超时 fail-open；守护线程不阻塞应用退出）
     *
     * @return 线程池
     */
    @Bean(name = "serviceTargetingExecutor", destroyMethod = "shutdownNow")
    public ExecutorService serviceTargetingExecutor() {
        AtomicInteger counter = new AtomicInteger();
        return Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "service-targeting-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }
}
