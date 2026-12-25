package net.hwyz.iov.cloud.mkt.cms.service.domain.repository;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageCurrent;

import java.time.Instant;
import java.util.Optional;

/**
 * 服务页当前版本指针仓储。
 *
 * @author hwyz_leo
 */
public interface ServicePageCurrentRepository {

    Optional<ServicePageCurrent> find(String pageCode);

    Optional<ServicePageCurrent> lock(String pageCode);

    void insertEmpty(String pageCode, Instant now);

    int switchPointer(String pageCode, int expectedLockVersion, String releaseId, Instant now);

    int clearPointer(String pageCode, int expectedLockVersion, Instant now);

    int activate(String pageCode, String expectedReleaseId, String newReleaseId, Instant now);

    int expire(String pageCode, String expectedReleaseId, Instant now);
}
