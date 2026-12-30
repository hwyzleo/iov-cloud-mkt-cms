package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

/**
 * App 版本状态。
 * <p>
 * MKT-CMS-DSN-CR-017 §4 / §6：状态只由服务端显式流转，不接受客户端传入。
 *
 * @author hwyz_leo
 */
public enum AppVersionStatus {

    /**
     * 草稿
     */
    DRAFT,

    /**
     * 已发布（移动端检查可见）
     */
    PUBLISHED,

    /**
     * 已停用（移动端检查不可见，记录保留）
     */
    DISABLED
}
