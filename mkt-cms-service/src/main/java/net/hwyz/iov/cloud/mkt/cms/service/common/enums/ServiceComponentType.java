package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;

/**
 * 服务页组件类型注册表（独立命名空间，与探索页组件类型无关）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.3 / D-032-3：首期仅开放受控注册表内三类组件，
 * 不支持可执行任意脚本或任意嵌套的低代码组件。
 *
 * @author hwyz_leo
 */
public enum ServiceComponentType {

    /**
     * 服务宫格（columns=2/3/4，默认 4；含条目）
     */
    SERVICE_GRID,

    /**
     * 服务轮播（intervalSeconds=3~10，默认 5；条目含 imageUrl）
     */
    SERVICE_BANNER,

    /**
     * 服务公告（纯静态 titleKey + bodyKey，无 items）
     */
    SERVICE_NOTICE;

    /**
     * 是否必须为空条目（公告纯静态，不支持实时数据源）
     *
     * @return true 表示禁止条目
     */
    public boolean zeroItem() {
        return this == SERVICE_NOTICE;
    }

    /**
     * 是否为动态数据组件（本期无动态组件，预留 seam；含动态标记时禁用 ETag/304）
     *
     * @return false 表示本期均为静态组件
     */
    public boolean dynamic() {
        return false;
    }

    /**
     * 解析组件类型（大小写不敏感，非法直接 105024，不静默纠正）
     *
     * @param value 组件类型字符串
     * @return 组件类型
     */
    public static ServiceComponentType parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "组件类型不能为空");
        }
        for (ServiceComponentType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                "不支持的服务页组件类型: " + value);
    }
}
