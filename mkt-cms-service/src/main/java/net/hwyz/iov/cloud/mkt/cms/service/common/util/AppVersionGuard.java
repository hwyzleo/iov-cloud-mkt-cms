package net.hwyz.iov.cloud.mkt.cms.service.common.util;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import org.springframework.util.StringUtils;

/**
 * App 版本管理子域应用层通用校验。
 * <p>
 * MKT-CMS-DSN-CR-017：参数校验统一返回 105031，不串用其他子域错误码。
 *
 * @author hwyz_leo
 */
public final class AppVersionGuard {

    private AppVersionGuard() {
    }

    /**
     * 校验并返回操作人（安全上下文缺失不静默伪造）
     *
     * @param operator 操作人
     * @return 去空白后的操作人
     */
    public static String requireOperator(String operator) {
        if (!StringUtils.hasText(operator)) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    "无法从安全上下文识别操作人");
        }
        return operator.trim();
    }

    /**
     * 校验必填文本与最大长度
     *
     * @param value     文本
     * @param field     字段描述
     * @param maxLength 最大长度
     * @return 去空白后的文本
     */
    public static String requireText(String value, String field, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    field + " 不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    field + " 长度不得超过 " + maxLength);
        }
        return trimmed;
    }

    /**
     * 校验可选文本长度（空值返回 null）
     *
     * @param value     文本
     * @param field     字段描述
     * @param maxLength 最大长度
     * @return 去空白后的文本（空值返回 null）
     */
    public static String optionalText(String value, String field, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    field + " 长度不得超过 " + maxLength);
        }
        return trimmed;
    }

    /**
     * 校验乐观锁版本（必填且不得为负）
     *
     * @param lockVersion 版本
     * @return 版本
     */
    public static int requireLockVersion(Integer lockVersion) {
        if (lockVersion == null || lockVersion < 0) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    "lockVersion 不能为空且不得为负");
        }
        return lockVersion;
    }

    /**
     * 校验并返回页码（默认 1，≥1）
     *
     * @param pageNum 页码
     * @return 页码
     */
    public static int pageNum(Integer pageNum) {
        if (pageNum == null) {
            return 1;
        }
        if (pageNum < 1) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    "pageNum 必须大于等于 1");
        }
        return pageNum;
    }

    /**
     * 校验并返回页大小（默认 10，1～100）
     *
     * @param pageSize 页大小
     * @return 页大小
     */
    public static int pageSize(Integer pageSize) {
        if (pageSize == null) {
            return 10;
        }
        if (pageSize < 1 || pageSize > 100) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    "pageSize 必须在 1～100 之间");
        }
        return pageSize;
    }
}
