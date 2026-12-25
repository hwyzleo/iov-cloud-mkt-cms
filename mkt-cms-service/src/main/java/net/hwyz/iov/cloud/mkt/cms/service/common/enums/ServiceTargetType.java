package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;

/**
 * 服务页条目跳转目标类型（判别联合）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.3 / INV-045：只允许 NATIVE / H5 / NONE；
 * NATIVE routeCode 与 H5 origin 均由服务端白名单约束（线上默认不配置 NATIVE）。
 *
 * @author hwyz_leo
 */
public enum ServiceTargetType {

    /**
     * 原生路由（白名单 routeCode + 受控参数）
     */
    NATIVE,

    /**
     * H5 外跳（白名单 origin 的绝对 HTTPS）
     */
    H5,

    /**
     * 无跳转（默认，点击敬请期待）
     */
    NONE;

    /**
     * 解析目标类型
     *
     * @param value 目标类型字符串
     * @return 目标类型
     */
    public static ServiceTargetType parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "目标类型不能为空");
        }
        for (ServiceTargetType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                "不支持的服务页目标类型: " + value);
    }
}
