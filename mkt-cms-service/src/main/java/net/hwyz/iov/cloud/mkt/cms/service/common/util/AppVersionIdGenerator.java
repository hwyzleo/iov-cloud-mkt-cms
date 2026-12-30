package net.hwyz.iov.cloud.mkt.cms.service.common.util;

import cn.hutool.core.util.IdUtil;

/**
 * App 版本管理子域业务标识生成器。
 *
 * @author hwyz_leo
 */
public final class AppVersionIdGenerator {

    private static final int RANDOM_LENGTH = 20;

    private AppVersionIdGenerator() {
    }

    /**
     * 版本业务标识（av_）
     */
    public static String versionId() {
        return "av_" + IdUtil.nanoId(RANDOM_LENGTH);
    }

    /**
     * 策略业务标识（ap_）
     */
    public static String policyId() {
        return "ap_" + IdUtil.nanoId(RANDOM_LENGTH);
    }

    /**
     * 操作日志业务标识（alog_）
     */
    public static String logId() {
        return "alog_" + IdUtil.nanoId(RANDOM_LENGTH);
    }
}
