package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 服务页条目跳转目标（判别联合）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.3 / INV-045：只允许 NATIVE（routeCode + 受控参数）、
 * H5（白名单 origin 的绝对 HTTPS URL）、NONE（无跳转）；不支持的组合在保存/发布校验时返回 105024。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ServiceTarget {

    private ServiceTargetType type;

    /**
     * H5 目标 URL
     */
    private String url;

    /**
     * NATIVE 路由编码
     */
    private String routeCode;

    /**
     * NATIVE 受控参数（仅字符串值）
     */
    private Map<String, String> params;

    /**
     * 无跳转默认目标
     *
     * @return NONE 目标
     */
    public static ServiceTarget none() {
        return ServiceTarget.builder().type(ServiceTargetType.NONE).build();
    }

    /**
     * 是否无条件为 NONE
     *
     * @return true 表示 NONE
     */
    public boolean isNone() {
        return type == null || type == ServiceTargetType.NONE;
    }

    /**
     * 转为对外 JSON 结构（保持判别字段明确）
     *
     * @return 有序 Map
     */
    public Map<String, Object> toView() {
        Map<String, Object> view = new LinkedHashMap<>();
        if (type == null) {
            return view;
        }
        view.put("type", type.name());
        switch (type) {
            case H5 -> view.put("url", url);
            case NATIVE -> {
                view.put("routeCode", routeCode);
                view.put("params", params == null ? Map.of() : new LinkedHashMap<>(params));
            }
            case NONE -> {
                // 仅类型字段
            }
        }
        return view;
    }

    /**
     * 规范化目标结构（字段按类型裁剪）
     *
     * @return 规范化目标
     */
    public ServiceTarget normalized() {
        ServiceTargetType targetType = type == null ? ServiceTargetType.NONE : type;
        return switch (targetType) {
            case H5 -> ServiceTarget.builder().type(ServiceTargetType.H5).url(url).build();
            case NATIVE -> ServiceTarget.builder().type(ServiceTargetType.NATIVE)
                    .routeCode(routeCode)
                    .params(params == null ? new LinkedHashMap<>() : new LinkedHashMap<>(params))
                    .build();
            case NONE -> ServiceTarget.none();
        };
    }
}
