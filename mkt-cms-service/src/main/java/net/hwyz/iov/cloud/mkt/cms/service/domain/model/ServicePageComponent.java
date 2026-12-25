package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务页页面组件（受控配置 + 服务端求值条件，conditions 不下发手机端）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ServicePageComponent {

    private Long id;

    private String componentId;

    private String pageId;

    private ServiceComponentType componentType;

    private int sortNo;

    private Map<String, Object> config;

    private List<Map<String, Object>> conditions;

    private String contentHash;

    private String createBy;

    private java.time.Instant createTime;

    private String modifyBy;

    private java.time.Instant modifyTime;

    /**
     * 组件配置视图副本
     *
     * @return 有序 Map
     */
    public Map<String, Object> configView() {
        return config == null ? new LinkedHashMap<>() : new LinkedHashMap<>(config);
    }

    /**
     * 条件列表副本
     *
     * @return 条件列表
     */
    public List<Map<String, Object>> conditionView() {
        return ServiceConditionList.copy(conditions);
    }
}
