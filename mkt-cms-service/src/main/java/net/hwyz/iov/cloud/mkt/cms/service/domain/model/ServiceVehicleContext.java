package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 服务页定向上下文：车主/绑定车辆与车型（服务端从 TSP/VSO 关系查询）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ServiceVehicleContext {

    /**
     * 是否车主且已绑定车辆
     */
    private final boolean ownerBound;

    /**
     * 车型标识/名称（可空）
     */
    private final String vehicleModel;
}
