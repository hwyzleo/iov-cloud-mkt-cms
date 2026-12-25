package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.query.ServicePageSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExplorePageList;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.ServiceConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ServicePageComponentMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ServicePageCurrentMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ServicePageItemMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ServicePageMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePageComponentPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePageCurrentPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePageItemPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePagePo;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 服务页页面仓储实现。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class ServicePageRepositoryImpl implements ServicePageRepository {

    private final ServicePageMapper pageMapper;
    private final ServicePageComponentMapper componentMapper;
    private final ServicePageItemMapper itemMapper;
    private final ServicePageCurrentMapper currentMapper;

    @Override
    public void insert(ServicePage page) {
        pageMapper.insert(ServiceConverter.fromDomain(page));
    }

    @Override
    public int updateDraft(ServicePage page, int expectedLockVersion) {
        UpdateWrapper<ServicePagePo> wrapper = new UpdateWrapper<>();
        wrapper.eq("page_id", page.getPageId())
                .eq("page_version", 0)
                .eq("lock_version", expectedLockVersion)
                .set("lock_version", page.getLockVersion())
                .set("targeting_json", page.getTargeting() == null || page.getTargeting().isEmpty()
                        ? null : net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceJson.write(page.getTargeting()))
                .set("content_hash", page.getContentHash())
                .set("modify_by", page.getModifyBy())
                .set("modify_time", page.getModifyTime());
        return pageMapper.update(null, wrapper);
    }

    @Override
    public int updateStatus(ServicePage page) {
        UpdateWrapper<ServicePagePo> wrapper = new UpdateWrapper<>();
        wrapper.eq("page_id", page.getPageId())
                .set("status", page.getStatus() == null ? null : page.getStatus().name())
                .set("published_by", page.getPublishedBy())
                .set("published_at", page.getPublishedAt())
                .set("offline_at", page.getOfflineAt())
                .set("modify_by", page.getModifyBy())
                .set("modify_time", page.getModifyTime());
        return pageMapper.update(null, wrapper);
    }

    @Override
    public int offlinePublishedReleases(String pageCode, String operator, Instant now) {
        UpdateWrapper<ServicePagePo> wrapper = new UpdateWrapper<>();
        wrapper.eq("page_code", pageCode)
                .eq("status", ServicePageStatus.PUBLISHED.name())
                .gt("page_version", 0)
                .set("status", ServicePageStatus.OFFLINE.name())
                .set("offline_at", now)
                .set("modify_by", operator)
                .set("modify_time", now);
        return pageMapper.update(null, wrapper);
    }

    @Override
    public Optional<ServicePage> findById(String pageId) {
        return Optional.ofNullable(pageMapper.selectOne(new QueryWrapper<ServicePagePo>()
                        .eq("page_id", pageId)))
                .map(ServiceConverter::toDomain);
    }

    @Override
    public Optional<ServicePage> findByIdForUpdate(String pageId) {
        return Optional.ofNullable(pageMapper.selectOne(new QueryWrapper<ServicePagePo>()
                        .eq("page_id", pageId)
                        .last("FOR UPDATE")))
                .map(ServiceConverter::toDomain);
    }

    @Override
    public Optional<ServicePage> findDraft(String pageCode) {
        return Optional.ofNullable(pageMapper.selectOne(new QueryWrapper<ServicePagePo>()
                        .eq("page_code", pageCode)
                        .eq("page_version", 0)))
                .map(ServiceConverter::toDomain);
    }

    @Override
    public Optional<ServicePage> findDraftForUpdate(String pageCode) {
        return Optional.ofNullable(pageMapper.selectOne(new QueryWrapper<ServicePagePo>()
                        .eq("page_code", pageCode)
                        .eq("page_version", 0)
                        .last("FOR UPDATE")))
                .map(ServiceConverter::toDomain);
    }

    @Override
    public Optional<ServicePage> findByRequestId(String requestId) {
        if (!StringUtils.hasText(requestId)) {
            return Optional.empty();
        }
        return Optional.ofNullable(pageMapper.selectOne(new QueryWrapper<ServicePagePo>()
                        .eq("request_id", requestId)))
                .map(ServiceConverter::toDomain);
    }

    @Override
    public Optional<ServicePage> findScheduled(String pageCode) {
        return Optional.ofNullable(pageMapper.selectOne(new QueryWrapper<ServicePagePo>()
                        .eq("page_code", pageCode)
                        .eq("status", ServicePageStatus.SCHEDULED.name())
                        .orderByDesc("page_version")
                        .last("LIMIT 1")))
                .map(ServiceConverter::toDomain);
    }

    @Override
    public Optional<ServicePage> findCurrentPage(String pageCode) {
        ServicePageCurrentPo current = currentMapper.selectByPageCode(pageCode);
        if (current == null || !StringUtils.hasText(current.getReleaseId())) {
            return Optional.empty();
        }
        return findById(current.getReleaseId());
    }

    @Override
    public List<ServicePage> findPublishedReleases(String pageCode) {
        return pageMapper.selectList(new QueryWrapper<ServicePagePo>()
                        .eq("page_code", pageCode)
                        .eq("status", ServicePageStatus.PUBLISHED.name())
                        .gt("page_version", 0)
                        .orderByDesc("page_version")).stream()
                .map(ServiceConverter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public int maxPageVersion(String pageCode) {
        ServicePagePo po = pageMapper.selectOne(new QueryWrapper<ServicePagePo>()
                .select("MAX(page_version) AS page_version")
                .eq("page_code", pageCode));
        return po == null || po.getPageVersion() == null ? 0 : po.getPageVersion();
    }

    @Override
    public List<ServicePage> searchReleases(ServicePageSearchCriteria criteria) {
        QueryWrapper<ServicePagePo> wrapper = new QueryWrapper<>();
        wrapper.gt("page_version", 0);
        if (StringUtils.hasText(criteria.getPageCode())) {
            wrapper.eq("page_code", criteria.getPageCode().trim());
        }
        if (StringUtils.hasText(criteria.getStatus())) {
            wrapper.eq("status", criteria.getStatus().trim().toUpperCase(java.util.Locale.ROOT));
        }
        wrapper.orderByDesc("page_version");
        return ExplorePageList.map(pageMapper.selectList(wrapper), ServiceConverter::toDomain);
    }

    @Override
    public void deletePageContent(String pageId) {
        itemMapper.delete(new QueryWrapper<ServicePageItemPo>()
                .apply("component_id IN (SELECT component_id FROM cms_service_page_component"
                        + " WHERE page_id = {0})", pageId));
        componentMapper.delete(new QueryWrapper<ServicePageComponentPo>().eq("page_id", pageId));
    }

    @Override
    public void insertComponent(ServicePageComponent component) {
        componentMapper.insert(ServiceConverter.fromDomain(component));
    }

    @Override
    public void insertItem(ServicePageItem item) {
        itemMapper.insert(ServiceConverter.fromDomain(item));
    }

    @Override
    public List<ServicePageComponent> listComponents(String pageId) {
        return componentMapper.selectList(new QueryWrapper<ServicePageComponentPo>()
                        .eq("page_id", pageId)
                        .orderByAsc("sort_no")).stream()
                .map(ServiceConverter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ServicePageItem> listItems(String componentId) {
        return itemMapper.selectList(new QueryWrapper<ServicePageItemPo>()
                        .eq("component_id", componentId)
                        .orderByAsc("sort_no", "item_id")).stream()
                .map(ServiceConverter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ServicePage> findDueSchedules(Instant now, int limit) {
        return pageMapper.selectList(new QueryWrapper<ServicePagePo>()
                        .eq("status", ServicePageStatus.SCHEDULED.name())
                        .le("effective_at", now)
                        .orderByAsc("effective_at")
                        .last("LIMIT " + limit)).stream()
                .map(ServiceConverter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ServicePage> findExpiredCurrent(Instant now, int limit) {
        List<ServicePageCurrentPo> currents = currentMapper.selectAll();
        List<String> releaseIds = currents.stream()
                .map(ServicePageCurrentPo::getReleaseId)
                .filter(releaseId -> releaseId != null && !releaseId.isEmpty())
                .distinct()
                .collect(Collectors.toList());
        if (releaseIds.isEmpty()) {
            return List.of();
        }
        return pageMapper.selectList(new QueryWrapper<ServicePagePo>()
                        .in("page_id", releaseIds)
                        .eq("status", ServicePageStatus.PUBLISHED.name())
                        .le("expire_at", now)
                        .last("LIMIT " + limit)).stream()
                .map(ServiceConverter::toDomain)
                .collect(Collectors.toList());
    }
}
