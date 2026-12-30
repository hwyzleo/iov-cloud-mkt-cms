package net.hwyz.iov.cloud.mkt.cms.service.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.hwyz.iov.cloud.framework.common.exception.ErrorCode;

/**
 * MKT-CMS App 版本管理子域错误码（CMS 105000 错误码段）。
 * <p>
 * MKT-CMS-DSN-CR-017 §5 / D-034：数字码 105031～105035 与 App 版本管理语义一一对应；
 * 认证/授权失败复用平台统一认证错误码，不在本枚举占号；105001～105030 语义不变。
 *
 * @author hwyz_leo
 */
@Getter
@AllArgsConstructor
public enum AppVersionErrorCode implements ErrorCode {

    /**
     * 平台/渠道/版本号格式/buildNumber/更新说明/商店 URL/ext/更新类型/策略最低版本/分页/时间等参数非法
     */
    APP_VERSION_INVALID_ARGUMENT("105031", "App版本参数校验失败"),

    /**
     * 指定 versionId 的版本记录不存在
     */
    APP_VERSION_NOT_FOUND("105032", "App版本不存在"),

    /**
     * 强制发布或启用/维护强制策略的前提不满足
     */
    APP_VERSION_CHANNEL_UNCONFIRMED("105033", "App版本渠道未确认或强制策略前提不满足"),

    /**
     * 版本或策略乐观锁 lockVersion 冲突（含策略不存在时 lockVersion≠0）
     */
    APP_VERSION_CONFLICT("105034", "App版本或策略版本冲突"),

    /**
     * 状态/唯一性冲突（重复版本号、非允许状态发布/停用、已发布重复发布等）
     */
    APP_VERSION_STATE_CONFLICT("105035", "App版本状态或唯一性冲突");

    private final String code;
    private final String message;
}
