package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.external;

import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceVehicleContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ServiceVehicleContextGateway;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 服务页车主/车辆上下文默认适配器（安全不可用，fail-open）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.6：当前仓库未接入 iov-cloud-iov-tsp / VSO 依赖，
 * 默认返回 empty，上层按「维度缺失 → 回退默认版本」处理；接入真实 TSP/VSO 客户端后替换为
 * 带连接/读取超时的 Feign 适配器（契约类型仅限 infrastructure 层）。
 *
 * @author hwyz_leo
 */
@Slf4j
@Component
public class UnavailableServiceVehicleContextGateway implements ServiceVehicleContextGateway {

    @Override
    public Optional<ServiceVehicleContext> fetch(String accountId) {
        // 真实 TSP 关系查询与 VSO 车型查询依赖当前仓库未引入；fail-open，不阻断、不伪造
        return Optional.empty();
    }
}
