package net.hwyz.iov.cloud.mkt.cms.service.common.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * App 版本管理子域 JSON 工具（更新说明、扩展字段与操作快照）。
 * <p>
 * 固定“Map 键排序 + 紧凑输出”；异常统一映射 105031，不串域到其他子域错误码。
 *
 * @author hwyz_leo
 */
public final class AppVersionJson {

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .build();

    private AppVersionJson() {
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
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    "App版本 JSON 序列化失败", e);
        }
    }

    /**
     * 解析为有序 Map
     *
     * @param json JSON 字符串
     * @return Map；空值返回 null
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> readMapNullable(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, LinkedHashMap.class);
        } catch (JsonProcessingException e) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    "App版本 JSON 解析失败", e);
        }
    }

    /**
     * 解析为有序字符串 Map
     *
     * @param json JSON 字符串
     * @return Map；空值返回空 Map
     */
    @SuppressWarnings("unchecked")
    public static Map<String, String> readStringMap(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            return MAPPER.readValue(json, LinkedHashMap.class);
        } catch (JsonProcessingException e) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    "App版本 JSON 解析失败", e);
        }
    }
}
