package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceConditionOperator;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceConditionList;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 服务页定向/灰度条件求值（服务端求值，仅下发结果）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.6 / INV-047 / INV-048：无条件列表恒命中；
 * 多个条件为 AND；上下文缺失或取值未知时按未命中处理（页面级随后回退默认版本，组件/条目级不下发隐藏内容）。
 *
 * @author hwyz_leo
 */
public final class ServiceConditionMatcher {

    private ServiceConditionMatcher() {
    }

    /**
     * 判断条件列表是否命中
     *
     * @param conditions 规范化条件列表
     * @param context    可信上下文
     * @return true 表示命中（无条件恒 true）
     */
    public static boolean matches(List<Map<String, Object>> conditions, ServiceTargetingContext context) {
        if (ServiceConditionList.isEmpty(conditions)) {
            return true;
        }
        if (context == null) {
            return false;
        }
        for (Map<String, Object> condition : conditions) {
            if (!matchesOne(condition, context)) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesOne(Map<String, Object> condition, ServiceTargetingContext context) {
        String dimension = condition.get("dimension") == null ? null : String.valueOf(condition.get("dimension"));
        String operatorValue = condition.get("operator") == null
                ? null : String.valueOf(condition.get("operator"));
        Object rawValues = condition.get("values");
        if (dimension == null || operatorValue == null || !(rawValues instanceof List<?> rawList)) {
            return false;
        }
        ServiceConditionOperator operator;
        try {
            operator = ServiceConditionOperator.parse(operatorValue);
        } catch (RuntimeException e) {
            return false;
        }
        String actual = context.valueOf(dimension);
        if (actual == null) {
            return false;
        }
        List<String> expected = new ArrayList<>();
        for (Object value : rawList) {
            if (value != null) {
                expected.add(String.valueOf(value));
            }
        }
        boolean contains = expected.contains(actual);
        return switch (operator) {
            case EQ -> contains;
            case NE -> !contains;
            case IN -> contains;
            case NOT_IN -> !contains;
        };
    }
}
