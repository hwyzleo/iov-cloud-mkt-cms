package net.hwyz.iov.cloud.mkt.cms.service.common.exception;

import net.hwyz.iov.cloud.framework.common.exception.BusinessException;
import net.hwyz.iov.cloud.framework.common.exception.ErrorCode;

/**
 * App 版本管理子域业务异常。
 * <p>
 * 携带统一错误码与可读明细；明细不得包含未发布草稿、策略内部数据或敏感信息。
 *
 * @author hwyz_leo
 */
public class AppVersionException extends BusinessException {

    public AppVersionException(ErrorCode errorCode) {
        super(errorCode);
    }

    public AppVersionException(ErrorCode errorCode, String detail) {
        super(errorCode, detail);
    }

    public AppVersionException(ErrorCode errorCode, Throwable cause) {
        super(errorCode, cause);
    }

    public AppVersionException(ErrorCode errorCode, String detail, Throwable cause) {
        super(errorCode, detail);
        initCause(cause);
    }
}
