package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 探索页聚合搜索并行装配线程池。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.3 / D-031-2：三数据源（mkt-comm / sec-ciam / CMS 活动）并行调用，
 * 单次请求最多 3 个并行任务；线程池固定大小并有界队列，避免搜索流量放大拖垮服务。
 * 线程按需创建并守护化，服务关闭时 {@code shutdown()} 释放。
 *
 * @author hwyz_leo
 */
@Slf4j
@Configuration
public class ExploreSearchExecutorConfig {

    /**
     * 聚合搜索并行线程池（线程数取 {@code cms.explore.search.pool-size}）
     *
     * @param properties 探索页配置
     * @return 线程池
     */
    @Bean(name = "exploreSearchExecutor", destroyMethod = "shutdown")
    public ExecutorService exploreSearchExecutor(ExploreProperties properties) {
        int poolSize = Math.max(1, properties.getSearch().getPoolSize());
        AtomicInteger sequence = new AtomicInteger(1);
        ThreadFactory threadFactory = runnable -> {
            Thread thread = new Thread(runnable, "explore-search-" + sequence.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
        return new ThreadPoolExecutor(poolSize, poolSize, 60L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(poolSize * 16), threadFactory,
                new ThreadPoolExecutor.AbortPolicy());
    }
}
