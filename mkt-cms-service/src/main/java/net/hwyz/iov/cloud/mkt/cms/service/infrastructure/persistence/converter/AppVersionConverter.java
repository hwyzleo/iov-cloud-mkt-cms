package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionObjectType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionUpdateType;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.AppVersionJson;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationLog;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.AppVersionOperationLogPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.AppVersionPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.AppVersionPolicyPo;

/**
 * App 版本管理领域对象与持久化对象显式转换。
 *
 * @author hwyz_leo
 */
public final class AppVersionConverter {

    private AppVersionConverter() {
    }

    public static AppVersionPo fromDomain(AppVersion domain) {
        AppVersionPo po = new AppVersionPo();
        po.setId(domain.getId());
        po.setVersionId(domain.getVersionId());
        po.setPlatform(domain.getPlatform());
        po.setChannel(domain.getChannel());
        po.setVersionName(domain.getVersionName());
        po.setBuildNumber(domain.getBuildNumber());
        po.setReleaseNotesJson(domain.getReleaseNotes() == null
                ? null : AppVersionJson.write(domain.getReleaseNotes()));
        po.setStoreUrl(domain.getStoreUrl());
        po.setUpdateType(domain.getUpdateType() == null ? null : domain.getUpdateType().name());
        po.setChannelConfirmed(domain.isChannelConfirmed());
        po.setChannelConfirmedBy(domain.getChannelConfirmedBy());
        po.setChannelConfirmedAt(domain.getChannelConfirmedAt());
        po.setStatus(domain.getStatus() == null ? null : domain.getStatus().name());
        po.setPublishedBy(domain.getPublishedBy());
        po.setPublishedAt(domain.getPublishedAt());
        po.setDisabledBy(domain.getDisabledBy());
        po.setDisabledAt(domain.getDisabledAt());
        po.setExtJson(domain.getExt() == null ? null : AppVersionJson.write(domain.getExt()));
        po.setLockVersion(domain.getLockVersion());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setModifyBy(domain.getModifyBy());
        po.setModifyTime(domain.getModifyTime());
        return po;
    }

    public static AppVersion toDomain(AppVersionPo po) {
        return AppVersion.builder()
                .id(po.getId())
                .versionId(po.getVersionId())
                .platform(po.getPlatform())
                .channel(po.getChannel())
                .versionName(po.getVersionName())
                .buildNumber(po.getBuildNumber())
                .releaseNotes(AppVersionJson.readStringMap(po.getReleaseNotesJson()))
                .storeUrl(po.getStoreUrl())
                .updateType(po.getUpdateType() == null ? null : AppVersionUpdateType.valueOf(po.getUpdateType()))
                .channelConfirmed(po.getChannelConfirmed() != null && po.getChannelConfirmed())
                .channelConfirmedBy(po.getChannelConfirmedBy())
                .channelConfirmedAt(po.getChannelConfirmedAt())
                .status(po.getStatus() == null ? null : AppVersionStatus.valueOf(po.getStatus()))
                .publishedBy(po.getPublishedBy())
                .publishedAt(po.getPublishedAt())
                .disabledBy(po.getDisabledBy())
                .disabledAt(po.getDisabledAt())
                .ext(AppVersionJson.readMapNullable(po.getExtJson()))
                .lockVersion(po.getLockVersion() == null ? 0 : po.getLockVersion())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .modifyBy(po.getModifyBy())
                .modifyTime(po.getModifyTime())
                .build();
    }

    public static AppVersionPolicyPo fromDomain(AppVersionPolicy domain) {
        AppVersionPolicyPo po = new AppVersionPolicyPo();
        po.setId(domain.getId());
        po.setPolicyId(domain.getPolicyId());
        po.setPlatform(domain.getPlatform());
        po.setChannel(domain.getChannel());
        po.setMinSupportedVersion(domain.getMinSupportedVersion());
        po.setEnabled(domain.isEnabled());
        po.setExtJson(domain.getExt() == null ? null : AppVersionJson.write(domain.getExt()));
        po.setLockVersion(domain.getLockVersion());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setModifyBy(domain.getModifyBy());
        po.setModifyTime(domain.getModifyTime());
        return po;
    }

    public static AppVersionPolicy toDomain(AppVersionPolicyPo po) {
        return AppVersionPolicy.builder()
                .id(po.getId())
                .policyId(po.getPolicyId())
                .platform(po.getPlatform())
                .channel(po.getChannel())
                .minSupportedVersion(po.getMinSupportedVersion())
                .enabled(po.getEnabled() != null && po.getEnabled())
                .ext(AppVersionJson.readMapNullable(po.getExtJson()))
                .lockVersion(po.getLockVersion() == null ? 0 : po.getLockVersion())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .modifyBy(po.getModifyBy())
                .modifyTime(po.getModifyTime())
                .build();
    }

    public static AppVersionOperationLogPo fromDomain(AppVersionOperationLog domain) {
        AppVersionOperationLogPo po = new AppVersionOperationLogPo();
        po.setId(domain.getId());
        po.setLogId(domain.getLogId());
        po.setObjectType(domain.getObjectType() == null ? null : domain.getObjectType().name());
        po.setObjectId(domain.getObjectId());
        po.setAction(domain.getAction() == null ? null : domain.getAction().name());
        po.setOperator(domain.getOperator());
        po.setOperatedAt(domain.getOperatedAt());
        po.setBeforeStatus(domain.getBeforeStatus());
        po.setAfterStatus(domain.getAfterStatus());
        po.setBeforeSnapshot(domain.getBeforeSnapshot());
        po.setAfterSnapshot(domain.getAfterSnapshot());
        po.setTraceId(domain.getTraceId());
        return po;
    }

    public static AppVersionOperationLog toDomain(AppVersionOperationLogPo po) {
        return AppVersionOperationLog.builder()
                .id(po.getId())
                .logId(po.getLogId())
                .objectType(po.getObjectType() == null
                        ? null : AppVersionObjectType.valueOf(po.getObjectType()))
                .objectId(po.getObjectId())
                .action(po.getAction() == null ? null : AppVersionAction.valueOf(po.getAction()))
                .operator(po.getOperator())
                .operatedAt(po.getOperatedAt())
                .beforeStatus(po.getBeforeStatus())
                .afterStatus(po.getAfterStatus())
                .beforeSnapshot(po.getBeforeSnapshot())
                .afterSnapshot(po.getAfterSnapshot())
                .traceId(po.getTraceId())
                .build();
    }
}
