package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionUpdateType;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionPolicyRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.AppVersionRules;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 移动端匿名 App 版本检查应用服务（只读、无身份依赖、服务端权威判定）。
 * <p>
 * MKT-CMS-DSN-CR-017 §7.2 / D-034：
 * <ul>
 *   <li>仅依据 platform + channel + currentVersion 与服务端数据判定，buildNumber 仅校验不参与比较；</li>
 *   <li>返回严格大于 currentVersion 的最高 PUBLISHED 版本；</li>
 *   <li>候选 updateType=FORCE 或当前版本 &lt; 生效策略 minSupportedVersion → FORCE，否则 OPTIONAL；</li>
 *   <li>无候选返回 hasUpdate=false / updateType=NONE / latestVersion=null；</li>
 *   <li>策略生效且低于最低版本但无候选（异常数据）记录告警并返回无更新，不伪强制、不报错。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppVersionCheckAppService {

    private final AppVersionRepository versionRepository;
    private final AppVersionPolicyRepository policyRepository;
    private final AppVersionRules rules;
    private final Clock clock;

    /**
     * 检查更新
     *
     * @param platform       平台（首版 IOS）
     * @param channel        渠道（首版 APP_STORE）
     * @param currentVersion 当前版本（三段数字）
     * @param buildNumber    当前构建号（可选，仅校验不参与比较）
     * @return 检查结果
     */
    public Map<String, Object> check(String platform, String channel, String currentVersion,
                                     String buildNumber) {
        rules.validatePlatformChannel(platform, channel);
        String p = platform.trim();
        String c = channel.trim();
        AppVersionRules.Version current = rules.parseVersion(currentVersion, "currentVersion");
        rules.validateOptionalBuildNumber(buildNumber);

        AppVersionPolicy policy = policyRepository.find(p, c).orElse(null);
        boolean policyActive = policy != null && policy.active();
        String minSupportedVersion = policyActive ? policy.getMinSupportedVersion() : null;
        AppVersionRules.Version minimum = policyActive
                ? rules.parseVersion(minSupportedVersion, "minSupportedVersion") : null;

        List<AppVersion> published = versionRepository.findPublished(p, c);
        AppVersion candidate = null;
        AppVersionRules.Version candidateVersion = null;
        for (AppVersion version : published) {
            AppVersionRules.Version parsed = rules.parseVersion(version.getVersionName(), "versionName");
            if (parsed.compareTo(current) <= 0) {
                continue;
            }
            if (candidateVersion == null || parsed.compareTo(candidateVersion) > 0) {
                candidate = version;
                candidateVersion = parsed;
            }
        }

        Instant now = Instant.now(clock);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("platform", p);
        result.put("channel", c);
        result.put("currentVersion", current.rawName());

        if (candidate == null) {
            if (policyActive && current.compareTo(minimum) < 0) {
                log.warn("App版本检查异常数据: 策略生效且当前版本低于最低支持版本但无更高已发布版本,"
                                + " platform={}, channel={}, currentVersion={}, minSupportedVersion={}",
                        p, c, current.rawName(), minSupportedVersion);
            }
            result.put("hasUpdate", false);
            result.put("updateType", "NONE");
            result.put("latestVersion", null);
            result.put("minSupportedVersion", policyActive ? minSupportedVersion : null);
            result.put("policyEnabled", policyActive);
            result.put("checkedAt", now);
            return result;
        }

        boolean force = (policyActive && current.compareTo(minimum) < 0) || candidate.forceUpdate();
        result.put("hasUpdate", true);
        result.put("updateType", force ? AppVersionUpdateType.FORCE.name()
                : AppVersionUpdateType.OPTIONAL.name());
        Map<String, Object> latest = new LinkedHashMap<>();
        latest.put("versionId", candidate.getVersionId());
        latest.put("versionName", candidate.getVersionName());
        latest.put("buildNumber", candidate.getBuildNumber());
        latest.put("releaseNotes", candidate.getReleaseNotes());
        latest.put("storeUrl", candidate.getStoreUrl());
        latest.put("publishedAt", candidate.getPublishedAt());
        result.put("latestVersion", latest);
        result.put("minSupportedVersion", policyActive ? minSupportedVersion : null);
        result.put("policyEnabled", policyActive);
        result.put("checkedAt", now);
        return result;
    }
}
