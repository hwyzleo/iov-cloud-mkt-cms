package net.hwyz.iov.cloud.mkt.cms.service.common.exception;

import net.hwyz.iov.cloud.framework.common.exception.BusinessException;
import net.hwyz.iov.cloud.framework.common.exception.ErrorCode;

/**
 * 服务页编排子域业务异常。
 * <p>
 * 携带统一错误码与可读明细；明细不得包含草稿、待发布内容、部分页面或敏感个人信息。
 *
 * @author hwyz_leo
 */
public class ServiceException extends BusinessException {

    public ServiceException(ErrorCode errorCode) {
        super(errorCode);
    }

    public ServiceException(ErrorCode errorCode, String detail) {
        super(errorCode, detail);
    }

    public ServiceException(ErrorCode errorCode, Throwable cause) {
        super(errorCode, cause);
    }

    public ServiceException(ErrorCode errorCode, String detail, Throwable cause) {
        super(errorCode, detail);
        initCause(cause);
    }
}
