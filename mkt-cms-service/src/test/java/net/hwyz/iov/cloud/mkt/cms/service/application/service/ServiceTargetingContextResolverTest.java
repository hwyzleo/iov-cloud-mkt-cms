package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceVehicleContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.port.ServiceVehicleContextGateway;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 服务页定向上下文解析、缓存与 fail-open 单元测试。
 *
 * @author hwyz_leo
 */
@DisplayName("服务页定向上下文解析")
class ServiceTargetingContextResolverTest {

    private ServiceProperties properties;
    private ExecutorService executor;
    private ServiceVehicleContextGateway gateway;
    private ServiceTargetingContextResolver resolver;

    @BeforeEach
    void setUp() {
        properties = new ServiceProperties();
        properties.setRegionCodes(List.of("440000"));
        properties.getTargeting().setBucketCount(100);
        properties.getTargeting().setCacheTtlSeconds(45);
        properties.getTargeting().setContextTimeoutMs(200);
        executor = Executors.newCachedThreadPool();
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    @DisplayName("标准头解析登录态/渠道/版本、地域白名单丢弃、AB 分桶稳定")
    void 标准头解析() {
        gateway = account -> Optional.of(ServiceVehicleContext.builder()
                .ownerBound(true).vehicleModel("M1").build());
        resolver = new ServiceTargetingContextResolver(properties, gateway, executor,
                Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));
        Map<String, String> headers = Map.of(
                "X-Account-Id", "acct_1",
                "X-App-Version", "8.1.0",
                "X-Client-Type", "iOS",
                "X-Device-Id", "dev_1",
                "X-Region-Code", "999999");
        ServiceTargetingContext context = resolver.resolve(headers);
        assertEquals("8.1.0", context.getAppVersion());
        assertEquals("iOS", context.getChannel());
        assertTrue(context.getLogin());
        assertTrue(context.getOwnerBound());
        assertEquals("M1", context.getVehicleModel());
        assertNull(context.getRegionCode(), "非法地域码必须丢弃");
        String expectedBucket = String.valueOf(Long.parseLong(
                HexSha256.ofUtf8("account:acct_1").substring(0, 8), 16) % 100);
        assertEquals(expectedBucket, context.getAbBucket());

        Map<String, String> regionHeaders = Map.of("X-Region-Code", "440000");
        assertEquals("440000", resolver.resolve(regionHeaders).getRegionCode());

        ServiceTargetingContext anonymous = resolver.resolve(Map.of());
        assertFalse(anonymous.getLogin());
        assertNull(anonymous.getOwnerBound());
        assertNull(anonymous.getVehicleModel());
        assertNotNull(anonymous);
        ServiceTargetingContext device = resolver.resolve(Map.of("X-Device-Id", "dev_1"));
        assertNotNull(device.getAbBucket());
        assertEquals(device.getAbBucket(), resolver.resolve(Map.of("X-Device-Id", "dev_1")).getAbBucket());
    }

    @Test
    @DisplayName("上下文短时缓存与查询失败/超时 fail-open")
    void 缓存与降级() {
        AtomicInteger calls = new AtomicInteger();
        gateway = account -> {
            calls.incrementAndGet();
            return Optional.of(ServiceVehicleContext.builder().ownerBound(true).build());
        };
        resolver = new ServiceTargetingContextResolver(properties, gateway, executor,
                Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));
        resolver.resolve(Map.of("X-Account-Id", "acct_cache"));
        resolver.resolve(Map.of("X-Account-Id", "acct_cache"));
        assertEquals(1, calls.get(), "短时缓存命中不应重复查询 TSP");

        ServiceVehicleContextGateway failing = account -> {
            throw new IllegalStateException("tsp down");
        };
        ServiceTargetingContextResolver failingResolver = new ServiceTargetingContextResolver(
                properties, failing, executor, Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));
        ServiceTargetingContext degraded = failingResolver.resolve(Map.of("X-Account-Id", "acct_fail"));
        assertTrue(degraded.getLogin());
        assertNull(degraded.getOwnerBound());
        assertNull(degraded.getVehicleModel());
    }

    @Test
    @DisplayName("预览覆盖上下文可模拟定向维度；非法覆盖值忽略")
    void 预览覆盖() {
        gateway = account -> Optional.empty();
        resolver = new ServiceTargetingContextResolver(properties, gateway, executor,
                Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));
        ServiceTargetingContext context = resolver.resolve(Map.of(),
                Map.of("appVersion", "9.0", "login", "true", "ownerBound", "true",
                        "vehicleModel", "M3", "abBucket", "7", "regionCode", "440000"));
        assertEquals("9.0", context.getAppVersion());
        assertTrue(context.getLogin());
        assertTrue(context.getOwnerBound());
        assertEquals("M3", context.getVehicleModel());
        assertEquals("7", context.getAbBucket());
        assertEquals("440000", context.getRegionCode());
        ServiceTargetingContext invalid = resolver.resolve(Map.of(),
                Map.of("abBucket", "999", "regionCode", "bad"));
        assertNull(invalid.getAbBucket());
        assertNull(invalid.getRegionCode());
    }
}
