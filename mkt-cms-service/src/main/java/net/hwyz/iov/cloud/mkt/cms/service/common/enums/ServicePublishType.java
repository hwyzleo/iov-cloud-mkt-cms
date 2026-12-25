package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;

/**
 * 服务页页面发布类型。
 *
 * @author hwyz_leo
 */
public enum ServicePublishType {

    /**
     * 立即发布
     */
    IMMEDIATE,

    /**
     * 定时发布
     */
    SCHEDULED;

    /**
     * 解析发布类型
     *
     * @param value 发布类型字符串
     * @return 发布类型
     */
    public static ServicePublishType parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "发布类型不能为空");
        }
        for (ServicePublishType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                "不支持的服务页发布类型: " + value);
    }
}
