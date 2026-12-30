package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExplorePageList;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationLog;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionOperationLogRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.AppVersionConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.AppVersionOperationLogMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.AppVersionOperationLogPo;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * App 版本管理操作留痕仓储实现。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class AppVersionOperationLogRepositoryImpl implements AppVersionOperationLogRepository {

    private final AppVersionOperationLogMapper logMapper;

    @Override
    public void insert(AppVersionOperationLog log) {
        logMapper.insert(AppVersionConverter.fromDomain(log));
    }

    @Override
    public List<AppVersionOperationLog> search(AppVersionOperationSearchCriteria criteria) {
        QueryWrapper<AppVersionOperationLogPo> wrapper = new QueryWrapper<>();
        if (criteria.getObjectType() != null) {
            wrapper.eq("object_type", criteria.getObjectType().name());
        }
        if (StringUtils.hasText(criteria.getObjectId())) {
            wrapper.eq("object_id", criteria.getObjectId().trim());
        }
        if (criteria.getAction() != null) {
            wrapper.eq("action", criteria.getAction().name());
        }
        if (StringUtils.hasText(criteria.getOperator())) {
            wrapper.eq("operator", criteria.getOperator().trim());
        }
        if (criteria.getStartTime() != null) {
            wrapper.ge("operated_at", criteria.getStartTime());
        }
        if (criteria.getEndTime() != null) {
            wrapper.le("operated_at", criteria.getEndTime());
        }
        wrapper.orderByDesc("operated_at").orderByDesc("id");
        return ExplorePageList.map(logMapper.selectList(wrapper), AppVersionConverter::toDomain);
    }
}
