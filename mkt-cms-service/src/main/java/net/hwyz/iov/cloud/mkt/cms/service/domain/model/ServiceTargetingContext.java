package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 服务页定向/灰度服务端求值上下文（仅来自可信来源或受控白名单输入）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.6：appVersion/channel 来自客户端标准头且由 SGW 透传；
 * login 来自 SGW 注入身份头；ownerBound/vehicleModel 由服务端基于账号查询（失败 fail-open）；
 * regionCode 仅接受白名单省级区划码；abBucket 由服务端对稳定标识哈希得到。
 * 不包含用户画像、后台定位或客户端自报敏感字段。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ServiceTargetingContext {

    private String appVersion;

    private String channel;

    private Boolean login;

    private Boolean ownerBound;

    private String vehicleModel;

    private String regionCode;

    private String abBucket;

    /**
     * 空上下文（无任何可信上下文时用于默认版本回退）
     *
     * @return 空上下文
     */
    public static ServiceTargetingContext empty() {
        return ServiceTargetingContext.builder()
                .login(false)
                .build();
    }

    /**
     * 读取维度当前值（字符串规范化）
     *
     * @param dimension 维度名称
     * @return 维度值；未知/缺失返回 null
     */
    public String valueOf(String dimension) {
        if (dimension == null) {
            return null;
        }
        return switch (dimension) {
            case "APP_VERSION" -> appVersion;
            case "CHANNEL" -> channel;
            case "LOGIN" -> login == null ? null : String.valueOf(login).toLowerCase(java.util.Locale.ROOT);
            case "OWNER_BOUND" -> ownerBound == null
                    ? null : String.valueOf(ownerBound).toLowerCase(java.util.Locale.ROOT);
            case "VEHICLE_MODEL" -> vehicleModel;
            case "REGION_CODE" -> regionCode;
            case "AB_BUCKET" -> abBucket;
            default -> null;
        };
    }
}
