package net.hwyz.iov.cloud.mkt.cms.service.common.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 服务页子域 JSON 工具（受控配置、条件、展示快照与规范化哈希）。
 * <p>
 * 独立于探索页 JSON 异常语义：固定“Map 键排序 + 紧凑输出”，保证相同业务内容产生相同序列化结果与哈希；
 * 异常统一映射服务页子域 105024，不串域到探索页 105009。
 *
 * @author hwyz_leo
 */
public final class ServiceJson {

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .build();

    private ServiceJson() {
    }

    /**
     * 序列化为紧凑且键排序的 JSON
     *
     * @param value 对象
     * @return JSON 字符串
     */
    public static String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "服务页 JSON 序列化失败", e);
        }
    }

    /**
     * 解析为有序 Map
     *
     * @param json JSON 字符串
     * @return Map；空值返回空 Map
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> readMap(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            return MAPPER.readValue(json, LinkedHashMap.class);
        } catch (JsonProcessingException e) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "服务页 JSON 解析失败", e);
        }
    }

    /**
     * 解析为有序 Map 列表
     *
     * @param json JSON 字符串
     * @return Map 列表；空值返回空列表
     */
    @SuppressWarnings("unchecked")
    public static java.util.List<Map<String, Object>> readMapList(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new java.util.ArrayList<>();
        }
        try {
            return MAPPER.readValue(json, java.util.ArrayList.class);
        } catch (JsonProcessingException e) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "服务页 JSON 解析失败", e);
        }
    }

    /**
     * 解析为字符串有序 Map（受控参数）
     *
     * @param json JSON 字符串
     * @return Map
     */
    @SuppressWarnings("unchecked")
    public static Map<String, String> readStringMap(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            return MAPPER.readValue(json, LinkedHashMap.class);
        } catch (JsonProcessingException e) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "服务页 JSON 解析失败", e);
        }
    }
}
