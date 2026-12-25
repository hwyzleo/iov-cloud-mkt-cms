package net.hwyz.iov.cloud.mkt.cms.service.domain.repository;

import net.hwyz.iov.cloud.mkt.cms.service.application.dto.query.ServicePageSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 服务页页面仓储（草稿、不可变发布版本、组件与条目）。
 *
 * @author hwyz_leo
 */
public interface ServicePageRepository {

    void insert(ServicePage page);

    int updateDraft(ServicePage page, int expectedLockVersion);

    int updateStatus(ServicePage page);

    int offlinePublishedReleases(String pageCode, String operator, Instant now);

    Optional<ServicePage> findById(String pageId);

    Optional<ServicePage> findByIdForUpdate(String pageId);

    Optional<ServicePage> findDraft(String pageCode);

    Optional<ServicePage> findDraftForUpdate(String pageCode);

    Optional<ServicePage> findByRequestId(String requestId);

    Optional<ServicePage> findScheduled(String pageCode);

    Optional<ServicePage> findCurrentPage(String pageCode);

    List<ServicePage> findPublishedReleases(String pageCode);

    int maxPageVersion(String pageCode);

    List<ServicePage> searchReleases(ServicePageSearchCriteria criteria);

    void deletePageContent(String pageId);

    void insertComponent(ServicePageComponent component);

    void insertItem(ServicePageItem item);

    List<ServicePageComponent> listComponents(String pageId);

    List<ServicePageItem> listItems(String componentId);

    List<ServicePage> findDueSchedules(Instant now, int limit);

    List<ServicePage> findExpiredCurrent(Instant now, int limit);
}
