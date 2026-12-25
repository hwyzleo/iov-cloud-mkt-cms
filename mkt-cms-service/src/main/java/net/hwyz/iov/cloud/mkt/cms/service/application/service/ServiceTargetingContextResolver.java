package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceVehicleContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ServiceVehicleContextGateway;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 服务页定向/灰度上下文解析器（服务端可信来源 + 短时缓存 + fail-open）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.6：
 * <ul>
 *   <li>App 版本/渠道：客户端标准头（X-App-Version/X-Client-Type/X-Client-Id），SGW 透传；</li>
 *   <li>登录态：SGW 注入 X-User-Id / X-Account-Id（不解析令牌，过期/坏令牌由 SGW 401）；</li>
 *   <li>车主/绑定车辆、车型：基于可信账号调用 TSP/VSO 域端口，超时/失败 fail-open 缺失该维度；</li>
 *   <li>regionCode：仅接受白名单省级区划码，非法值丢弃（本期客户端不上报）；</li>
 *   <li>AB 分桶：登录账号稳定哈希 / 匿名设备号稳定哈希，同键稳定映射（粘性）。</li>
 * </ul>
 * 上下文查询结果按账号短时缓存（默认 45 秒，30~60 秒可配），不采集用户画像或后台定位。
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
public class ServiceTargetingContextResolver {

    public static final String HEADER_ACCOUNT_ID = "X-Account-Id";
    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_DEVICE_ID = "X-Device-Id";
    public static final String HEADER_CLIENT_ID = "X-Client-Id";
    public static final String HEADER_CLIENT_TYPE = "X-Client-Type";
    public static final String HEADER_APP_VERSION = "X-App-Version";
    public static final String HEADER_CLIENT_VERSION = "X-Client-Version";
    public static final String HEADER_REGION_CODE = "X-Region-Code";

    private final ServiceProperties properties;
    private final ServiceVehicleContextGateway vehicleContextGateway;
    private final ExecutorService targetingExecutor;
    private final Clock clock;
    private final ConcurrentHashMap<String, CacheEntry> vehicleCache = new ConcurrentHashMap<>();

    public ServiceTargetingContextResolver(ServiceProperties properties,
                                           ServiceVehicleContextGateway vehicleContextGateway,
                                           @Qualifier("serviceTargetingExecutor") ExecutorService targetingExecutor,
                                           Clock clock) {
        this.properties = properties;
        this.vehicleContextGateway = vehicleContextGateway;
        this.targetingExecutor = targetingExecutor;
        this.clock = clock;
    }

    /**
     * 解析手机端可信上下文（仅从 SGW 注入/透传头读取，无预览覆盖）
     *
     * @param headers 请求头
     * @return 上下文
     */
    public ServiceTargetingContext resolve(Map<String, String> headers) {
        return resolve(headers, Map.of());
    }

    /**
     * 解析上下文（管理预览可附带模拟上下文覆盖；仅管理端使用）
     *
     * @param headers          请求头
     * @param previewOverrides 预览模拟维度（可空）
     * @return 上下文
     */
    public ServiceTargetingContext resolve(Map<String, String> headers, Map<String, String> previewOverrides) {
        Map<String, String> safeHeaders = headers == null ? Map.of() : headers;
        Map<String, String> overrides = previewOverrides == null ? Map.of() : previewOverrides;
        String accountId = text(header(safeHeaders, HEADER_ACCOUNT_ID));
        String userId = text(header(safeHeaders, HEADER_USER_ID));
        String deviceId = text(header(safeHeaders, HEADER_DEVICE_ID));
        String appVersion = text(header(safeHeaders, HEADER_APP_VERSION, HEADER_CLIENT_VERSION));
        String channel = text(header(safeHeaders, HEADER_CLIENT_TYPE, HEADER_CLIENT_ID));
        String regionCode = allowedRegion(text(header(safeHeaders, HEADER_REGION_CODE)));

        boolean loginBase = accountId != null || userId != null;
        Boolean login = loginBase;
        Boolean ownerBound = null;
        String vehicleModel = null;
        if (loginBase && accountId != null) {
            Optional<ServiceVehicleContext> vehicleContext = resolveVehicleContext(accountId);
            if (vehicleContext.isPresent()) {
                ownerBound = vehicleContext.get().isOwnerBound();
                vehicleModel = vehicleContext.get().getVehicleModel();
            }
        }
        String abBucket = accountId != null ? stableBucket("account:" + accountId)
                : (deviceId != null ? stableBucket("device:" + deviceId) : null);

        if (overrides.containsKey("appVersion")) {
            appVersion = text(overrides.get("appVersion"));
        }
        if (overrides.containsKey("channel")) {
            channel = text(overrides.get("channel"));
        }
        if (overrides.containsKey("login")) {
            Boolean parsed = parseBoolean(overrides.get("login"));
            if (parsed != null) {
                login = parsed;
            }
        }
        if (overrides.containsKey("ownerBound")) {
            Boolean parsed = parseBoolean(overrides.get("ownerBound"));
            if (parsed != null) {
                ownerBound = parsed;
            }
        }
        if (overrides.containsKey("vehicleModel")) {
            vehicleModel = text(overrides.get("vehicleModel"));
        }
        if (overrides.containsKey("regionCode")) {
            String overrideRegion = allowedRegion(text(overrides.get("regionCode")));
            if (overrideRegion != null) {
                regionCode = overrideRegion;
            }
        }
        if (overrides.containsKey("abBucket")) {
            String overrideBucket = validBucket(text(overrides.get("abBucket")));
            if (overrideBucket != null) {
                abBucket = overrideBucket;
            }
        }

        return ServiceTargetingContext.builder()
                .appVersion(appVersion)
                .channel(channel)
                .login(login)
                .ownerBound(ownerBound)
                .vehicleModel(vehicleModel)
                .regionCode(regionCode)
                .abBucket(abBucket)
                .build();
    }

    private Optional<ServiceVehicleContext> resolveVehicleContext(String accountId) {
        long ttlMillis = Math.max(0L, properties.getTargeting().getCacheTtlSeconds()) * 1000L;
        long now = clock.millis();
        CacheEntry cached = vehicleCache.get(accountId);
        if (cached != null && cached.expiresAtMillis > now) {
            return Optional.ofNullable(cached.context);
        }
        ServiceVehicleContext fetched = fetchWithTimeout(accountId);
        if (ttlMillis > 0) {
            vehicleCache.put(accountId, new CacheEntry(fetched, now + ttlMillis));
        }
        return Optional.ofNullable(fetched);
    }

    private ServiceVehicleContext fetchWithTimeout(String accountId) {
        long timeoutMs = Math.max(1L, properties.getTargeting().getContextTimeoutMs());
        Future<Optional<ServiceVehicleContext>> future = targetingExecutor.submit(
                () -> vehicleContextGateway.fetch(accountId));
        try {
            Optional<ServiceVehicleContext> result = future.get(timeoutMs, TimeUnit.MILLISECONDS);
            return result == null ? null : result.orElse(null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            log.warn("服务页定向车主/车辆上下文查询中断，fail-open 回退默认版本");
            return null;
        } catch (Exception e) {
            future.cancel(true);
            log.warn("服务页定向车主/车辆上下文查询失败或超时，fail-open 回退默认版本: {}",
                    e.getClass().getSimpleName());
            return null;
        }
    }

    private String stableBucket(String seed) {
        int bucketCount = Math.max(1, properties.getTargeting().getBucketCount());
        String hash = HexSha256.ofUtf8(seed);
        long value = Long.parseLong(hash.substring(0, 8), 16);
        return String.valueOf(value % bucketCount);
    }

    private String validBucket(String value) {
        if (value == null) {
            return null;
        }
        try {
            int bucket = Integer.parseInt(value);
            int bucketCount = Math.max(1, properties.getTargeting().getBucketCount());
            return bucket >= 0 && bucket < bucketCount ? String.valueOf(bucket) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String allowedRegion(String value) {
        if (value == null) {
            return null;
        }
        Set<String> allowed = properties.keySet(properties.getRegionCodes());
        return allowed.contains(value) ? value : null;
    }

    private Boolean parseBoolean(String value) {
        String text = text(value);
        if (text == null) {
            return null;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if ("true".equals(lower)) {
            return true;
        }
        if ("false".equals(lower)) {
            return false;
        }
        return null;
    }

    private String header(Map<String, String> headers, String... names) {
        for (String name : names) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    private String text(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > 128 ? trimmed.substring(0, 128) : trimmed;
    }

    private static final class CacheEntry {

        private final ServiceVehicleContext context;

        private final long expiresAtMillis;

        private CacheEntry(ServiceVehicleContext context, long expiresAtMillis) {
            this.context = context;
            this.expiresAtMillis = expiresAtMillis;
        }
    }
}
