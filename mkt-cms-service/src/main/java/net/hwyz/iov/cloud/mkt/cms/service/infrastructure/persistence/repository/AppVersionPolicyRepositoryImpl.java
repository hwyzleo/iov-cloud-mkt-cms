package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionPolicyRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.AppVersionConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.AppVersionPolicyMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.AppVersionPolicyPo;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * App 版本更新策略仓储实现。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class AppVersionPolicyRepositoryImpl implements AppVersionPolicyRepository {

    private final AppVersionPolicyMapper policyMapper;

    @Override
    public Optional<AppVersionPolicy> find(String platform, String channel) {
        return find(platform, channel, false);
    }

    @Override
    public Optional<AppVersionPolicy> findForUpdate(String platform, String channel) {
        return find(platform, channel, true);
    }

    private Optional<AppVersionPolicy> find(String platform, String channel, boolean forUpdate) {
        QueryWrapper<AppVersionPolicyPo> wrapper = new QueryWrapper<AppVersionPolicyPo>()
                .eq("platform", platform)
                .eq("channel", channel);
        if (forUpdate) {
            wrapper.last("FOR UPDATE");
        }
        return Optional.ofNullable(policyMapper.selectOne(wrapper))
                .map(AppVersionConverter::toDomain);
    }

    @Override
    public void insert(AppVersionPolicy policy) {
        policyMapper.insert(AppVersionConverter.fromDomain(policy));
    }

    @Override
    public int update(AppVersionPolicy policy, int expectedLockVersion) {
        AppVersionPolicyPo po = AppVersionConverter.fromDomain(policy);
        UpdateWrapper<AppVersionPolicyPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("platform", policy.getPlatform())
                .eq("channel", policy.getChannel())
                .eq("lock_version", expectedLockVersion)
                .set("min_supported_version", po.getMinSupportedVersion())
                .set("enabled", po.getEnabled())
                .set("ext_json", po.getExtJson())
                .set("lock_version", po.getLockVersion())
                .set("modify_by", po.getModifyBy())
                .set("modify_time", po.getModifyTime());
        return policyMapper.update(null, wrapper);
    }
}
