package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionUpdateType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionPolicyRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.AppVersionRules;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * App 版本匿名检查算法测试（MKT-CMS-DSN-CR-017 §7.2 / §11）。
 *
 * @author hwyz_leo
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("App版本检查 - 最高已发布/数值比较/强制策略")
class AppVersionCheckAppServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-30T10:05:00Z");

    @Mock
    private AppVersionRepository versionRepository;
    @Mock
    private AppVersionPolicyRepository policyRepository;

    private final AppVersionRules rules = new AppVersionRules(
            Set.of("IOS:APP_STORE"), Set.of("apps.apple.com", "itunes.apple.com"));

    private AppVersionCheckAppService service;

    @BeforeEach
    void setUp() {
        service = new AppVersionCheckAppService(versionRepository, policyRepository, rules,
                Clock.fixed(NOW, ZoneOffset.UTC));
        when(policyRepository.find("IOS", "APP_STORE")).thenReturn(Optional.empty());
        when(versionRepository.findPublished("IOS", "APP_STORE")).thenReturn(List.of());
    }

    @Test
    @DisplayName("无更高已发布版本：hasUpdate=false / NONE / latestVersion=null")
    void noUpdate() {
        when(versionRepository.findPublished("IOS", "APP_STORE"))
                .thenReturn(List.of(version("1.0.0", "100", AppVersionUpdateType.FORCE)));
        Map<String, Object> result = service.check("IOS", "APP_STORE", "1.0.0", "100");
        assertEquals(false, result.get("hasUpdate"));
        assertEquals("NONE", result.get("updateType"));
        assertNull(result.get("latestVersion"));
        assertNull(result.get("minSupportedVersion"));
        assertEquals(false, result.get("policyEnabled"));
        assertEquals(NOW, result.get("checkedAt"));
        assertEquals("1.0.0", result.get("currentVersion"));
    }

    @Test
    @DisplayName("多已发布版本选严格大于当前版本的最高版本，按数值比较 1.10.0 > 1.9.0")
    void chooseHighestNumeric() {
        when(versionRepository.findPublished("IOS", "APP_STORE"))
                .thenReturn(List.of(version("1.9.0", "190", AppVersionUpdateType.OPTIONAL),
                        version("1.10.0", "1100", AppVersionUpdateType.OPTIONAL),
                        version("1.2.0", "120", AppVersionUpdateType.FORCE)));
        Map<String, Object> result = service.check("IOS", "APP_STORE", "1.0.0", "1");
        assertEquals(true, result.get("hasUpdate"));
        assertEquals("OPTIONAL", result.get("updateType"));
        @SuppressWarnings("unchecked")
        Map<String, Object> latest = (Map<String, Object>) result.get("latestVersion");
        assertEquals("1.10.0", latest.get("versionName"));
        assertEquals("1100", latest.get("buildNumber"));
        assertEquals("https://apps.apple.com/app/id123456789", latest.get("storeUrl"));
        assertEquals("说明", ((Map<?, ?>) latest.get("releaseNotes")).get("zh-CN"));

        // 与最高相等 / 高于最高：无更新
        assertEquals("NONE", service.check("IOS", "APP_STORE", "1.10.0", "999").get("updateType"));
        assertEquals("NONE", service.check("IOS", "APP_STORE", "2.0.0", "1").get("updateType"));
    }

    @Test
    @DisplayName("候选 FORCE 必为 FORCE；候选 OPTIONAL 且低于 minSupportedVersion 必为 FORCE")
    void forceRules() {
        when(versionRepository.findPublished("IOS", "APP_STORE"))
                .thenReturn(List.of(version("1.5.0", "150", AppVersionUpdateType.FORCE)));
        assertEquals("FORCE", service.check("IOS", "APP_STORE", "1.0.0", "1").get("updateType"));

        when(versionRepository.findPublished("IOS", "APP_STORE"))
                .thenReturn(List.of(version("1.5.0", "150", AppVersionUpdateType.OPTIONAL)));
        when(policyRepository.find("IOS", "APP_STORE")).thenReturn(Optional.of(policy("1.2.0", true)));
        Map<String, Object> result = service.check("IOS", "APP_STORE", "1.0.0", "1");
        assertEquals("FORCE", result.get("updateType"));
        assertEquals("1.2.0", result.get("minSupportedVersion"));
        assertEquals(true, result.get("policyEnabled"));

        // 当前版本 >= 最低支持版本：按候选类型 OPTIONAL
        Map<String, Object> optional = service.check("IOS", "APP_STORE", "1.2.0", "1");
        assertEquals("OPTIONAL", optional.get("updateType"));
        assertEquals("1.2.0", optional.get("minSupportedVersion"));
    }

    @Test
    @DisplayName("策略停用/未配置最低版本：不因最低版本强制，policyEnabled=false 且 min=null")
    void policyInactive() {
        when(versionRepository.findPublished("IOS", "APP_STORE"))
                .thenReturn(List.of(version("1.5.0", "150", AppVersionUpdateType.OPTIONAL)));
        when(policyRepository.find("IOS", "APP_STORE")).thenReturn(Optional.of(policy("2.0.0", false)));
        Map<String, Object> result = service.check("IOS", "APP_STORE", "1.0.0", "1");
        assertEquals("OPTIONAL", result.get("updateType"));
        assertEquals(false, result.get("policyEnabled"));
        assertNull(result.get("minSupportedVersion"));

        when(policyRepository.find("IOS", "APP_STORE")).thenReturn(Optional.of(policy(null, true)));
        Map<String, Object> result2 = service.check("IOS", "APP_STORE", "1.0.0", "1");
        assertEquals("OPTIONAL", result2.get("updateType"));
        assertEquals(false, result2.get("policyEnabled"));
    }

    @Test
    @DisplayName("异常数据防御：策略生效且当前低于最低版本但无候选 -> 无更新 NONE，不伪强制不报错")
    void activePolicyWithoutCandidateReturnsNoUpdate() {
        when(policyRepository.find("IOS", "APP_STORE")).thenReturn(Optional.of(policy("2.0.0", true)));
        when(versionRepository.findPublished("IOS", "APP_STORE"))
                .thenReturn(List.of(version("1.0.0", "100", AppVersionUpdateType.OPTIONAL)));
        Map<String, Object> result = service.check("IOS", "APP_STORE", "1.0.0", "100");
        assertEquals(false, result.get("hasUpdate"));
        assertEquals("NONE", result.get("updateType"));
        assertNull(result.get("latestVersion"));
        assertEquals("2.0.0", result.get("minSupportedVersion"));
        assertEquals(true, result.get("policyEnabled"));
    }

    @Test
    @DisplayName("buildNumber 不参与比较；参数非法返回 105031")
    void validationAndBuildNumberIgnored() {
        when(versionRepository.findPublished("IOS", "APP_STORE"))
                .thenReturn(List.of(version("1.1.0", "999", AppVersionUpdateType.OPTIONAL)));
        assertEquals(true, service.check("IOS", "APP_STORE", "1.0.0", "1").get("hasUpdate"));
        assertEquals(true, service.check("IOS", "APP_STORE", "1.0.0", null).get("hasUpdate"));
        assertEquals(true, service.check("IOS", "APP_STORE", "1.0.0", "   ").get("hasUpdate"));
        assertTrue(service.check("IOS", "APP_STORE", "1.0.0", "build_1.0").get("hasUpdate") instanceof Boolean);

        assertCode(() -> service.check("ANDROID", "APP_STORE", "1.0.0", null));
        assertCode(() -> service.check("IOS", "OTHER", "1.0.0", null));
        assertCode(() -> service.check("IOS", "APP_STORE", "1.0", null));
        assertCode(() -> service.check("IOS", "APP_STORE", "1.0.0", "bad build"));
        assertCode(() -> service.check("IOS", "APP_STORE", "1.0.0", "a".repeat(65)));
    }

    private void assertCode(Runnable action) {
        AppVersionException exception = assertThrows(AppVersionException.class, action::run);
        assertEquals(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT.getCode(),
                exception.getErrorCode().getCode());
    }

    private AppVersion version(String name, String build, AppVersionUpdateType updateType) {
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("zh-CN", "说明");
        return AppVersion.builder()
                .versionId("av_" + name).platform("IOS").channel("APP_STORE")
                .versionName(name).buildNumber(build).releaseNotes(notes)
                .storeUrl("https://apps.apple.com/app/id123456789").updateType(updateType)
                .channelConfirmed(true).status(AppVersionStatus.PUBLISHED)
                .publishedAt(NOW.minusSeconds(300)).lockVersion(1).build();
    }

    private AppVersionPolicy policy(String min, boolean enabled) {
        return AppVersionPolicy.builder()
                .policyId("ap_1").platform("IOS").channel("APP_STORE")
                .minSupportedVersion(min).enabled(enabled).lockVersion(0).build();
    }
}
