package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ActivityException;

import java.time.Instant;

/**
 * 活动展示状态（由服务端时间实时推导，不落库）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.2 / D-023：根状态只有 PUBLISHED / OFFLINE，
 * UPCOMING / ONGOING / ENDED 由 startAt、endAt 与服务端当前时间推导；
 * 不引入调度任务改写根状态，过期不回退、不自动重新上线。
 *
 * @author hwyz_leo
 */
public enum ActivityPhase {

    /**
     * 未开始
     */
    UPCOMING,

    /**
     * 进行中
     */
    ONGOING,

    /**
     * 已结束
     */
    ENDED;

    /**
     * 按服务端时间推导展示状态
     *
     * @param startAt 开始时间
     * @param endAt   结束时间
     * @param now     服务端当前时间
     * @return 展示状态
     */
    public static ActivityPhase of(Instant startAt, Instant endAt, Instant now) {
        if (now.isBefore(startAt)) {
            return UPCOMING;
        }
        return now.isBefore(endAt) ? ONGOING : ENDED;
    }

    /**
     * 解析展示状态（管理端筛选参数）
     *
     * @param value 状态字符串
     * @return 展示状态；空值返回 null
     */
    public static ActivityPhase parseNullable(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        for (ActivityPhase phase : values()) {
            if (phase.name().equalsIgnoreCase(value.trim())) {
                return phase;
            }
        }
        throw new ActivityException(ActivityErrorCode.ACTIVITY_INVALID_ARGUMENT,
                "不支持的活动展示状态: " + value);
    }
}
