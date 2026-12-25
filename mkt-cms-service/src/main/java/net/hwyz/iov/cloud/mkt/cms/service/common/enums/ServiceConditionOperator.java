package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;

/**
 * 服务页定向/灰度受控条件运算符。
 *
 * @author hwyz_leo
 */
public enum ServiceConditionOperator {

    /**
     * 等于
     */
    EQ,

    /**
     * 不等于
     */
    NE,

    /**
     * 属于集合
     */
    IN,

    /**
     * 不属于集合
     */
    NOT_IN;

    /**
     * 解析条件运算符
     *
     * @param value 运算符字符串
     * @return 运算符
     */
    public static ServiceConditionOperator parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "条件运算符不能为空");
        }
        for (ServiceConditionOperator operator : values()) {
            if (operator.name().equalsIgnoreCase(value.trim())) {
                return operator;
            }
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                "不支持的服务页条件运算符: " + value);
    }
}
