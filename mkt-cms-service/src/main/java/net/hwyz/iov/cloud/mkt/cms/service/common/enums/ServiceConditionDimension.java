package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;

/**
 * 服务页定向/灰度受控条件维度（MKT-CMS-DSN-CR-013 §27.6）。
 * <p>
 * 只接受服务端可信上下文来源：App 版本/渠道、登录态、车主/绑定车辆、车型、
 * 客户端显式授权上报的省级区划码（本期不上报）、服务端稳定分桶；不接受客户端自报画像或定位。
 *
 * @author hwyz_leo
 */
public enum ServiceConditionDimension {

    /**
     * App 版本（客户端标准头，SGW 透传）
     */
    APP_VERSION,

    /**
     * 渠道/客户端类型（客户端标准头，SGW 透传）
     */
    CHANNEL,

    /**
     * 登录态（SGW 注入 X-User-Id / X-Account-Id）
     */
    LOGIN,

    /**
     * 车主/是否绑定车辆（服务端基于账号查询 TSP 关系，失败 fail-open）
     */
    OWNER_BOUND,

    /**
     * 车型（服务端基于绑定车辆查询，失败 fail-open）
     */
    VEHICLE_MODEL,

    /**
     * 省级行政区划码（客户端显式授权上报白名单，本期不上报）
     */
    REGION_CODE,

    /**
     * AB 分桶（服务端按账号/设备稳定标识哈希，稳定映射）
     */
    AB_BUCKET;

    /**
     * 解析条件维度
     *
     * @param value 维度字符串
     * @return 维度
     */
    public static ServiceConditionDimension parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "条件维度不能为空");
        }
        for (ServiceConditionDimension dimension : values()) {
            if (dimension.name().equalsIgnoreCase(value.trim())) {
                return dimension;
            }
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                "不支持的服务页条件维度: " + value);
    }
}
