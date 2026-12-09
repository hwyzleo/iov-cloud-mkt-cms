package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.ActivityConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ActivityOperationMapper;
import org.springframework.stereotype.Repository;

/**
 * 活动操作留痕仓储实现。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class ActivityOperationRepositoryImpl implements ActivityOperationRepository {

    private final ActivityOperationMapper operationMapper;

    @Override
    public void insert(ActivityOperation operation) {
        operationMapper.insert(ActivityConverter.fromDomain(operation));
    }
}
