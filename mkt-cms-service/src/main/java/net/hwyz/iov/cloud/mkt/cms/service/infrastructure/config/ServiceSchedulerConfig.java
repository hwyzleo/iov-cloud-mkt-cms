package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 服务页调度开关。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.4：使用 MySQL 状态机 + 行锁 + 批量扫描，默认每 30 秒执行；
 * 可通过 {@code cms.service.scheduler-enabled=false} 在无需调度的环境关闭（测试隔离）。
 *
 * @author hwyz_leo
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "cms.service", name = "scheduler-enabled", havingValue = "true",
        matchIfMissing = true)
public class ServiceSchedulerConfig {
}
