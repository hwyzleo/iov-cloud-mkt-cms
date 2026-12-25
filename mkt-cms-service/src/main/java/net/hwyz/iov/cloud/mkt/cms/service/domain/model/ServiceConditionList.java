package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务页条件表达式集合辅助（受控 Schema 数组，空表示无条件）。
 *
 * @author hwyz_leo
 */
public final class ServiceConditionList {

    private ServiceConditionList() {
    }

    /**
     * 规范化条件列表副本
     *
     * @param conditions 条件列表
     * @return 有序副本；empty 不为 null
     */
    public static List<Map<String, Object>> copy(List<Map<String, Object>> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return new ArrayList<>();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> condition : conditions) {
            Map<String, Object> item = new LinkedHashMap<>();
            if (condition != null) {
                condition.forEach((key, value) -> {
                    if (value instanceof List<?> list) {
                        item.put(key, new ArrayList<>(list));
                    } else {
                        item.put(key, value);
                    }
                });
            }
            result.add(item);
        }
        return result;
    }

    /**
     * 是否无条件
     *
     * @param conditions 条件列表
     * @return true 表示无条件
     */
    public static boolean isEmpty(List<Map<String, Object>> conditions) {
        return conditions == null || conditions.isEmpty();
    }
}
