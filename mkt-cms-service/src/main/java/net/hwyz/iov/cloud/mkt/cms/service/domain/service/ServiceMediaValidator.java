package net.hwyz.iov.cloud.mkt.cms.service.domain.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 服务页素材、图标、H5 与 NATIVE 白名单校验器。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.3 / INV-045：图标仅允许白名单资源 key 或白名单域名 HTTPS URL，
 * H5 仅允许白名单 origin 的绝对 HTTPS URL，NATIVE 仅允许白名单 routeCode 与受控参数键；
 * 白名单为空时默认拒绝任何外链，绝不静默放行。
 *
 * @author hwyz_leo
 */
public class ServiceMediaValidator {

    private static final Set<String> SENSITIVE_PARAM_KEYS = Set.of(
            "token", "access_token", "authorization", "cookie", "session", "phone", "mobile", "vin",
            "account", "accountid", "userid", "idcard", "passport");

    private final Set<String> allowedAssetHosts;

    private final Set<String> allowedH5Origins;

    private final Set<String> nativeRouteCodes;

    private final Set<String> nativeParamKeys;

    private final Set<String> allowedResourceKeys;

    public ServiceMediaValidator(Set<String> allowedAssetHosts, Set<String> allowedH5Origins,
                                 Set<String> nativeRouteCodes, Set<String> nativeParamKeys,
                                 Set<String> allowedResourceKeys) {
        this.allowedAssetHosts = normalizeHosts(allowedAssetHosts);
        this.allowedH5Origins = normalizeOrigins(allowedH5Origins);
        this.nativeRouteCodes = allowedNativeRouteCodes(nativeRouteCodes);
        this.nativeParamKeys = trimSet(nativeParamKeys);
        this.allowedResourceKeys = trimSet(allowedResourceKeys);
    }

    /**
     * 校验并规范化图标
     *
     * @param icon 图标
     * @return 规范化图标
     */
    public ServiceIcon validateIcon(ServiceIcon icon) {
        if (icon == null || icon.getKind() == null || !StringUtils.hasText(icon.getValue())) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "图标 kind 与 value 均不能为空");
        }
        String value = icon.getValue().trim();
        if (icon.getKind() == ServiceIconKind.RESOURCE_KEY) {
            if (!allowedResourceKeys.contains(value)) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        "图标资源 key 不在白名单: " + value);
            }
            return ServiceIcon.builder().kind(ServiceIconKind.RESOURCE_KEY).value(value).build();
        }
        validateAssetUrl(value, "图标 IMAGE_URL");
        return ServiceIcon.builder().kind(ServiceIconKind.IMAGE_URL).value(value).build();
    }

    /**
     * 校验并规范化跳转目标（缺省为 NONE）
     *
     * @param target 目标
     * @return 规范化目标
     */
    public ServiceTarget validateTarget(ServiceTarget target) {
        if (target == null || target.getType() == null) {
            return ServiceTarget.none();
        }
        return switch (target.getType()) {
            case NONE -> ServiceTarget.none();
            case H5 -> {
                String url = requirePresent(target.getUrl(), "H5 目标 url");
                validateH5Url(url);
                yield ServiceTarget.builder().type(ServiceTargetType.H5).url(url).build();
            }
            case NATIVE -> {
                String routeCode = requirePresent(target.getRouteCode(), "NATIVE 目标 routeCode");
                if (!nativeRouteCodes.contains(routeCode)) {
                    throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                            "NATIVE 路由不在白名单: " + routeCode);
                }
                Map<String, String> params = target.getParams() == null ? Map.of() : target.getParams();
                java.util.LinkedHashMap<String, String> normalized = new java.util.LinkedHashMap<>();
                for (Map.Entry<String, String> entry : params.entrySet()) {
                    String key = requirePresent(entry.getKey(), "NATIVE 参数键");
                    String lower = key.toLowerCase(Locale.ROOT);
                    if (SENSITIVE_PARAM_KEYS.contains(lower)) {
                        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                "NATIVE 参数不得包含敏感身份参数: " + key);
                    }
                    if (!nativeParamKeys.contains(key)) {
                        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                "NATIVE 参数键不在白名单: " + key);
                    }
                    String value = entry.getValue();
                    if (value == null || value.length() > 256) {
                        throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                                "NATIVE 参数值非法: " + key);
                    }
                    normalized.put(key, value);
                }
                yield ServiceTarget.builder().type(ServiceTargetType.NATIVE)
                        .routeCode(routeCode).params(normalized).build();
            }
        };
    }

    /**
     * 校验 HTTPS 素材/图标图片 URL
     *
     * @param url URL
     * @param label 字段描述
     */
    public void validateAssetUrl(String url, String label) {
        if (!StringUtils.hasText(url)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, label + " 不能为空");
        }
        String trimmed = url.trim();
        if (trimmed.length() > 1024) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, label + " 长度不得超过 1024");
        }
        URI uri = parseHttpsUri(trimmed, label);
        String host = normalizedHost(uri);
        if (!allowedAssetHosts.contains(host)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    label + " 域名不在素材白名单: " + host);
        }
    }

    /**
     * 校验白名单 origin 的绝对 HTTPS URL
     *
     * @param url URL
     */
    public void validateH5Url(String url) {
        if (!StringUtils.hasText(url)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "H5 目标 url 不能为空");
        }
        String trimmed = url.trim();
        if (trimmed.length() > 1024) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, "H5 目标 url 长度不得超过 1024");
        }
        URI uri = parseHttpsUri(trimmed, "H5 目标 url");
        String origin = uri.getScheme().toLowerCase(Locale.ROOT) + "://" + normalizedHost(uri);
        if (!allowedH5Origins.contains(origin)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    "H5 目标 origin 不在白名单: " + origin);
        }
    }

    private URI parseHttpsUri(String value, String label) {
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, label + " 不是合法 URL");
        }
        if (!uri.isAbsolute() || uri.getScheme() == null
                || !"https".equalsIgnoreCase(uri.getScheme())) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, label + " 必须为绝对 HTTPS URL");
        }
        if (uri.getRawUserInfo() != null) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, label + " 不得包含用户信息");
        }
        if (!StringUtils.hasText(uri.getHost())) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, label + " 缺少合法主机名");
        }
        return uri;
    }

    private String normalizedHost(URI uri) {
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (uri.getPort() > 0) {
            return host + ":" + uri.getPort();
        }
        return host;
    }

    private String requirePresent(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT, field + " 不能为空");
        }
        return value.trim();
    }

    private Set<String> normalizeHosts(Set<String> values) {
        if (values == null) {
            return Set.of();
        }
        return values.stream().filter(StringUtils::hasText).map(String::trim)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    private Set<String> normalizeOrigins(Set<String> values) {
        if (values == null) {
            return Set.of();
        }
        return values.stream().filter(StringUtils::hasText).map(String::trim)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    private Set<String> allowedNativeRouteCodes(Set<String> values) {
        return trimSet(values);
    }

    private Set<String> trimSet(Set<String> values) {
        if (values == null) {
            return Set.of();
        }
        return values.stream().filter(StringUtils::hasText).map(String::trim)
                .collect(Collectors.toUnmodifiableSet());
    }
}
