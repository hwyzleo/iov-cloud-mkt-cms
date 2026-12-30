package net.hwyz.iov.cloud.mkt.cms.service.domain.repository;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionSearchCriteria;

import java.util.List;
import java.util.Optional;

/**
 * App 版本记录仓储。
 *
 * @author hwyz_leo
 */
public interface AppVersionRepository {

    /**
     * 按版本业务标识查询
     *
     * @param versionId 版本标识
     * @return 版本记录
     */
    Optional<AppVersion> find(String versionId);

    /**
     * 按版本业务标识查询并加行锁（写事务并发保护）
     *
     * @param versionId 版本标识
     * @return 版本记录
     */
    Optional<AppVersion> findForUpdate(String versionId);

    /**
     * 按平台+渠道+版本号查询（唯一键）
     *
     * @param platform    平台
     * @param channel     渠道
     * @param versionName 版本号
     * @return 版本记录
     */
    Optional<AppVersion> findByUniqueKey(String platform, String channel, String versionName);

    /**
     * 管理端列表检索（数据库物理分页由调用方 PageHelper 控制）
     *
     * @param criteria 检索条件
     * @return 版本列表（按 create_time DESC, id DESC）
     */
    List<AppVersion> search(AppVersionSearchCriteria criteria);

    /**
     * 查询同平台+渠道全部已发布版本（移动端检查与策略校验）
     *
     * @param platform 平台
     * @param channel  渠道
     * @return 已发布版本列表
     */
    List<AppVersion> findPublished(String platform, String channel);

    /**
     * 查询同平台+渠道全部已发布版本并加行锁（强制策略校验事务内使用）
     *
     * @param platform 平台
     * @param channel  渠道
     * @return 已发布版本列表
     */
    List<AppVersion> findPublishedForUpdate(String platform, String channel);

    /**
     * 新增版本
     *
     * @param version 版本记录
     */
    void insert(AppVersion version);

    /**
     * 按乐观锁更新版本
     *
     * @param version             更新后的版本
     * @param expectedLockVersion 期望乐观锁版本
     * @return 影响行数
     */
    int update(AppVersion version, int expectedLockVersion);
}
