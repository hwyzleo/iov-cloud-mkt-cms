package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * App 版本规则单元测试（MKT-CMS-DSN-CR-017 §4 / §11）。
 *
 * @author hwyz_leo
 */
@DisplayName("App版本管理规则 - 白名单/版本号/更新说明/商店URL/ext")
class AppVersionRulesTest {

    private final AppVersionRules rules = new AppVersionRules(
            Set.of("IOS:APP_STORE"), Set.of("apps.apple.com", "itunes.apple.com"));

    @Test
    @DisplayName("平台/渠道白名单：首版仅 IOS/APP_STORE，元数据列表来自配置")
    void 平台渠道白名单() {
        assertEquals(List.of("IOS"), rules.platforms());
        assertEquals(1, rules.channels().size());
        assertEquals("APP_STORE", rules.channels().get(0).code());
        assertEquals("App Store", rules.channels().get(0).label());
        rules.validatePlatformChannel("IOS", "APP_STORE");
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validatePlatformChannel("ANDROID", "APP_STORE"));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validatePlatformChannel("IOS", "GOOGLE_PLAY"));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validatePlatformChannel(" ", "APP_STORE"));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validatePlatform("ios"));
    }

    @Test
    @DisplayName("版本号：严格三段数字、无前导零，按数值逐段比较 1.10.0 > 1.9.0")
    void 版本号与数值比较() {
        assertEquals("1.0.0", rules.validateVersionName(" 1.0.0 ", "versionName"));
        assertEquals("999999.999999.999999",
                rules.validateVersionName("999999.999999.999999", "versionName"));
        for (String invalid : List.of("", "1.0", "1.0.0.0", "01.0.0", "1.00.0", "1.0.01",
                "a.0.0", "1.0.0-beta", "1000000.0.0", "1.0.-1")) {
            assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    () -> rules.validateVersionName(invalid, "versionName"));
        }
        assertTrue(AppVersionRules.compare("1.10.0", "1.9.0") > 0);
        assertTrue(AppVersionRules.compare("1.0.1", "1.0.0") > 0);
        assertEquals(0, AppVersionRules.compare("2.3.4", "2.3.4"));
        assertTrue(AppVersionRules.compare("1.9.0", "1.10.0") < 0);
    }

    @Test
    @DisplayName("buildNumber：仅展示/记录，允许字母数字点下划线连字符，可选空白忽略")
    void 构建号校验() {
        assertEquals("100", rules.validateBuildNumber(" 100 "));
        assertEquals("1.0.0_rc-1", rules.validateBuildNumber("1.0.0_rc-1"));
        assertNull(rules.validateOptionalBuildNumber("  "));
        assertNull(rules.validateOptionalBuildNumber(null));
        assertEquals("100", rules.validateOptionalBuildNumber("100"));
        for (String invalid : List.of("", "1 2", "a/b", "a+b")) {
            assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    () -> rules.validateBuildNumber(invalid));
        }
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateBuildNumber("a".repeat(65)));
    }

    @Test
    @DisplayName("更新说明：必须 zh-CN 非空，支持多语言，最多10语言键，每值1～2000")
    void 更新说明校验() {
        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("zh-CN", "  修复已知问题  ");
        raw.put("en", "Bug fixes");
        raw.put("zh-Hant", "修正已知問題");
        Map<String, String> normalized = rules.validateReleaseNotes(raw);
        assertEquals("修复已知问题", normalized.get("zh-CN"));
        assertEquals("Bug fixes", normalized.get("en"));
        assertEquals(3, normalized.size());

        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateReleaseNotes(null));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateReleaseNotes(Map.of()));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateReleaseNotes(Map.of("en", "only english")));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateReleaseNotes(Map.of("zh-CN", "   ")));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateReleaseNotes(Map.of("zh-CN", "a".repeat(2001))));
        Map<String, Object> nonString = new LinkedHashMap<>();
        nonString.put("zh-CN", 123);
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateReleaseNotes(nonString));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateReleaseNotes(Map.of("zh_CN", "非法键")));
        Map<String, Object> tooMany = new LinkedHashMap<>();
        tooMany.put("zh-CN", "更新");
        for (int i = 0; i < 10; i++) {
            tooMany.put("en-" + (char) ('A' + i), "note");
        }
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateReleaseNotes(tooMany));
    }

    @Test
    @DisplayName("商店 URL：HTTPS 绝对 URL、白名单 host、不含用户名密码")
    void 商店URL校验() {
        assertEquals("https://apps.apple.com/app/id123456789",
                rules.validateStoreUrl(" https://apps.apple.com/app/id123456789 "));
        assertEquals("https://itunes.apple.com/cn/app/id1?mt=8",
                rules.validateStoreUrl("https://itunes.apple.com/cn/app/id1?mt=8"));
        for (String invalid : List.of("",
                "http://apps.apple.com/app/id1",
                "https://user:pass@apps.apple.com/app/id1",
                "https://example.com/app/id1",
                "https://apps.apple.com.evil.com/app/id1",
                "apps.apple.com/app/id1",
                "https:///app/id1",
                "https://apps.apple.com/" + "a".repeat(1024))) {
            assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                    () -> rules.validateStoreUrl(invalid));
        }
    }

    @Test
    @DisplayName("ext：可选 JSON 对象，序列化不超过 4096 字节")
    void 扩展字段校验() {
        assertNull(rules.validateExt(null));
        assertEquals("{}", rules.validateExt(Map.of()));
        assertEquals("{\"a\":1}", rules.validateExt(Map.of("a", 1)));
        Map<String, Object> tooLarge = Map.of("k", "a".repeat(4096));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateExt(tooLarge));
    }

    @Test
    @DisplayName("策略最低版本：可空，非空必须是合法三段版本")
    void 最低版本校验() {
        assertNull(rules.validateMinSupportedVersion(null));
        assertNull(rules.validateMinSupportedVersion("  "));
        assertEquals("1.1.0", rules.validateMinSupportedVersion(" 1.1.0 "));
        assertCode(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT,
                () -> rules.validateMinSupportedVersion("1.1"));
        assertFalse(rules.platforms().isEmpty());
    }

    private void assertCode(AppVersionErrorCode expected, Runnable action) {
        AppVersionException exception = assertThrows(AppVersionException.class, action::run);
        assertEquals(expected.getCode(), exception.getErrorCode().getCode());
    }
}
