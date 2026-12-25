package net.hwyz.iov.cloud.mkt.cms.service.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.hwyz.iov.cloud.framework.common.exception.ErrorCode;

/**
 * MKT-CMS 服务页编排子域错误码（CMS 105000 错误码段）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.8 / D-032：数字码 105024～105030 与服务页子域语义一一对应；
 * 认证/授权失败复用平台统一认证错误码，不在本枚举占号；105001～105023 语义不变。
 *
 * @author hwyz_leo
 */
@Getter
@AllArgsConstructor
public enum ServiceErrorCode implements ErrorCode {

    /**
     * 参数/组件/条目/target/图标/文案 key/条件表达式非法；组件/条目超限；强兜底缺失
     */
    SERVICE_INVALID_ARGUMENT("105024", "服务页参数校验失败"),

    /**
     * 服务页无当前有效发布版本
     */
    SERVICE_PAGE_NOT_FOUND("105025", "服务页当前无有效页面"),

    /**
     * 服务页草稿乐观锁冲突
     */
    SERVICE_VERSION_CONFLICT("105026", "服务页版本冲突"),

    /**
     * expectedReleaseId 过期或发布前提变化
     */
    SERVICE_PUBLISH_CONFLICT("105027", "服务页发布前提失效"),

    /**
     * requestId 对应不同命令
     */
    SERVICE_IDEMPOTENCY_CONFLICT("105028", "服务页幂等标识对应不同命令"),

    /**
     * 已存在待生效版本或调度状态不允许操作
     */
    SERVICE_SCHEDULE_CONFLICT("105029", "服务页调度冲突"),

    /**
     * 定向上下文数据源异常或无法安全回退默认版本
     */
    SERVICE_TEMPORARILY_UNAVAILABLE("105030", "服务页服务暂不可用");

    private final String code;
    private final String message;
}
