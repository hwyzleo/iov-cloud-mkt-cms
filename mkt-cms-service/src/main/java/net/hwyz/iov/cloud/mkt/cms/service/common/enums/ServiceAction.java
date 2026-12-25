package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

/**
 * 服务页操作留痕动作。
 *
 * @author hwyz_leo
 */
public enum ServiceAction {

    /**
     * 保存草稿
     */
    SAVE_DRAFT,

    /**
     * 发布页面（立即或定时）
     */
    PUBLISH,

    /**
     * 取消定时发布
     */
    CANCEL_SCHEDULE,

    /**
     * 立即下线
     */
    OFFLINE,

    /**
     * 调度器激活定时版本
     */
    SCHEDULE_ACTIVATE,

    /**
     * 调度器到期清除当前版本
     */
    SCHEDULE_EXPIRE,

    /**
     * 历史版本复制为新草稿
     */
    COPY_TO_DRAFT
}
