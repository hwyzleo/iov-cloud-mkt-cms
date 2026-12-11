package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExplorePageList;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.Activity;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivitySearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.ActivityConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ActivityImageMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ActivityMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ActivityRevisionMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ActivityImagePo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ActivityPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ActivityRevisionPo;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 活动仓储实现（根实体 + 修订 + 图集）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.2 / §21.4：管理检索与手机列表的过滤条件全部下推到 SQL，
 * 依赖调用方 PageHelper 完成物理分页并保留 total；展示状态通过 start_at / end_at 与服务端时间比较表达。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class ActivityRepositoryImpl implements ActivityRepository {

    /**
     * 展示修订：优先草稿，其次当前发布修订
     */
    private static final String DISPLAY_REVISION =
            "EXISTS (SELECT 1 FROM cms_activity_revision r"
                    + " WHERE r.activity_id = cms_activity.activity_id"
                    + " AND r.revision_id = COALESCE(cms_activity.draft_revision_id,"
                    + " cms_activity.current_revision_id)";

    private final ActivityMapper activityMapper;
    private final ActivityRevisionMapper revisionMapper;
    private final ActivityImageMapper imageMapper;

    @Override
    public Optional<Activity> find(String activityId) {
        return Optional.ofNullable(activityMapper.selectOne(new QueryWrapper<ActivityPo>()
                        .eq("activity_id", activityId)))
                .map(ActivityConverter::toDomain);
    }

    @Override
    public Optional<Activity> findForUpdate(String activityId) {
        return Optional.ofNullable(activityMapper.selectOne(new QueryWrapper<ActivityPo>()
                        .eq("activity_id", activityId)
                        .last("FOR UPDATE")))
                .map(ActivityConverter::toDomain);
    }

    @Override
    public List<Activity> search(ActivitySearchCriteria criteria, Instant now) {
        QueryWrapper<ActivityPo> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(criteria.getStatus())) {
            wrapper.eq("status", criteria.getStatus().trim());
        }
        if (StringUtils.hasText(criteria.getKeyword())) {
            String keyword = criteria.getKeyword().trim();
            wrapper.apply(DISPLAY_REVISION
                            + " AND (r.title LIKE CONCAT('%', {0}, '%')"
                            + " OR r.region_text LIKE CONCAT('%', {0}, '%')"
                            + " OR r.summary LIKE CONCAT('%', {0}, '%')))", keyword);
        }
        if (StringUtils.hasText(criteria.getRegion())) {
            wrapper.apply(DISPLAY_REVISION + " AND r.region_text LIKE CONCAT('%', {0}, '%'))",
                    criteria.getRegion().trim());
        }
        if (criteria.getPhase() != null) {
            switch (criteria.getPhase()) {
                case UPCOMING -> wrapper.apply(DISPLAY_REVISION + " AND r.start_at > {0})", now);
                case ONGOING -> wrapper.apply(DISPLAY_REVISION
                        + " AND r.start_at <= {0} AND r.end_at > {0})", now);
                case ENDED -> wrapper.apply(DISPLAY_REVISION + " AND r.end_at <= {0})", now);
                default -> {
                    // 不可达：枚举已穷举
                }
            }
        }
        if (criteria.getStartFrom() != null) {
            wrapper.apply(DISPLAY_REVISION + " AND r.start_at >= {0})", criteria.getStartFrom());
        }
        if (criteria.getStartTo() != null) {
            wrapper.apply(DISPLAY_REVISION + " AND r.start_at <= {0})", criteria.getStartTo());
        }
        wrapper.orderByDesc("modify_time").orderByDesc("activity_id");
        return ExplorePageList.map(activityMapper.selectList(wrapper), ActivityConverter::toDomain);
    }

    @Override
    public List<ActivityRevision> searchVisible(ActivityPhase phase, Instant now) {
        QueryWrapper<ActivityRevisionPo> wrapper = visibleWrapper(now);
        if (phase == ActivityPhase.UPCOMING) {
            wrapper.gt("start_at", now);
        } else if (phase == ActivityPhase.ONGOING) {
            wrapper.le("start_at", now);
        } else if (phase == ActivityPhase.ENDED) {
            // 手机列表不返回已结束活动：显式空结果，不报错
            wrapper.apply("1 = 0");
        }
        wrapper.orderByAsc("start_at").orderByAsc("activity_id");
        return ExplorePageList.map(revisionMapper.selectList(wrapper), ActivityConverter::toDomain);
    }

    @Override
    public long countVisible(Instant now) {
        Long total = revisionMapper.selectCount(visibleWrapper(now));
        return total == null ? 0L : total;
    }

    @Override
    public List<ActivityRevision> findVisiblePage(Instant now, long offset, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        QueryWrapper<ActivityRevisionPo> wrapper = visibleWrapper(now)
                .orderByAsc("start_at")
                .orderByAsc("activity_id")
                .last("LIMIT " + limit + " OFFSET " + Math.max(offset, 0L));
        return ExplorePageList.map(revisionMapper.selectList(wrapper), ActivityConverter::toDomain);
    }

    @Override
    public long countSearchVisible(String keyword, Instant now) {
        Long total = revisionMapper.selectCount(searchVisibleWrapper(keyword, now));
        return total == null ? 0L : total;
    }

    @Override
    public List<ActivityRevision> findSearchVisiblePage(String keyword, Instant now, long offset, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        QueryWrapper<ActivityRevisionPo> wrapper = searchVisibleWrapper(keyword, now)
                .orderByAsc("start_at")
                .orderByAsc("activity_id")
                .last("LIMIT " + limit + " OFFSET " + Math.max(offset, 0L));
        return ExplorePageList.map(revisionMapper.selectList(wrapper), ActivityConverter::toDomain);
    }

    /**
     * 聚合搜索可见条件：手机端可见条件 + 标题/地区模糊
     *
     * @param keyword 关键词
     * @param now     服务端当前时间
     * @return 查询条件
     */
    private QueryWrapper<ActivityRevisionPo> searchVisibleWrapper(String keyword, Instant now) {
        QueryWrapper<ActivityRevisionPo> wrapper = visibleWrapper(now);
        wrapper.and(nested -> nested.like("title", keyword).or().like("region_text", keyword));
        return wrapper;
    }

    /**
     * 手机端可见条件：修订已发布、未结束，且根实体已发布且当前指针指向该修订
     *
     * @param now 服务端当前时间
     * @return 查询条件
     */
    private QueryWrapper<ActivityRevisionPo> visibleWrapper(Instant now) {
        QueryWrapper<ActivityRevisionPo> wrapper = new QueryWrapper<>();
        wrapper.eq("revision_status", ExploreRevisionStatus.PUBLISHED.name())
                .gt("end_at", now)
                .apply("EXISTS (SELECT 1 FROM cms_activity a"
                        + " WHERE a.activity_id = cms_activity_revision.activity_id"
                        + " AND a.status = {0} AND a.current_revision_id = cms_activity_revision.revision_id)",
                        ExploreContentStatus.PUBLISHED.name());
        return wrapper;
    }

    @Override
    public void insert(Activity activity) {
        activityMapper.insert(ActivityConverter.fromDomain(activity));
    }

    @Override
    public int update(Activity activity, int expectedLockVersion) {
        UpdateWrapper<ActivityPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("activity_id", activity.getActivityId())
                .eq("lock_version", expectedLockVersion)
                .set("status", activity.getStatus() == null ? null : activity.getStatus().name())
                .set("draft_revision_id", activity.getDraftRevisionId())
                .set("current_revision_id", activity.getCurrentRevisionId())
                .set("lock_version", activity.getLockVersion())
                .set("modify_by", activity.getModifyBy())
                .set("modify_time", activity.getModifyTime());
        return activityMapper.update(null, wrapper);
    }

    @Override
    public void insertRevision(ActivityRevision revision) {
        revisionMapper.insert(ActivityConverter.fromDomain(revision));
    }

    @Override
    public int updateDraftRevision(ActivityRevision revision) {
        ActivityRevisionPo po = ActivityConverter.fromDomain(revision);
        UpdateWrapper<ActivityRevisionPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("revision_id", revision.getRevisionId())
                .eq("revision_status", ExploreRevisionStatus.DRAFT.name())
                .set("title", po.getTitle())
                .set("summary", po.getSummary())
                .set("region_text", po.getRegionText())
                .set("start_at", po.getStartAt())
                .set("end_at", po.getEndAt())
                .set("commentable", po.getCommentable())
                .set("likeable", po.getLikeable())
                .set("content_type", po.getContentType())
                .set("body", po.getBody())
                .set("content_hash", po.getContentHash())
                .set("modify_by", po.getModifyBy())
                .set("modify_time", po.getModifyTime());
        return revisionMapper.update(null, wrapper);
    }

    @Override
    public int publishRevision(ActivityRevision revision) {
        ActivityRevisionPo po = ActivityConverter.fromDomain(revision);
        UpdateWrapper<ActivityRevisionPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("revision_id", revision.getRevisionId())
                .eq("revision_status", ExploreRevisionStatus.DRAFT.name())
                .set("revision_status", ExploreRevisionStatus.PUBLISHED.name())
                .set("request_id", po.getRequestId())
                .set("request_hash", po.getRequestHash())
                .set("expected_current_revision_id", po.getExpectedCurrentRevisionId())
                .set("published_by", po.getPublishedBy())
                .set("published_at", po.getPublishedAt())
                .set("modify_by", po.getModifyBy())
                .set("modify_time", po.getModifyTime());
        return revisionMapper.update(null, wrapper);
    }

    @Override
    public Optional<ActivityRevision> findRevision(String revisionId) {
        return Optional.ofNullable(revisionMapper.selectOne(new QueryWrapper<ActivityRevisionPo>()
                        .eq("revision_id", revisionId)))
                .map(ActivityConverter::toDomain);
    }

    @Override
    public Map<String, ActivityRevision> findRevisions(Collection<String> revisionIds) {
        if (revisionIds == null || revisionIds.isEmpty()) {
            return Map.of();
        }
        Map<String, ActivityRevision> result = new LinkedHashMap<>();
        for (ActivityRevisionPo po : revisionMapper.selectList(new QueryWrapper<ActivityRevisionPo>()
                .in("revision_id", revisionIds))) {
            result.put(po.getRevisionId(), ActivityConverter.toDomain(po));
        }
        return result;
    }

    @Override
    public Optional<ActivityRevision> findLatestRevision(String activityId) {
        return Optional.ofNullable(revisionMapper.selectOne(new QueryWrapper<ActivityRevisionPo>()
                        .eq("activity_id", activityId)
                        .orderByDesc("revision_no")
                        .last("LIMIT 1")))
                .map(ActivityConverter::toDomain);
    }

    @Override
    public Optional<ActivityRevision> findCurrentPublishedRevision(String activityId) {
        ActivityPo root = activityMapper.selectOne(new QueryWrapper<ActivityPo>()
                .eq("activity_id", activityId));
        if (root == null || root.getCurrentRevisionId() == null) {
            return Optional.empty();
        }
        return findRevision(root.getCurrentRevisionId())
                .filter(revision -> revision.getRevisionStatus() == ExploreRevisionStatus.PUBLISHED);
    }

    @Override
    public Optional<ActivityRevision> findByRequestId(String requestId) {
        return Optional.ofNullable(revisionMapper.selectOne(new QueryWrapper<ActivityRevisionPo>()
                        .eq("request_id", requestId)))
                .map(ActivityConverter::toDomain);
    }

    @Override
    public void replaceImages(String revisionId, List<ActivityImage> images, String operator, Instant now) {
        imageMapper.delete(new QueryWrapper<ActivityImagePo>().eq("activity_revision_id", revisionId));
        if (images == null || images.isEmpty()) {
            return;
        }
        int sortNo = 10;
        for (ActivityImage image : images) {
            imageMapper.insert(ActivityConverter.fromDomain(image, revisionId, sortNo, operator, now));
            sortNo += 10;
        }
    }

    @Override
    public Map<String, List<ActivityImage>> findImages(Collection<String> revisionIds) {
        if (revisionIds == null || revisionIds.isEmpty()) {
            return Map.of();
        }
        Map<String, List<ActivityImage>> result = new LinkedHashMap<>();
        for (ActivityImagePo po : imageMapper.selectList(new QueryWrapper<ActivityImagePo>()
                .in("activity_revision_id", revisionIds)
                .orderByAsc("activity_revision_id")
                .orderByAsc("sort_no"))) {
            result.computeIfAbsent(po.getActivityRevisionId(), key -> new ArrayList<>())
                    .add(ActivityConverter.toDomain(po));
        }
        return result;
    }
}
