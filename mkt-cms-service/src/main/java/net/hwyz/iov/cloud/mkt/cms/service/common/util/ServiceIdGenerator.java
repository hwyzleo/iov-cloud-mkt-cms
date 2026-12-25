package net.hwyz.iov.cloud.mkt.cms.service.common.util;

import cn.hutool.core.util.IdUtil;

/**
 * 服务页业务标识生成器。
 * <p>
 * 标识由服务端生成，前缀与不可变对象类型对应；与探索页标识命名空间隔离。
 *
 * @author hwyz_leo
 */
public final class ServiceIdGenerator {

    private static final int RANDOM_LENGTH = 20;

    private ServiceIdGenerator() {
    }

    /**
     * 服务页草稿页面标识（sp_）
     */
    public static String pageId() {
        return "sp_" + IdUtil.nanoId(RANDOM_LENGTH);
    }

    /**
     * 服务页发布版本标识（sr_）
     */
    public static String releaseId() {
        return "sr_" + IdUtil.nanoId(RANDOM_LENGTH);
    }

    /**
     * 服务页组件标识（sc_）
     */
    public static String componentId() {
        return "sc_" + IdUtil.nanoId(RANDOM_LENGTH);
    }

    /**
     * 服务页条目标识（si_）
     */
    public static String itemId() {
        return "si_" + IdUtil.nanoId(RANDOM_LENGTH);
    }

    /**
     * 服务页操作留痕标识（sop_）
     */
    public static String operationId() {
        return "sop_" + IdUtil.nanoId(RANDOM_LENGTH);
    }
}
