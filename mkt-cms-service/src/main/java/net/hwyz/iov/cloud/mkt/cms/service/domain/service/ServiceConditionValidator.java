package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceConditionDimension;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceConditionOperator;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 服务页定向/灰度条件表达式白名单校验器。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.6：只接受受控维度与运算符；维度取值按受控规则校验
 * （regionCode 需省级区划码白名单、AB 桶 0..N-1、布尔维度仅 true/false），
 * 非法直接 105024，不静默丢弃、不纠正。
 *
 * @author hwyz_leo
 */
public class ServiceConditionValidator {

    private static final int MAX_CONDITIONS = 20;

    private static final int MAX_VALUES = 50;

    private static final Set<String> ALLOWED_KEYS = Set.of("dimension", "operator", "values");

    private final Set<String> regionCodes;

    private final int bucketCount;

    public ServiceConditionValidator(Set<String> regionCodes, int bucketCount) {
        this.regionCodes = regionCodes == null ? Set.of() : Set.copyOf(regionCodes);
        this.bucketCount = Math.max(1, bucketCount);
    }

    /**
     * 校验并规范化条件列表
     *
     * @param raw   原始条件列表（可为空）
     * @param field 字段路径描述（用于指出具体条目）
     * @return 规范化条件列表（不为 null）
     */
    public List<Map<String, Object>> normalize(List<Map<String, Object>> raw, String field) {
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>();
        }
        if (raw.size() > MAX_CONDITIONS) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    field + " 条件数量不得超过 " + MAX_CONDITIONS);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            Map<String, Object> item = raw.get(i);
            String itemField = field + "[" + i + "]";
            if (item == null) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, itemField + " 条件不能为空");
            }
            for (String key : item.keySet()) {
                if (!ALLOWED_KEYS.contains(key)) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            itemField + " 包含未知条件字段: " + key);
                }
            }
            ServiceConditionDimension dimension = ServiceConditionDimension.parse(
                    item.get("dimension") == null ? null : String.valueOf(item.get("dimension")));
            ServiceConditionOperator operator = ServiceConditionOperator.parse(
                    item.get("operator") == null ? null : String.valueOf(item.get("operator")));
            Object rawValues = item.get("values");
            if (!(rawValues instanceof List<?> valueList) || valueList.isEmpty()) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        itemField + " values 必须为非空数组");
            }
            if (valueList.size() > MAX_VALUES) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        itemField + " 取值数量不得超过 " + MAX_VALUES);
            }
            List<String> values = new ArrayList<>();
            for (Object value : valueList) {
                values.add(normalizeValue(dimension, value, itemField));
            }
            Map<String, Object> normalized = new LinkedHashMap<>();
            normalized.put("dimension", dimension.name());
            normalized.put("operator", operator.name());
            normalized.put("values", values);
            result.add(normalized);
        }
        return result;
    }

    private String normalizeValue(ServiceConditionDimension dimension, Object raw, String field) {
        if (raw == null) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, field + " 条件取值不能为空");
        }
        String value = String.valueOf(raw).trim();
        if (!StringUtils.hasText(value) || value.length() > 64) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    field + " 条件取值必须为非空且不超过 64 字符");
        }
        return switch (dimension) {
            case LOGIN, OWNER_BOUND -> {
                String lower = value.toLowerCase(Locale.ROOT);
                if (!"true".equals(lower) && !"false".equals(lower)) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            field + " " + dimension.name() + " 取值仅支持 true/false");
                }
                yield lower;
            }
            case REGION_CODE -> {
                if (!regionCodes.contains(value)) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            field + " regionCode 不在白名单: " + value);
                }
                yield value;
            }
            case AB_BUCKET -> {
                int bucket;
                try {
                    bucket = Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            field + " AB 分桶取值必须为整数");
                }
                if (bucket < 0 || bucket >= bucketCount) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            field + " AB 分桶取值必须在 0.." + (bucketCount - 1) + " 之间");
                }
                yield String.valueOf(bucket);
            }
            default -> value;
        };
    }
}
