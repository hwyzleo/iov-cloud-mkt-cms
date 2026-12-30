package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionUpdateType;

import java.time.Instant;
import java.util.Map;

/**
 * App 版本记录（cms_app_version）。
 * <p>
 * MKT-CMS-DSN-CR-017 §3.1：无 environment 字段（环境=部署实例）；
 * platform/channel/versionName 创建后不可变；不做物理删除。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class AppVersion {

    private Long id;

    private String versionId;

    private String platform;

    private String channel;

    private String versionName;

    private String buildNumber;

    /**
     * 更新说明多语言 JSON（首版必须包含 zh-CN）
     */
    private Map<String, String> releaseNotes;

    private String storeUrl;

    private AppVersionUpdateType updateType;

    private boolean channelConfirmed;

    private String channelConfirmedBy;

    private Instant channelConfirmedAt;

    private AppVersionStatus status;

    private String publishedBy;

    private Instant publishedAt;

    private String disabledBy;

    private Instant disabledAt;

    /**
     * 扩展字段（预留，受控对象；可为 null）
     */
    private Map<String, Object> ext;

    private int lockVersion;

    private String createBy;

    private Instant createTime;

    private String modifyBy;

    private Instant modifyTime;

    /**
     * 是否强制更新类型
     *
     * @return 是否 FORCE
     */
    public boolean forceUpdate() {
        return updateType == AppVersionUpdateType.FORCE;
    }

    /**
     * 是否已发布
     *
     * @return 是否 PUBLISHED
     */
    public boolean published() {
        return status == AppVersionStatus.PUBLISHED;
    }
}
