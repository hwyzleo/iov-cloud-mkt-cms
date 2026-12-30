package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

/**
 * App 版本更新策略（cms_app_version_policy，platform+channel 唯一）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class AppVersionPolicy {

    private Long id;

    private String policyId;

    private String platform;

    private String channel;

    /**
     * 最低支持版本（三段数字）；空表示未配置
     */
    private String minSupportedVersion;

    private boolean enabled;

    private Map<String, Object> ext;

    private int lockVersion;

    private String createBy;

    private Instant createTime;

    private String modifyBy;

    private Instant modifyTime;

    /**
     * 策略是否生效（启用且配置了最低支持版本）
     *
     * @return 是否生效
     */
    public boolean active() {
        return enabled && minSupportedVersion != null && !minSupportedVersion.trim().isEmpty();
    }

    /**
     * 策略状态快照值（用于操作日志）
     *
     * @return ENABLED / DISABLED
     */
    public String statusName() {
        return enabled ? "ENABLED" : "DISABLED";
    }
}
