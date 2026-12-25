package net.hwyz.iov.cloud.mkt.cms.service.domain.port;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceVehicleContext;

import java.util.Optional;

/**
 * 服务页定向上下文-车主/绑定车辆/车型域端口。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.6：mkt-cms 基于可信账号向 iov-cloud-iov-tsp 关系查询与车型查询；
 * 当前仓库无现成 TSP/VSO 依赖，故定义域端口 + 适配器（默认安全不可用，fail-open 回退默认版本），
 * 单测/IT 以 mock 端口隔离，真实联调留待部署环境验证。
 *
 * @author hwyz_leo
 */
public interface ServiceVehicleContextGateway {

    /**
     * 查询账号的车主/绑定车辆与车型上下文
     *
     * @param accountId 可信账号标识（来自 SGW 注入头）
     * @return 上下文；缺失/未绑定时返回 empty
     */
    Optional<ServiceVehicleContext> fetch(String accountId);
}
