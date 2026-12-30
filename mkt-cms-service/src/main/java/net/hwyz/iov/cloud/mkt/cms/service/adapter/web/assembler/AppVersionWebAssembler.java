package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler;

import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.AppVersionActionRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.AppVersionCreateRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.AppVersionPolicySaveRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.AppVersionUpdateRequest;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionActionCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionCreateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionPolicySaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionUpdateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionObjectType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.AppVersionJson;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationLog;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * App 版本管理 Web 层视图装配。
 * <p>
 * MKT-CMS-DSN-CR-017 §6 / §7：列表不含 releaseNotes/storeUrl/ext 大字段；详情返回完整字段；
 * 操作记录快照解析为 JSON 对象返回。
 *
 * @author hwyz_leo
 */
public final class AppVersionWebAssembler {

    private AppVersionWebAssembler() {
    }

    public static AppVersionCreateCmd toCreateCmd(AppVersionCreateRequest request, String operator) {
        return AppVersionCreateCmd.builder()
                .platform(request.getPlatform())
                .channel(request.getChannel())
                .versionName(request.getVersionName())
                .buildNumber(request.getBuildNumber())
                .updateType(request.getUpdateType())
                .releaseNotes(request.getReleaseNotes())
                .storeUrl(request.getStoreUrl())
                .ext(request.getExt())
                .operator(operator)
                .build();
    }

    public static AppVersionUpdateCmd toUpdateCmd(AppVersionUpdateRequest request, String operator) {
        return AppVersionUpdateCmd.builder()
                .lockVersion(request.getLockVersion())
                .buildNumber(request.getBuildNumber())
                .updateType(request.getUpdateType())
                .releaseNotes(request.getReleaseNotes())
                .storeUrl(request.getStoreUrl())
                .ext(request.getExt())
                .platform(request.getPlatform())
                .channel(request.getChannel())
                .versionName(request.getVersionName())
                .operator(operator)
                .build();
    }

    public static AppVersionActionCmd toActionCmd(AppVersionActionRequest request, String operator) {
        return AppVersionActionCmd.builder()
                .lockVersion(request == null ? null : request.getLockVersion())
                .operator(operator)
                .build();
    }

    public static AppVersionPolicySaveCmd toPolicySaveCmd(AppVersionPolicySaveRequest request,
                                                          String operator) {
        return AppVersionPolicySaveCmd.builder()
                .minSupportedVersion(request.getMinSupportedVersion())
                .enabled(request.getEnabled())
                .lockVersion(request.getLockVersion())
                .ext(request.getExt())
                .operator(operator)
                .build();
    }

    public static AppVersionObjectType parseObjectType(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        for (AppVersionObjectType type : AppVersionObjectType.values()) {
            if (type.name().equals(trimmed)) {
                return type;
            }
        }
        throw invalid("objectType 仅支持 APP_VERSION / POLICY");
    }

    public static AppVersionAction parseAction(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        for (AppVersionAction action : AppVersionAction.values()) {
            if (action.name().equals(trimmed)) {
                return action;
            }
        }
        throw invalid("action 仅支持 CREATE/EDIT/CONFIRM_CHANNEL/PUBLISH/DISABLE/POLICY_UPDATE");
    }

    public static Map<String, Object> toListView(AppVersion version) {
        Map<String, Object> view = new LinkedHashMap<>();
        putSummary(view, version);
        return view;
    }

    public static Map<String, Object> toDetailView(AppVersion version) {
        Map<String, Object> view = new LinkedHashMap<>();
        putSummary(view, version);
        view.put("releaseNotes", version.getReleaseNotes());
        view.put("storeUrl", version.getStoreUrl());
        view.put("ext", version.getExt());
        return view;
    }

    public static Map<String, Object> toPolicyView(String platform, String channel,
                                                   Optional<AppVersionPolicy> found) {
        Map<String, Object> view = new LinkedHashMap<>();
        if (found.isEmpty()) {
            view.put("platform", platform);
            view.put("channel", channel);
            view.put("policyId", null);
            view.put("minSupportedVersion", null);
            view.put("enabled", false);
            view.put("ext", null);
            view.put("lockVersion", 0);
            view.put("exists", false);
            return view;
        }
        AppVersionPolicy policy = found.get();
        view.put("platform", policy.getPlatform());
        view.put("channel", policy.getChannel());
        view.put("policyId", policy.getPolicyId());
        view.put("minSupportedVersion", policy.getMinSupportedVersion());
        view.put("enabled", policy.isEnabled());
        view.put("ext", policy.getExt());
        view.put("lockVersion", policy.getLockVersion());
        view.put("createBy", policy.getCreateBy());
        view.put("createTime", policy.getCreateTime());
        view.put("modifyBy", policy.getModifyBy());
        view.put("modifyTime", policy.getModifyTime());
        view.put("exists", true);
        return view;
    }

    public static Map<String, Object> toOperationLogView(AppVersionOperationLog log) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("logId", log.getLogId());
        view.put("objectType", log.getObjectType() == null ? null : log.getObjectType().name());
        view.put("objectId", log.getObjectId());
        view.put("action", log.getAction() == null ? null : log.getAction().name());
        view.put("operator", log.getOperator());
        view.put("operatedAt", log.getOperatedAt());
        view.put("beforeStatus", log.getBeforeStatus());
        view.put("afterStatus", log.getAfterStatus());
        view.put("beforeSnapshot", AppVersionJson.readMapNullable(log.getBeforeSnapshot()));
        view.put("afterSnapshot", AppVersionJson.readMapNullable(log.getAfterSnapshot()));
        view.put("traceId", log.getTraceId());
        return view;
    }

    private static void putSummary(Map<String, Object> view, AppVersion version) {
        view.put("versionId", version.getVersionId());
        view.put("platform", version.getPlatform());
        view.put("channel", version.getChannel());
        view.put("versionName", version.getVersionName());
        view.put("buildNumber", version.getBuildNumber());
        view.put("updateType", version.getUpdateType() == null ? null : version.getUpdateType().name());
        view.put("channelConfirmed", version.isChannelConfirmed());
        view.put("channelConfirmedBy", version.getChannelConfirmedBy());
        view.put("channelConfirmedAt", version.getChannelConfirmedAt());
        view.put("status", version.getStatus() == null ? null : version.getStatus().name());
        view.put("publishedBy", version.getPublishedBy());
        view.put("publishedAt", version.getPublishedAt());
        view.put("disabledBy", version.getDisabledBy());
        view.put("disabledAt", version.getDisabledAt());
        view.put("lockVersion", version.getLockVersion());
        view.put("createBy", version.getCreateBy());
        view.put("createTime", version.getCreateTime());
        view.put("modifyBy", version.getModifyBy());
        view.put("modifyTime", version.getModifyTime());
    }

    private static AppVersionException invalid(String detail) {
        return new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT, detail);
    }
}
