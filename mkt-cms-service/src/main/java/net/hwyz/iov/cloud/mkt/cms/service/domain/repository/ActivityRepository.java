package net.hwyz.iov.cloud.mkt.cms.service.domain.repository;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.Activity;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivitySearchCriteria;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 活动仓储（根实体 + 草稿/发布修订 + 封面图集）。
 *
 * @author hwyz_leo
 */
public interface ActivityRepository {

    /**
     * 按标识查询根实体
     *
     * @param activityId 活动标识
     * @return 活动
     */
    Optional<Activity> find(String activityId);

    /**
     * 按标识查询并锁定根实体
     *
     * @param activityId 活动标识
     * @return 活动
     */
    Optional<Activity> findForUpdate(String activityId);

    /**
     * 管理端检索（数据库物理分页由调用方 PageHelper 控制，返回列表保留分页元数据）
     *
     * @param criteria 检索条件
     * @param now      服务端当前时间（展示状态筛选）
     * @return 活动根实体列表
     */
    List<Activity> search(ActivitySearchCriteria criteria, Instant now);

    /**
     * 手机端列表检索：仅已发布、当前修订未下线且未结束
     *
     * @param phase 展示状态筛选（可空：UPCOMING + ONGOING）
     * @param now   服务端当前时间
     * @return 当前发布修订列表
     */
    List<ActivityRevision> searchVisible(ActivityPhase phase, Instant now);

    /**
     * 手机端列表总数：仅已发布、当前修订未下线且未结束（含未开始）
     * <p>
     * MKT-CMS-DSN-CR-009 §22.4 / D-028-3：活动列表组件使用页码物理分页，
     * 总数与分页均下推到 SQL（不得内存分页或全量拉取）。
     *
     * @param now 服务端当前时间
     * @return 总数
     */
    long countVisible(Instant now);

    /**
     * 手机端列表物理分页：仅已发布、当前修订未下线且未结束，按 startAt ASC + activityId ASC 稳定排序
     *
     * @param now    服务端当前时间
     * @param offset 偏移量（从 0 开始）
     * @param limit  本页条数
     * @return 当前发布修订列表（本页）
     */
    List<ActivityRevision> findVisiblePage(Instant now, long offset, int limit);

    /**
     * 聚合搜索活动域总数：仅已发布、当前修订未下线且未结束，标题或地区模糊命中
     * <p>
     * MKT-CMS-DSN-CR-011 §25.1.3 / D-031-6：搜索条件全部下推到 SQL，
     * 不得内存过滤或全量拉取。
     *
     * @param keyword 关键词（已由应用层 trim 并校验长度）
     * @param now     服务端当前时间
     * @return 命中总数
     */
    long countSearchVisible(String keyword, Instant now);

    /**
     * 聚合搜索活动域物理分页：仅已发布、当前修订未下线且未结束，
     * 标题或地区模糊命中，按 startAt ASC + activityId ASC 稳定排序
     *
     * @param keyword 关键词（已由应用层 trim 并校验长度）
     * @param now     服务端当前时间
     * @param offset  偏移量（从 0 开始）
     * @param limit   本页条数
     * @return 当前发布修订列表（本页）
     */
    List<ActivityRevision> findSearchVisiblePage(String keyword, Instant now, long offset, int limit);

    /**
     * 创建根实体
     *
     * @param activity 活动
     */
    void insert(Activity activity);

    /**
     * 按乐观锁更新根实体
     *
     * @param activity            活动
     * @param expectedLockVersion 期望乐观锁版本
     * @return 影响行数
     */
    int update(Activity activity, int expectedLockVersion);

    /**
     * 创建修订
     *
     * @param revision 修订
     */
    void insertRevision(ActivityRevision revision);

    /**
     * 更新草稿修订（仅 DRAFT 可改）
     *
     * @param revision 草稿修订
     * @return 影响行数
     */
    int updateDraftRevision(ActivityRevision revision);

    /**
     * 草稿定稿为 PUBLISHED（仅 DRAFT 可发布）
     *
     * @param revision 已发布修订
     * @return 影响行数
     */
    int publishRevision(ActivityRevision revision);

    /**
     * 按修订标识查询
     *
     * @param revisionId 修订标识
     * @return 修订
     */
    Optional<ActivityRevision> findRevision(String revisionId);

    /**
     * 按修订标识批量查询
     *
     * @param revisionIds 修订标识集合
     * @return 修订标识 → 修订
     */
    Map<String, ActivityRevision> findRevisions(Collection<String> revisionIds);

    /**

    /**
     * 最新修订（任意状态）
     *
     * @param activityId 活动标识
     * @return 修订
     */
    Optional<ActivityRevision> findLatestRevision(String activityId);

    /**
     * 当前已发布修订
     *
     * @param activityId 活动标识
     * @return 修订
     */
    Optional<ActivityRevision> findCurrentPublishedRevision(String activityId);

    /**
     * 按幂等请求标识查询已发布修订
     *
     * @param requestId 请求标识
     * @return 修订
     */
    Optional<ActivityRevision> findByRequestId(String requestId);

    /**
     * 替换修订图集（先删后插，草稿保存与发布前校验使用）
     *
     * @param revisionId 修订标识
     * @param images     有序图集
     * @param operator   操作人
     * @param now        服务端时间
     */
    void replaceImages(String revisionId, List<ActivityImage> images, String operator, Instant now);

    /**
     * 批量查询图集
     *
     * @param revisionIds 修订标识集合
     * @return 修订标识 → 有序图集
     */
    Map<String, List<ActivityImage>> findImages(Collection<String> revisionIds);
}
