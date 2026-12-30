package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

/**
 * App 版本管理操作动作（操作留痕）。
 *
 * @author hwyz_leo
 */
public enum AppVersionAction {

    /**
     * 新增版本
     */
    CREATE,

    /**
     * 编辑版本
     */
    EDIT,

    /**
     * 确认渠道已可下载
     */
    CONFIRM_CHANNEL,

    /**
     * 发布版本
     */
    PUBLISH,

    /**
     * 停用版本
     */
    DISABLE,

    /**
     * 保存/更新更新策略
     */
    POLICY_UPDATE
}
