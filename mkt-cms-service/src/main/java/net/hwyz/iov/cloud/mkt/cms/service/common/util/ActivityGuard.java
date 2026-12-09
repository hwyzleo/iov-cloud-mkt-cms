package net.hwyz.iov.cloud.mkt.cms.service.common.util;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityException;
import org.springframework.util.StringUtils;

/**
 * 活动内容子域应用层通用校验。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.7：活动子域参数校验统一返回 105018，不复用探索页 105009，
 * 避免错误码串域。
 *
 * @author hwyz_leo
 */
public final class ActivityGuard {

    private ActivityGuard() {
    }

    public static String requireOperator(String operator) {
        if (!StringUtils.hasText(operator)) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    "无法从安全上下文识别操作人");
        }
        return operator.trim();
    }

    public static String requireText(String value, String field, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT, field + " 不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    field + " 长度不得超过 " + maxLength);
        }
        return trimmed;
    }

    public static String optionalText(String value, String field, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                    field + " 长度不得超过 " + maxLength);
        }
        return trimmed;
    }

    public static int requireLockVersion(Integer lockVersion) {
        if (lockVersion == null || lockVersion < 0) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT, "乐观锁版本不能为空且不得为负");
        }
        return lockVersion;
    }

    public static int requirePositive(Integer value, String field) {
        if (value == null || value <= 0) {
            throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT, field + " 必须为正整数");
        }
        return value;
    }
}
