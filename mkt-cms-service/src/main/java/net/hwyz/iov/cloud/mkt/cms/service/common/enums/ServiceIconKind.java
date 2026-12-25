package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;

/**
 * 服务页图标类型。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.2：只存稳定资源 key（RESOURCE_KEY）或经校验 https CDN URL（IMAGE_URL），
 * 不接受 SF Symbol 名等平台私有图标标识。
 *
 * @author hwyz_leo
 */
public enum ServiceIconKind {

    /**
     * 服务端白名单图标资源 key
     */
    RESOURCE_KEY,

    /**
     * 经校验的 HTTPS CDN 图片 URL（白名单素材域名）
     */
    IMAGE_URL;

    /**
     * 解析图标类型
     *
     * @param value 图标类型字符串
     * @return 图标类型
     */
    public static ServiceIconKind parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "图标类型不能为空");
        }
        for (ServiceIconKind kind : values()) {
            if (kind.name().equalsIgnoreCase(value.trim())) {
                return kind;
            }
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                "不支持的服务页图标类型: " + value);
    }
}
