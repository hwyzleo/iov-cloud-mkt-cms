package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务页页面条目（不可变发布快照；展示快照固定受控 Schema，conditions 不下发手机端）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ServicePageItem {

    private Long id;

    private String itemId;

    private String componentId;

    private String entryKey;

    private String titleKey;

    private String subtitleKey;

    private ServiceIconKind iconKind;

    private String iconValue;

    private ServiceTarget target;

    private String badge;

    private boolean loginRequired;

    private List<Map<String, Object>> conditions;

    private int sortNo;

    private Map<String, Object> displaySnapshot;

    private String contentHash;

    private String createBy;

    private Instant createTime;

    private String modifyBy;

    private Instant modifyTime;

    /**
     * 图标对象
     *
     * @return 图标；未配置时返回 null
     */
    public ServiceIcon icon() {
        if (iconKind == null && iconValue == null) {
            return null;
        }
        return ServiceIcon.builder().kind(iconKind).value(iconValue).build();
    }

    /**
     * 条件列表副本
     *
     * @return 条件列表
     */
    public List<Map<String, Object>> conditionView() {
        return ServiceConditionList.copy(conditions);
    }

    /**
     * 展示快照副本
     *
     * @return 有序 Map
     */
    public Map<String, Object> snapshotView() {
        return displaySnapshot == null ? new LinkedHashMap<>() : new LinkedHashMap<>(displaySnapshot);
    }
}
