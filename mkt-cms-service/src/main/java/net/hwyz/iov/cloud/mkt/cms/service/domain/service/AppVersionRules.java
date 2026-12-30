package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.AppVersionException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.AppVersionJson;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * App 版本管理子域规则：平台/渠道白名单、版本号格式与数值比较、更新说明、商店 URL、扩展字段。
 * <p>
 * MKT-CMS-DSN-CR-017 §4 / D-034：
 * <ul>
 *   <li>versionName 严格三段非负整数（每段 0～999999、无前导零），按数值逐段比较；</li>
 *   <li>buildNumber 仅展示/记录，不参与比较；</li>
 *   <li>releaseNotes 为多语言 JSON 对象，首版必须包含非空 zh-CN；</li>
 *   <li>storeUrl 必须为白名单内 HTTPS 绝对 URL，不含用户名/密码；</li>
 *   <li>ext 仅允许 JSON 对象，序列化不超过 4096 字节。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
public class AppVersionRules {

    /**
     * 版本号格式：三段非负整数、无前导零（每段 0～999999）
     */
    public static final String VERSION_NAME_PATTERN =
            "^(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})$";

    private static final Pattern VERSION_PATTERN = Pattern.compile(VERSION_NAME_PATTERN);

    private static final Pattern BUILD_NUMBER_PATTERN = Pattern.compile("^[0-9A-Za-z._-]+$");

    private static final Pattern LOCALE_PATTERN = Pattern.compile("^[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*$");

    private static final int MAX_VERSION_LENGTH = 32;

    private static final int MAX_BUILD_NUMBER_LENGTH = 64;

    private static final int MAX_RELEASE_NOTES_LENGTH = 2000;

    private static final int MAX_RELEASE_NOTES_LOCALES = 10;

    private static final int MAX_STORE_URL_LENGTH = 1024;

    private static final int MAX_EXT_BYTES = 4096;

    private static final String DEFAULT_LOCALE = "zh-CN";

    private final Set<String> allowedPlatformChannels;
    private final Set<String> allowedStoreHosts;
    private final List<String> platforms;
    private final List<ChannelOption> channels;

    public AppVersionRules(Set<String> allowedPlatformChannels, Set<String> allowedStoreHosts) {
        this.allowedPlatformChannels = new LinkedHashSet<>();
        this.platforms = new ArrayList<>();
        this.channels = new ArrayList<>();
        if (allowedPlatformChannels != null) {
            for (String pair : allowedPlatformChannels) {
                if (!StringUtils.hasText(pair)) {
                    continue;
                }
                String trimmed = pair.trim();
                int colon = trimmed.indexOf(':');
                if (colon <= 0 || colon >= trimmed.length() - 1) {
                    continue;
                }
                String platform = trimmed.substring(0, colon).trim();
                String channel = trimmed.substring(colon + 1).trim();
                this.allowedPlatformChannels.add(platform + ":" + channel);
                if (!this.platforms.contains(platform)) {
                    this.platforms.add(platform);
                }
                if (this.channels.stream().noneMatch(option -> option.platform().equals(platform)
                        && option.code().equals(channel))) {
                    this.channels.add(new ChannelOption(platform, channel,
                            "APP_STORE".equals(channel) ? "App Store" : channel));
                }
            }
        }
        this.allowedStoreHosts = new LinkedHashSet<>();
        if (allowedStoreHosts != null) {
            for (String host : allowedStoreHosts) {
                if (StringUtils.hasText(host)) {
                    this.allowedStoreHosts.add(host.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
    }

    /**
     * 允许的平台列表
     *
     * @return 平台列表
     */
    public List<String> platforms() {
        return List.copyOf(platforms);
    }

    /**
     * 允许的渠道选项
     *
     * @return 渠道选项列表
     */
    public List<ChannelOption> channels() {
        return List.copyOf(channels);
    }

    /**
     * 允许的商店域名白名单
     *
     * @return 域名列表
     */
    public List<String> allowedStoreHosts() {
        List<String> hosts = new ArrayList<>(allowedStoreHosts);
        hosts.sort(String::compareTo);
        return hosts;
    }

    /**
     * 校验并规范化平台
     *
     * @param platform 平台
     * @return 平台
     */
    public String validatePlatform(String platform) {
        String value = requireText(platform, "platform", 16);
        if (!platforms.contains(value)) {
            throw invalid("platform 不支持: " + value);
        }
        return value;
    }

    /**
     * 校验并规范化渠道
     *
     * @param channel 渠道
     * @return 渠道
     */
    public String validateChannel(String channel) {
        String value = requireText(channel, "channel", 32);
        if (channels.stream().noneMatch(option -> option.code().equals(value))) {
            throw invalid("channel 不支持: " + value);
        }
        return value;
    }

    /**
     * 校验平台+渠道组合在白名单内
     *
     * @param platform 平台
     * @param channel  渠道
     */
    public void validatePlatformChannel(String platform, String channel) {
        String p = validatePlatform(platform);
        String c = validateChannel(channel);
        if (!allowedPlatformChannels.contains(p + ":" + c)) {
            throw invalid("platform/channel 组合不支持: " + p + "/" + c);
        }
    }

    /**
     * 校验 versionName 格式
     *
     * @param value 版本号
     * @param field 字段描述
     * @return 去空白后的版本号
     */
    public String validateVersionName(String value, String field) {
        String trimmed = requireText(value, field, MAX_VERSION_LENGTH);
        if (!VERSION_PATTERN.matcher(trimmed).matches()) {
            throw invalid(field + " 必须为三段数字版本号（如 1.0.0）");
        }
        return trimmed;
    }

    /**
     * 解析三段数字版本号
     *
     * @param value 版本号
     * @param field 字段描述
     * @return 可比较版本
     */
    public Version parseVersion(String value, String field) {
        String trimmed = validateVersionName(value, field);
        String[] parts = trimmed.split("\\.");
        return new Version(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                Integer.parseInt(parts[2]), trimmed);
    }

    /**
     * 校验 buildNumber（仅展示/记录，不参与比较）
     *
     * @param value 构建号
     * @return 去空白后的构建号
     */
    public String validateBuildNumber(String value) {
        String trimmed = requireText(value, "buildNumber", MAX_BUILD_NUMBER_LENGTH);
        if (!BUILD_NUMBER_PATTERN.matcher(trimmed).matches()) {
            throw invalid("buildNumber 仅允许字母、数字、点、下划线、连字符");
        }
        return trimmed;
    }

    /**
     * 校验可选 buildNumber；空值忽略
     *
     * @param value 构建号
     * @return 去空白后的值或 null
     */
    public String validateOptionalBuildNumber(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return validateBuildNumber(value);
    }

    /**
     * 校验 updateType
     *
     * @param value 更新类型
     * @return 更新类型
     */
    public String validateUpdateType(String value) {
        String trimmed = requireText(value, "updateType", 16);
        if (!"OPTIONAL".equals(trimmed) && !"FORCE".equals(trimmed)) {
            throw invalid("updateType 仅支持 OPTIONAL / FORCE");
        }
        return trimmed;
    }

    /**
     * 校验更新说明多语言 JSON 对象（首版必须包含非空 zh-CN）
     *
     * @param raw 原始对象
     * @return 规范化后的多语言 Map（保持输入顺序）
     */
    public Map<String, String> validateReleaseNotes(Map<String, Object> raw) {
        if (raw == null) {
            throw invalid("releaseNotes 不能为空且必须为 JSON 对象");
        }
        if (raw.isEmpty()) {
            throw invalid("releaseNotes 至少包含 zh-CN");
        }
        if (raw.size() > MAX_RELEASE_NOTES_LOCALES) {
            throw invalid("releaseNotes 语言数量不得超过 " + MAX_RELEASE_NOTES_LOCALES);
        }
        Map<String, String> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            String key = entry.getKey();
            if (!StringUtils.hasText(key) || !LOCALE_PATTERN.matcher(key).matches()) {
                throw invalid("releaseNotes 语言键非法: " + key);
            }
            Object value = entry.getValue();
            if (!(value instanceof String text)) {
                throw invalid("releaseNotes 语言 " + key + " 的值必须为字符串");
            }
            String trimmed = text.trim();
            if (trimmed.isEmpty() || trimmed.length() > MAX_RELEASE_NOTES_LENGTH) {
                throw invalid("releaseNotes 语言 " + key + " 长度必须为 1～" + MAX_RELEASE_NOTES_LENGTH);
            }
            normalized.put(key, trimmed);
        }
        if (!normalized.containsKey(DEFAULT_LOCALE)) {
            throw invalid("releaseNotes 必须包含 zh-CN");
        }
        return normalized;
    }

    /**
     * 校验商店 URL（HTTPS 绝对 URL，白名单 host，不含用户名/密码）
     *
     * @param value 商店 URL
     * @return 去空白后的 URL
     */
    public String validateStoreUrl(String value) {
        String trimmed = requireText(value, "storeUrl", MAX_STORE_URL_LENGTH);
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException e) {
            throw invalid("storeUrl 必须为合法绝对 URL");
        }
        if (!uri.isAbsolute() || !"https".equalsIgnoreCase(uri.getScheme())) {
            throw invalid("storeUrl 必须为 HTTPS 绝对 URL");
        }
        if (uri.getRawUserInfo() != null || uri.getUserInfo() != null) {
            throw invalid("storeUrl 不得包含用户名或密码");
        }
        String host = uri.getHost();
        if (!StringUtils.hasText(host)) {
            throw invalid("storeUrl 缺少合法 host");
        }
        if (!allowedStoreHosts.contains(host.toLowerCase(Locale.ROOT))) {
            throw invalid("storeUrl host 不在白名单内: " + host);
        }
        return trimmed;
    }

    /**
     * 校验 ext（可选 JSON 对象，序列化不超过 4096 字节）
     *
     * @param ext 扩展对象
     * @return 序列化后的 JSON 或 null
     */
    public String validateExt(Map<String, Object> ext) {
        if (ext == null) {
            return null;
        }
        String json = AppVersionJson.write(ext);
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_EXT_BYTES) {
            throw invalid("ext 序列化大小不得超过 " + MAX_EXT_BYTES + " 字节");
        }
        return json;
    }

    /**
     * 校验策略最低支持版本（可空）
     *
     * @param value 最低支持版本
     * @return 去空白后的版本或 null
     */
    public String validateMinSupportedVersion(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return validateVersionName(value, "minSupportedVersion");
    }

    /**
     * 版本号数值比较
     *
     * @param left  左版本
     * @param right 右版本
     * @return 比较结果
     */
    public static int compare(String left, String right) {
        Version l = parseStatic(left);
        Version r = parseStatic(right);
        return l.compareTo(r);
    }

    private static Version parseStatic(String value) {
        String trimmed = requireText(value, "versionName", MAX_VERSION_LENGTH);
        if (!VERSION_PATTERN.matcher(trimmed).matches()) {
            throw invalid("versionName 必须为三段数字版本号（如 1.0.0）");
        }
        String[] parts = trimmed.split("\\.");
        return new Version(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                Integer.parseInt(parts[2]), trimmed);
    }

    private static String requireText(String value, String field, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw invalid(field + " 不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw invalid(field + " 长度不得超过 " + maxLength);
        }
        return trimmed;
    }

    private static AppVersionException invalid(String detail) {
        return new AppVersionException(AppVersionErrorCode.APP_VERSION_INVALID_ARGUMENT, detail);
    }

    /**
     * 渠道选项
     *
     * @param platform 平台
     * @param code     渠道编码
     * @param label    展示名称
     */
    public record ChannelOption(String platform, String code, String label) {
    }

    /**
     * 三段数值版本（逐段数值比较，不按字符串比较）
     *
     * @param major   主版本
     * @param minor   次版本
     * @param patch   修订号
     * @param rawName 原始规范化版本号
     */
    public record Version(int major, int minor, int patch, String rawName)
            implements Comparable<Version> {

        @Override
        public int compareTo(Version other) {
            int result = Integer.compare(major, other.major);
            if (result != 0) {
                return result;
            }
            result = Integer.compare(minor, other.minor);
            if (result != 0) {
                return result;
            }
            return Integer.compare(patch, other.patch);
        }
    }
}
