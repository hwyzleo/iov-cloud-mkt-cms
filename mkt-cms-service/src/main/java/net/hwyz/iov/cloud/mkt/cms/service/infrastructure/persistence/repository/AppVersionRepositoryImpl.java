package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExplorePageList;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.AppVersionRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.AppVersionConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.AppVersionMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.AppVersionPo;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;

/**
 * App 版本记录仓储实现。
 * <p>
 * MKT-CMS-DSN-CR-017 §3.1 / §6.2：检索条件全部下推到 SQL，依赖调用方 PageHelper
 * 完成物理分页并保留 total；按 create_time DESC, id DESC 稳定排序。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class AppVersionRepositoryImpl implements AppVersionRepository {

    private final AppVersionMapper versionMapper;

    @Override
    public Optional<AppVersion> find(String versionId) {
        return Optional.ofNullable(versionMapper.selectOne(new QueryWrapper<AppVersionPo>()
                        .eq("version_id", versionId)))
                .map(AppVersionConverter::toDomain);
    }

    @Override
    public Optional<AppVersion> findForUpdate(String versionId) {
        return Optional.ofNullable(versionMapper.selectOne(new QueryWrapper<AppVersionPo>()
                        .eq("version_id", versionId)
                        .last("FOR UPDATE")))
                .map(AppVersionConverter::toDomain);
    }

    @Override
    public Optional<AppVersion> findByUniqueKey(String platform, String channel, String versionName) {
        return Optional.ofNullable(versionMapper.selectOne(new QueryWrapper<AppVersionPo>()
                        .eq("platform", platform)
                        .eq("channel", channel)
                        .eq("version_name", versionName)))
                .map(AppVersionConverter::toDomain);
    }

    @Override
    public List<AppVersion> search(AppVersionSearchCriteria criteria) {
        QueryWrapper<AppVersionPo> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(criteria.getPlatform())) {
            wrapper.eq("platform", criteria.getPlatform().trim());
        }
        if (StringUtils.hasText(criteria.getChannel())) {
            wrapper.eq("channel", criteria.getChannel().trim());
        }
        if (StringUtils.hasText(criteria.getStatus())) {
            wrapper.eq("status", criteria.getStatus().trim());
        }
        if (StringUtils.hasText(criteria.getKeyword())) {
            String keyword = criteria.getKeyword().trim();
            wrapper.and(nested -> nested.like("version_name", keyword)
                    .or().like("build_number", keyword));
        }
        wrapper.orderByDesc("create_time").orderByDesc("id");
        return ExplorePageList.map(versionMapper.selectList(wrapper), AppVersionConverter::toDomain);
    }

    @Override
    public List<AppVersion> findPublished(String platform, String channel) {
        return findPublished(platform, channel, false);
    }

    @Override
    public List<AppVersion> findPublishedForUpdate(String platform, String channel) {
        return findPublished(platform, channel, true);
    }

    private List<AppVersion> findPublished(String platform, String channel, boolean forUpdate) {
        QueryWrapper<AppVersionPo> wrapper = new QueryWrapper<AppVersionPo>()
                .eq("platform", platform)
                .eq("channel", channel)
                .eq("status", AppVersionStatus.PUBLISHED.name())
                .orderByAsc("id");
        if (forUpdate) {
            wrapper.last("FOR UPDATE");
        }
        return ExplorePageList.map(versionMapper.selectList(wrapper), AppVersionConverter::toDomain);
    }

    @Override
    public void insert(AppVersion version) {
        versionMapper.insert(AppVersionConverter.fromDomain(version));
    }

    @Override
    public int update(AppVersion version, int expectedLockVersion) {
        AppVersionPo po = AppVersionConverter.fromDomain(version);
        UpdateWrapper<AppVersionPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("version_id", version.getVersionId())
                .eq("lock_version", expectedLockVersion)
                .set("build_number", po.getBuildNumber())
                .set("release_notes_json", po.getReleaseNotesJson())
                .set("store_url", po.getStoreUrl())
                .set("update_type", po.getUpdateType())
                .set("channel_confirmed", po.getChannelConfirmed())
                .set("channel_confirmed_by", po.getChannelConfirmedBy())
                .set("channel_confirmed_at", po.getChannelConfirmedAt())
                .set("status", po.getStatus())
                .set("published_by", po.getPublishedBy())
                .set("published_at", po.getPublishedAt())
                .set("disabled_by", po.getDisabledBy())
                .set("disabled_at", po.getDisabledAt())
                .set("ext_json", po.getExtJson())
                .set("lock_version", po.getLockVersion())
                .set("modify_by", po.getModifyBy())
                .set("modify_time", po.getModifyTime());
        return versionMapper.update(null, wrapper);
    }
}
