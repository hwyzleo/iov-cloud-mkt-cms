package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServiceScheduleTxService;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * 服务页定时生效/到期调度器。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.4：默认每 30 秒按索引批量扫描到期记录（最长 60 秒验收边界），
 * 在同一事务中激活待生效版本或清除已到期当前指针；重复执行或重启不重复切换。
 *
 * @author hwyz_leo
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "cms.service", name = "scheduler-enabled", havingValue = "true",
        matchIfMissing = true)
public class ServicePageScheduler {

    private final ServicePageRepository pageRepository;
    private final ServiceScheduleTxService scheduleTxService;
    private final ServiceProperties properties;
    private final Clock clock;

    /**
     * 定时扫描（默认 30 秒）
     */
    @Scheduled(fixedDelayString = "${cms.service.scheduler-interval-ms:30000}")
    public void scan() {
        Instant now = Instant.now(clock);
        int batchSize = Math.max(1, properties.getSchedulerBatchSize());
        try {
            List<ServicePage> due = pageRepository.findDueSchedules(now, batchSize);
            for (ServicePage page : due) {
                try {
                    scheduleTxService.activate(page.getPageId());
                } catch (RuntimeException e) {
                    log.warn("服务页定时激活失败: releaseId={}, message={}", page.getPageId(), e.getMessage());
                }
            }
            List<ServicePage> expired = pageRepository.findExpiredCurrent(now, batchSize);
            for (ServicePage page : expired) {
                try {
                    scheduleTxService.expire(page.getPageId());
                } catch (RuntimeException e) {
                    log.warn("服务页到期清除失败: releaseId={}, message={}", page.getPageId(), e.getMessage());
                }
            }
        } catch (RuntimeException e) {
            log.warn("服务页调度扫描失败: {}", e.getMessage());
        }
    }
}
