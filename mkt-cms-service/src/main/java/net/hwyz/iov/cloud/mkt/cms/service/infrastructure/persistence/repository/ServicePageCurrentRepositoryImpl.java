package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageCurrent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.ServiceConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ServicePageCurrentMapper;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

/**
 * 服务页当前版本指针仓储实现。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class ServicePageCurrentRepositoryImpl implements ServicePageCurrentRepository {

    private final ServicePageCurrentMapper currentMapper;

    @Override
    public Optional<ServicePageCurrent> find(String pageCode) {
        return Optional.ofNullable(currentMapper.selectByPageCode(pageCode))
                .map(ServiceConverter::toDomain);
    }

    @Override
    public Optional<ServicePageCurrent> lock(String pageCode) {
        return Optional.ofNullable(currentMapper.selectByPageCodeForUpdate(pageCode))
                .map(ServiceConverter::toDomain);
    }

    @Override
    public void insertEmpty(String pageCode, Instant now) {
        currentMapper.insertEmpty(pageCode, now);
    }

    @Override
    public int switchPointer(String pageCode, int expectedLockVersion, String releaseId, Instant now) {
        return currentMapper.switchPointer(pageCode, expectedLockVersion, releaseId, now);
    }

    @Override
    public int clearPointer(String pageCode, int expectedLockVersion, Instant now) {
        return currentMapper.clearPointer(pageCode, expectedLockVersion, now);
    }

    @Override
    public int activate(String pageCode, String expectedReleaseId, String newReleaseId, Instant now) {
        return currentMapper.activate(pageCode, expectedReleaseId, newReleaseId, now);
    }

    @Override
    public int expire(String pageCode, String expectedReleaseId, Instant now) {
        return currentMapper.expire(pageCode, expectedReleaseId, now);
    }
}
