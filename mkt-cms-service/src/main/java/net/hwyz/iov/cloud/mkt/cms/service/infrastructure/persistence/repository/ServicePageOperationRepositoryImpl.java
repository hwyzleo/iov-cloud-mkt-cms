package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.ServiceConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ServicePageOperationMapper;
import org.springframework.stereotype.Repository;

/**
 * 服务页操作留痕仓储实现。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class ServicePageOperationRepositoryImpl implements ServicePageOperationRepository {

    private final ServicePageOperationMapper operationMapper;

    @Override
    public void insert(ServicePageOperation operation) {
        operationMapper.insert(ServiceConverter.fromDomain(operation));
    }
}
