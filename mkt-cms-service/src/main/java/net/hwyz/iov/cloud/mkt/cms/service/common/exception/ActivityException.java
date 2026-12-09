package net.hwyz.iov.cloud.mkt.cms.service.common.exception;

import net.hwyz.iov.cloud.framework.common.exception.BusinessException;
import net.hwyz.iov.cloud.framework.common.exception.ErrorCode;

/**
 * 活动内容子域业务异常。
 * <p>
 * 携带统一错误码与可读明细；明细不得包含活动正文或敏感个人信息。
 *
 * @author hwyz_leo
 */
public class ActivityException extends BusinessException {

    public ActivityException(ErrorCode errorCode) {
        super(errorCode);
    }

    public ActivityException(ErrorCode errorCode, String detail) {
        super(errorCode, detail);
    }

    public ActivityException(ErrorCode errorCode, Throwable cause) {
        super(errorCode, cause);
    }

    public ActivityException(ErrorCode errorCode, String detail, Throwable cause) {
        super(errorCode, detail);
        initCause(cause);
    }
}
