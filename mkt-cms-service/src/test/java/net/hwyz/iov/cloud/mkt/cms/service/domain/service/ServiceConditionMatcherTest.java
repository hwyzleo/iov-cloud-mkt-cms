package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceConditionDimension;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceConditionOperator;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 服务页定向/灰度条件求值单元测试。
 *
 * @author hwyz_leo
 */
@DisplayName("服务页条件求值")
class ServiceConditionMatcherTest {

    @Test
    @DisplayName("无条件恒命中；多条件 AND；缺失上下文按未命中 fail-closed")
    void 条件求值() {
        ServiceTargetingContext context = ServiceTargetingContext.builder()
                .appVersion("8.1.0").channel("iOS").login(true).ownerBound(true)
                .vehicleModel("M1").regionCode("440000").abBucket("7").build();
        assertTrue(ServiceConditionMatcher.matches(null, context));
        assertTrue(ServiceConditionMatcher.matches(List.of(), context));

        List<Map<String, Object>> conditions = List.of(
                condition(ServiceConditionDimension.APP_VERSION, ServiceConditionOperator.EQ, "8.1.0"),
                condition(ServiceConditionDimension.AB_BUCKET, ServiceConditionOperator.IN, "7", "8"),
                condition(ServiceConditionDimension.OWNER_BOUND, ServiceConditionOperator.EQ, "true"));
        assertTrue(ServiceConditionMatcher.matches(conditions, context));
        assertFalse(ServiceConditionMatcher.matches(conditions, ServiceTargetingContext.empty()));
        assertTrue(ServiceConditionMatcher.matches(List.of(
                condition(ServiceConditionDimension.APP_VERSION, ServiceConditionOperator.NE, "9.0.0")),
                context));
        assertTrue(ServiceConditionMatcher.matches(List.of(
                condition(ServiceConditionDimension.CHANNEL, ServiceConditionOperator.NOT_IN, "Android")),
                context));
        assertFalse(ServiceConditionMatcher.matches(List.of(
                condition(ServiceConditionDimension.CHANNEL, ServiceConditionOperator.NOT_IN, "iOS")),
                context));
        assertFalse(ServiceConditionMatcher.matches(List.of(
                condition(ServiceConditionDimension.REGION_CODE, ServiceConditionOperator.EQ, "440000")),
                ServiceTargetingContext.builder().login(false).build()));
    }

    private Map<String, Object> condition(ServiceConditionDimension dimension, ServiceConditionOperator op,
                                          String... values) {
        return Map.of("dimension", dimension.name(), "operator", op.name(), "values", List.of(values));
    }
}
