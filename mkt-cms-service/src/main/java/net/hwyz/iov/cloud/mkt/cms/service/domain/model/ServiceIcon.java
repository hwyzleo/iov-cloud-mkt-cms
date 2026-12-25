package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 服务页条目图标（稳定资源 key 或经校验 HTTPS CDN URL）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ServiceIcon {

    private ServiceIconKind kind;

    private String value;

    /**
     * 转为对外 JSON 结构
     *
     * @return 有序 Map
     */
    public Map<String, Object> toView() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("kind", kind == null ? null : kind.name());
        view.put("value", value);
        return view;
    }
}
