package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionActionCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionCreateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionPolicySaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.AppVersionUpdateCmd;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionObjectType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionUpdateType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.AppVersionGuard;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.AppVersionIdGenerator;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.AppVersionJson;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.TraceContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationLog;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionOperationLogRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionPolicyRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.AppVersionRules;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * App 版本管理应用服务（版本维护、渠道确认、发布/停用、策略维护、操作记录查询）。
 * <p>
 * MKT-CMS-DSN-CR-017 §6 / §9 / D-034：
 * <ul>
 *   <li>所有写操作单事务执行，成功操作与操作日志同事务写入，失败不写操作日志；</li>
 *   <li>乐观锁 CAS 更新，冲突返回 105034；唯一键/状态非法/重复发布返回 105035；</li>
 *   <li>强制发布、强制策略启用/调整、强制策略生效期间发布新版本均必须渠道确认，否则 105033；</li>
 *   <li>不做物理删除；策略停用/版本停用不影响已安装 App 自动降级。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppVersionAppService {

    private static final int MAX_VERSION_ID_LENGTH = 64;

    private static final int MAX_KEYWORD_LENGTH = 64;

    private static final int MAX_OBJECT_ID_LENGTH = 64;

    private static final int MAX_OPERATOR_LENGTH = 64;

    private static final String POLICY_STATUS_ABSENT = "ABSENT";

    private final AppVersionRepository versionRepository;
    private final AppVersionPolicyRepository policyRepository;
    private final AppVersionOperationLogRepository logRepository;
    private final AppVersionRules rules;
    private final Clock clock;

    /**
     * 管理元数据（平台/渠道、更新类型、状态、版本号格式、语言白名单与上限）
     *
     * @return 元数据
     */
    public Map<String, Object> metadata() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("platforms", rules.platforms());
        List<Map<String, Object>> channels = new ArrayList<>();
        for (AppVersionRules.ChannelOption option : rules.channels()) {
            Map<String, Object> channel = new LinkedHashMap<>();
            channel.put("platform", option.platform());
            channel.put("code", option.code());
            channel.put("label", option.label());
            channels.add(channel);
        }
        view.put("channels", channels);
        view.put("updateTypes", List.of(AppVersionUpdateType.OPTIONAL.name(),
                AppVersionUpdateType.FORCE.name()));
        view.put("statuses", List.of(AppVersionStatus.DRAFT.name(),
                AppVersionStatus.PUBLISHED.name(), AppVersionStatus.DISABLED.name()));
        view.put("versionNamePattern", AppVersionRules.VERSION_NAME_PATTERN);
        view.put("releaseNotesLocales", List.of("zh-CN"));
        view.put("storeUrlAllowedHosts", rules.allowedStoreHosts());
        Map<String, Object> limits = new LinkedHashMap<>();
        limits.put("releaseNotesMaxLength", 2000);
        limits.put("buildNumberMaxLength", 64);
        limits.put("extMaxBytes", 4096);
        view.put("limits", limits);
        return view;
    }

    /**
     * 版本列表检索（数据库物理分页由调用方 PageHelper 控制）
     *
     * @param criteria 检索条件
     * @return 版本列表
     */
    public List<AppVersion> search(AppVersionSearchCriteria criteria) {
        String platform = StringUtils.hasText(criteria.getPlatform())
                ? rules.validatePlatform(criteria.getPlatform()) : null;
        String channel = StringUtils.hasText(criteria.getChannel())
                ? rules.validateChannel(criteria.getChannel()) : null;
        String status = null;
        if (StringUtils.hasText(criteria.getStatus())) {
            status = criteria.getStatus().trim();
            if (!AppVersionStatus.DRAFT.name().equals(status)
                    && !AppVersionStatus.PUBLISHED.name().equals(status)
                    && !AppVersionStatus.DISABLED.name().equals(status)) {
                throw invalid("status 仅支持 DRAFT / PUBLISHED / DISABLED");
            }
        }
        String keyword = AppVersionGuard.optionalText(criteria.getKeyword(), "keyword",
                MAX_KEYWORD_LENGTH);
        AppVersionSearchCriteria normalized = AppVersionSearchCriteria.builder()
                .platform(platform)
                .channel(channel)
                .status(status)
                .keyword(keyword)
                .build();
        return versionRepository.search(normalized);
    }

    /**
     * 版本详情
     *
     * @param versionId 版本标识
     * @return 版本记录
     */
    public AppVersion detail(String versionId) {
        String id = AppVersionGuard.requireText(versionId, "versionId", MAX_VERSION_ID_LENGTH);
        return versionRepository.find(id)
                .orElseThrow(() -> new AppVersionException(AppVersionErrorCode.APP_VERSION_NOT_FOUND,
                        "App版本不存在: " + id));
    }

    /**
     * 新增版本（初始 DRAFT、channelConfirmed=false、lockVersion=0；写 CREATE 日志）
     *
     * @param cmd 新增命令
     * @return 创建后的版本
     */
    @Transactional(rollbackFor = Exception.class)
    public AppVersion create(AppVersionCreateCmd cmd) {
        String operator = AppVersionGuard.requireOperator(cmd.getOperator());
        rules.validatePlatformChannel(cmd.getPlatform(), cmd.getChannel());
        String platform = cmd.getPlatform().trim();
        String channel = cmd.getChannel().trim();
        String versionName = rules.validateVersionName(cmd.getVersionName(), "versionName");
        String buildNumber = rules.validateBuildNumber(cmd.getBuildNumber());
        String updateTypeText = rules.validateUpdateType(cmd.getUpdateType());
        Map<String, String> releaseNotes = rules.validateReleaseNotes(cmd.getReleaseNotes());
        String storeUrl = rules.validateStoreUrl(cmd.getStoreUrl());
        rules.validateExt(cmd.getExt());
        if (versionRepository.findByUniqueKey(platform, channel, versionName).isPresent()) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT,
                    "同平台+渠道下版本号已存在: " + versionName);
        }
        Instant now = Instant.now(clock);
        AppVersion version = AppVersion.builder()
                .versionId(AppVersionIdGenerator.versionId())
                .platform(platform)
                .channel(channel)
                .versionName(versionName)
                .buildNumber(buildNumber)
                .releaseNotes(releaseNotes)
                .storeUrl(storeUrl)
                .updateType(AppVersionUpdateType.valueOf(updateTypeText))
                .channelConfirmed(false)
                .status(AppVersionStatus.DRAFT)
                .ext(cmd.getExt())
                .lockVersion(0)
                .createBy(operator)
                .createTime(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        try {
            versionRepository.insert(version);
        } catch (DuplicateKeyException e) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT,
                    "同平台+渠道下版本号已存在: " + versionName, e);
        }
        audit(AppVersionObjectType.APP_VERSION, version.getVersionId(), AppVersionAction.CREATE,
                operator, now, null, AppVersionStatus.DRAFT.name(),
                null, versionSnapshot(version));
        log.info("App版本创建成功: versionId={}, platform={}, channel={}, versionName={}, operator={}",
                version.getVersionId(), platform, channel, versionName, operator);
        return version;
    }

    /**
     * 编辑版本（platform/channel/versionName 不可变；写 EDIT 日志）
     *
     * @param versionId 版本标识
     * @param cmd       编辑命令
     * @return 更新后的版本
     */
    @Transactional(rollbackFor = Exception.class)
    public AppVersion update(String versionId, AppVersionUpdateCmd cmd) {
        String operator = AppVersionGuard.requireOperator(cmd.getOperator());
        String id = AppVersionGuard.requireText(versionId, "versionId", MAX_VERSION_ID_LENGTH);
        int expectedLockVersion = AppVersionGuard.requireLockVersion(cmd.getLockVersion());
        AppVersion existing = lockVersion(versionRepository.findForUpdate(id), id);
        if (existing.getLockVersion() != expectedLockVersion) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "App版本已被修改，请基于最新 lockVersion 重试");
        }
        if (cmd.getPlatform() != null && !existing.getPlatform().equals(cmd.getPlatform().trim())) {
            throw invalid("platform 创建后不可变更");
        }
        if (cmd.getChannel() != null && !existing.getChannel().equals(cmd.getChannel().trim())) {
            throw invalid("channel 创建后不可变更");
        }
        if (cmd.getVersionName() != null && !existing.getVersionName().equals(cmd.getVersionName().trim())) {
            throw invalid("versionName 创建后不可变更");
        }
        String buildNumber = rules.validateBuildNumber(cmd.getBuildNumber());
        String updateTypeText = rules.validateUpdateType(cmd.getUpdateType());
        Map<String, String> releaseNotes = rules.validateReleaseNotes(cmd.getReleaseNotes());
        String storeUrl = rules.validateStoreUrl(cmd.getStoreUrl());
        rules.validateExt(cmd.getExt());
        Instant now = Instant.now(clock);
        AppVersion updated = existing.toBuilder()
                .buildNumber(buildNumber)
                .updateType(AppVersionUpdateType.valueOf(updateTypeText))
                .releaseNotes(releaseNotes)
                .storeUrl(storeUrl)
                .ext(cmd.getExt())
                .lockVersion(existing.getLockVersion() + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        if (updated.getStatus() == AppVersionStatus.PUBLISHED && updated.forceUpdate()
                && !updated.isChannelConfirmed()) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                    "已发布 FORCE 版本必须已完成渠道确认");
        }
        if (versionRepository.update(updated, expectedLockVersion) == 0) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "App版本已被修改，请基于最新 lockVersion 重试");
        }
        audit(AppVersionObjectType.APP_VERSION, id, AppVersionAction.EDIT, operator, now,
                existing.getStatus().name(), existing.getStatus().name(),
                versionSnapshot(existing), versionSnapshot(updated));
        log.info("App版本编辑成功: versionId={}, lockVersion={}, operator={}",
                id, updated.getLockVersion(), operator);
        return updated;
    }

    /**
     * 确认渠道已可下载（幂等：已确认且 lockVersion 一致不重复写日志、不递增锁版本）
     *
     * @param versionId 版本标识
     * @param cmd       动作命令（lockVersion）
     * @return 确认后的版本
     */
    @Transactional(rollbackFor = Exception.class)
    public AppVersion confirmChannel(String versionId, AppVersionActionCmd cmd) {
        String operator = AppVersionGuard.requireOperator(cmd.getOperator());
        String id = AppVersionGuard.requireText(versionId, "versionId", MAX_VERSION_ID_LENGTH);
        int expectedLockVersion = AppVersionGuard.requireLockVersion(cmd.getLockVersion());
        AppVersion existing = lockVersion(versionRepository.findForUpdate(id), id);
        if (existing.getLockVersion() != expectedLockVersion) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "App版本已被修改，请基于最新 lockVersion 重试");
        }
        if (existing.isChannelConfirmed()) {
            return existing;
        }
        Instant now = Instant.now(clock);
        AppVersion updated = existing.toBuilder()
                .channelConfirmed(true)
                .channelConfirmedBy(operator)
                .channelConfirmedAt(now)
                .lockVersion(existing.getLockVersion() + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        if (versionRepository.update(updated, expectedLockVersion) == 0) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "App版本已被修改，请基于最新 lockVersion 重试");
        }
        audit(AppVersionObjectType.APP_VERSION, id, AppVersionAction.CONFIRM_CHANNEL, operator, now,
                existing.getStatus().name(), updated.getStatus().name(),
                versionSnapshot(existing), versionSnapshot(updated));
        log.info("App版本渠道确认成功: versionId={}, operator={}", id, operator);
        return updated;
    }

    /**
     * 发布版本（仅 DRAFT/DISABLED → PUBLISHED；写 PUBLISH 日志）
     *
     * @param versionId 版本标识
     * @param cmd       动作命令（lockVersion）
     * @return 发布后的版本
     */
    @Transactional(rollbackFor = Exception.class)
    public AppVersion publish(String versionId, AppVersionActionCmd cmd) {
        String operator = AppVersionGuard.requireOperator(cmd.getOperator());
        String id = AppVersionGuard.requireText(versionId, "versionId", MAX_VERSION_ID_LENGTH);
        int expectedLockVersion = AppVersionGuard.requireLockVersion(cmd.getLockVersion());
        AppVersion existing = lockVersion(versionRepository.findForUpdate(id), id);
        if (existing.getLockVersion() != expectedLockVersion) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "App版本已被修改，请基于最新 lockVersion 重试");
        }
        if (existing.getStatus() != AppVersionStatus.DRAFT
                && existing.getStatus() != AppVersionStatus.DISABLED) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT,
                    "仅 DRAFT/DISABLED 状态可发布");
        }
        if (!existing.isChannelConfirmed()) {
            if (existing.forceUpdate()) {
                throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                        "FORCE 版本发布前必须完成渠道确认");
            }
            boolean activePolicy = policyRepository.findForUpdate(existing.getPlatform(), existing.getChannel())
                    .map(AppVersionPolicy::active)
                    .orElse(false);
            if (activePolicy) {
                throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                        "强制策略生效期间发布版本必须完成渠道确认");
            }
        }
        Instant now = Instant.now(clock);
        AppVersion updated = existing.toBuilder()
                .status(AppVersionStatus.PUBLISHED)
                .publishedBy(operator)
                .publishedAt(now)
                .disabledBy(null)
                .disabledAt(null)
                .lockVersion(existing.getLockVersion() + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        if (versionRepository.update(updated, expectedLockVersion) == 0) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "App版本已被修改，请基于最新 lockVersion 重试");
        }
        audit(AppVersionObjectType.APP_VERSION, id, AppVersionAction.PUBLISH, operator, now,
                existing.getStatus().name(), AppVersionStatus.PUBLISHED.name(),
                versionSnapshot(existing), versionSnapshot(updated));
        log.info("App版本发布成功: versionId={}, operator={}", id, operator);
        return updated;
    }

    /**
     * 停用版本（仅 PUBLISHED → DISABLED；不自动调整策略、不删除数据）
     *
     * @param versionId 版本标识
     * @param cmd       动作命令（lockVersion）
     * @return 停用后的版本
     */
    @Transactional(rollbackFor = Exception.class)
    public AppVersion disable(String versionId, AppVersionActionCmd cmd) {
        String operator = AppVersionGuard.requireOperator(cmd.getOperator());
        String id = AppVersionGuard.requireText(versionId, "versionId", MAX_VERSION_ID_LENGTH);
        int expectedLockVersion = AppVersionGuard.requireLockVersion(cmd.getLockVersion());
        AppVersion existing = lockVersion(versionRepository.findForUpdate(id), id);
        if (existing.getLockVersion() != expectedLockVersion) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "App版本已被修改，请基于最新 lockVersion 重试");
        }
        if (existing.getStatus() != AppVersionStatus.PUBLISHED) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT,
                    "仅 PUBLISHED 状态可停用");
        }
        Instant now = Instant.now(clock);
        AppVersion updated = existing.toBuilder()
                .status(AppVersionStatus.DISABLED)
                .disabledBy(operator)
                .disabledAt(now)
                .lockVersion(existing.getLockVersion() + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        if (versionRepository.update(updated, expectedLockVersion) == 0) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "App版本已被修改，请基于最新 lockVersion 重试");
        }
        audit(AppVersionObjectType.APP_VERSION, id, AppVersionAction.DISABLE, operator, now,
                AppVersionStatus.PUBLISHED.name(), AppVersionStatus.DISABLED.name(),
                versionSnapshot(existing), versionSnapshot(updated));
        log.info("App版本停用成功: versionId={}, operator={}", id, operator);
        return updated;
    }

    /**
     * 读取平台+渠道更新策略（无记录返回 Optional.empty，由 Web 层返回默认空策略）
     *
     * @param platform 平台
     * @param channel  渠道
     * @return 策略
     */
    public Optional<AppVersionPolicy> getPolicy(String platform, String channel) {
        rules.validatePlatformChannel(platform, channel);
        return policyRepository.find(platform.trim(), channel.trim());
    }

    /**
     * 保存/更新策略（写 POLICY_UPDATE 日志）
     *
     * @param platform 平台
     * @param channel  渠道
     * @param cmd      保存命令
     * @return 保存后的策略
     */
    @Transactional(rollbackFor = Exception.class)
    public AppVersionPolicy savePolicy(String platform, String channel, AppVersionPolicySaveCmd cmd) {
        String operator = AppVersionGuard.requireOperator(cmd.getOperator());
        rules.validatePlatformChannel(platform, channel);
        String p = platform.trim();
        String c = channel.trim();
        if (cmd.getEnabled() == null) {
            throw invalid("enabled 不能为空");
        }
        boolean enabled = cmd.getEnabled();
        int expectedLockVersion = AppVersionGuard.requireLockVersion(cmd.getLockVersion());
        String minSupportedVersion = rules.validateMinSupportedVersion(cmd.getMinSupportedVersion());
        if (enabled && minSupportedVersion == null) {
            throw invalid("启用强制策略时 minSupportedVersion 不能为空");
        }
        rules.validateExt(cmd.getExt());
        Optional<AppVersionPolicy> existingOptional = policyRepository.findForUpdate(p, c);
        Instant now = Instant.now(clock);
        if (existingOptional.isEmpty()) {
            if (expectedLockVersion != 0) {
                throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                        "策略不存在时 lockVersion 必须为 0");
            }
            if (enabled) {
                validatePolicyEnable(p, c, minSupportedVersion);
            }
            AppVersionPolicy created = AppVersionPolicy.builder()
                    .policyId(AppVersionIdGenerator.policyId())
                    .platform(p)
                    .channel(c)
                    .minSupportedVersion(minSupportedVersion)
                    .enabled(enabled)
                    .ext(cmd.getExt())
                    .lockVersion(0)
                    .createBy(operator)
                    .createTime(now)
                    .modifyBy(operator)
                    .modifyTime(now)
                    .build();
            try {
                policyRepository.insert(created);
            } catch (DuplicateKeyException e) {
                throw new AppVersionException(AppVersionErrorCode.APP_VERSION_STATE_CONFLICT,
                        "同平台+渠道策略已存在", e);
            }
            audit(AppVersionObjectType.POLICY, created.getPolicyId(), AppVersionAction.POLICY_UPDATE,
                    operator, now, POLICY_STATUS_ABSENT, created.statusName(),
                    null, policySnapshot(created));
            log.info("App版本策略创建成功: policyId={}, platform={}, channel={}, enabled={}, operator={}",
                    created.getPolicyId(), p, c, enabled, operator);
            return created;
        }
        AppVersionPolicy existing = existingOptional.get();
        if (existing.getLockVersion() != expectedLockVersion) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "策略已被修改，请基于最新 lockVersion 重试");
        }
        if (enabled) {
            validatePolicyEnable(p, c, minSupportedVersion);
        }
        AppVersionPolicy updated = existing.toBuilder()
                .minSupportedVersion(minSupportedVersion)
                .enabled(enabled)
                .ext(cmd.getExt())
                .lockVersion(existing.getLockVersion() + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        if (policyRepository.update(updated, expectedLockVersion) == 0) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CONFLICT,
                    "策略已被修改，请基于最新 lockVersion 重试");
        }
        audit(AppVersionObjectType.POLICY, existing.getPolicyId(), AppVersionAction.POLICY_UPDATE,
                operator, now, existing.statusName(), updated.statusName(),
                policySnapshot(existing), policySnapshot(updated));
        log.info("App版本策略更新成功: policyId={}, platform={}, channel={}, enabled={}, operator={}",
                existing.getPolicyId(), p, c, enabled, operator);
        return updated;
    }

    /**
     * 操作记录检索（只读；时间范围闭区间）
     *
     * @param criteria 检索条件
     * @return 操作记录列表
     */
    public List<AppVersionOperationLog> operationLogs(AppVersionOperationSearchCriteria criteria) {
        String objectId = AppVersionGuard.optionalText(criteria.getObjectId(), "objectId",
                MAX_OBJECT_ID_LENGTH);
        String operator = AppVersionGuard.optionalText(criteria.getOperator(), "operator",
                MAX_OPERATOR_LENGTH);
        if (criteria.getStartTime() != null && criteria.getEndTime() != null
                && criteria.getEndTime().isBefore(criteria.getStartTime())) {
            throw invalid("endTime 不得早于 startTime");
        }
        AppVersionOperationSearchCriteria normalized = AppVersionOperationSearchCriteria.builder()
                .objectType(criteria.getObjectType())
                .objectId(objectId)
                .action(criteria.getAction())
                .operator(operator)
                .startTime(criteria.getStartTime())
                .endTime(criteria.getEndTime())
                .build();
        return logRepository.search(normalized);
    }

    /**
     * 强制策略启用校验：必须存在 PUBLISHED 版本，当前最高 PUBLISHED 版本 >= 最低版本且已渠道确认
     *
     * @param platform             平台
     * @param channel              渠道
     * @param minSupportedVersion  最低支持版本
     */
    private void validatePolicyEnable(String platform, String channel, String minSupportedVersion) {
        List<AppVersion> published = versionRepository.findPublishedForUpdate(platform, channel);
        if (published.isEmpty()) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                    "启用强制策略前必须存在已发布版本");
        }
        AppVersionRules.Version minimum = rules.parseVersion(minSupportedVersion, "minSupportedVersion");
        AppVersion highest = null;
        AppVersionRules.Version highestVersion = null;
        for (AppVersion version : published) {
            AppVersionRules.Version parsed = rules.parseVersion(version.getVersionName(), "versionName");
            if (highestVersion == null || parsed.compareTo(highestVersion) > 0) {
                highest = version;
                highestVersion = parsed;
            }
        }
        if (highestVersion.compareTo(minimum) < 0) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                    "最高已发布版本低于最低支持版本");
        }
        if (!highest.isChannelConfirmed()) {
            throw new AppVersionException(AppVersionErrorCode.APP_VERSION_CHANNEL_UNCONFIRMED,
                    "最高已发布版本必须已完成渠道确认");
        }
    }

    private AppVersion lockVersion(Optional<AppVersion> found, String versionId) {
        return found.orElseThrow(() -> new AppVersionException(AppVersionErrorCode.APP_VERSION_NOT_FOUND,
                "App版本不存在: " + versionId));
    }

    private void audit(AppVersionObjectType objectType, String objectId, AppVersionAction action,
                       String operator, Instant now, String beforeStatus, String afterStatus,
                       Map<String, Object> before, Map<String, Object> after) {
        logRepository.insert(AppVersionOperationLog.builder()
                .logId(AppVersionIdGenerator.logId())
                .objectType(objectType)
                .objectId(objectId)
                .action(action)
                .operator(operator)
                .operatedAt(now)
                .beforeStatus(beforeStatus)
                .afterStatus(afterStatus)
                .beforeSnapshot(before == null ? null : AppVersionJson.write(before))
                .afterSnapshot(after == null ? null : AppVersionJson.write(after))
                .traceId(TraceContext.currentTraceId())
                .build());
    }

    private Map<String, Object> versionSnapshot(AppVersion version) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("versionId", version.getVersionId());
        snapshot.put("platform", version.getPlatform());
        snapshot.put("channel", version.getChannel());
        snapshot.put("versionName", version.getVersionName());
        snapshot.put("buildNumber", version.getBuildNumber());
        snapshot.put("releaseNotes", version.getReleaseNotes());
        snapshot.put("storeUrl", version.getStoreUrl());
        snapshot.put("updateType", version.getUpdateType() == null ? null : version.getUpdateType().name());
        snapshot.put("channelConfirmed", version.isChannelConfirmed());
        snapshot.put("channelConfirmedBy", version.getChannelConfirmedBy());
        snapshot.put("channelConfirmedAt", instantText(version.getChannelConfirmedAt()));
        snapshot.put("status", version.getStatus() == null ? null : version.getStatus().name());
        snapshot.put("publishedBy", version.getPublishedBy());
        snapshot.put("publishedAt", instantText(version.getPublishedAt()));
        snapshot.put("disabledBy", version.getDisabledBy());
        snapshot.put("disabledAt", instantText(version.getDisabledAt()));
        snapshot.put("ext", version.getExt());
        snapshot.put("lockVersion", version.getLockVersion());
        snapshot.put("createBy", version.getCreateBy());
        snapshot.put("createTime", instantText(version.getCreateTime()));
        snapshot.put("modifyBy", version.getModifyBy());
        snapshot.put("modifyTime", instantText(version.getModifyTime()));
        return snapshot;
    }

    private Map<String, Object> policySnapshot(AppVersionPolicy policy) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("policyId", policy.getPolicyId());
        snapshot.put("platform", policy.getPlatform());
        snapshot.put("channel", policy.getChannel());
        snapshot.put("minSupportedVersion", policy.getMinSupportedVersion());
        snapshot.put("enabled", policy.isEnabled());
        snapshot.put("ext", policy.getExt());
        snapshot.put("lockVersion", policy.getLockVersion());
        snapshot.put("createBy", policy.getCreateBy());
        snapshot.put("createTime", instantText(policy.getCreateTime()));
        snapshot.put("modifyBy", policy.getModifyBy());
        snapshot.put("modifyTime", instantText(policy.getModifyTime()));
        return snapshot;
    }

    private String instantText(Instant instant) {
        return instant == null ? null : instant.toString();
    }

    private AppVersionException invalid(String detail) {
        return new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT, detail);
    }
}
