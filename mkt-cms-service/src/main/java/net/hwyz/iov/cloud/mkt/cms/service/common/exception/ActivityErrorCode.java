package net.hwyz.iov.cloud.mkt.cms.service.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.hwyz.iov.cloud.framework.common.exception.ErrorCode;

/**
 * MKT-CMS 活动内容子域错误码（CMS 105000 错误码段）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.7 / D-025：数字码 105018～105023 与语义一一对应；
 * 认证/授权失败复用平台统一认证错误码，互动侧错误码由 mkt-comm 段承载，不在本枚举占号。
 *
 * @author hwyz_leo
 */
@Getter
@AllArgsConstructor
public enum ActivityErrorCode implements ErrorCode {

    /**
     * 字段/长度、时间先后、图集超限或元数据非法、富文本清洗后为空、卡片目标非法
     */
    ACTIVITY_INVALID_ARGUMENT("105018", "活动参数校验失败"),

    /**
     * 活动不存在，或手机请求未发布/已下线详情
     */
    ACTIVITY_NOT_FOUND("105019", "活动不存在或不可读"),

    /**
     * 活动草稿乐观锁冲突
     */
    ACTIVITY_VERSION_CONFLICT("105020", "活动版本冲突"),

    /**
     * expectedCurrentRevisionId 已过期或发布前提变化
     */
    ACTIVITY_PUBLISH_CONFLICT("105021", "活动发布前提失效"),

    /**
     * 同一 requestId 对应不同命令
     */
    ACTIVITY_IDEMPOTENCY_CONFLICT("105022", "活动幂等标识对应不同命令"),

    /**
     * 状态不允许（未发布下线、重复发布、草稿不可编辑）
     */
    ACTIVITY_STATE_CONFLICT("105023", "活动状态不允许该操作");

    private final String code;
    private final String message;
}
