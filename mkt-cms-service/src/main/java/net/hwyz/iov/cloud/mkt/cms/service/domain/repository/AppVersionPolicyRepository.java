package net.hwyz.iov.cloud.mkt.cms.service.domain.repository;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionPolicy;

import java.util.Optional;

/**
 * App 版本更新策略仓储。
 *
 * @author hwyz_leo
 */
public interface AppVersionPolicyRepository {

    /**
     * 按平台+渠道查询策略
     *
     * @param platform 平台
     * @param channel  渠道
     * @return 策略
     */
    Optional<AppVersionPolicy> find(String platform, String channel);

    /**
     * 按平台+渠道查询策略并加行锁（写事务并发保护）
     *
     * @param platform 平台
     * @param channel  渠道
     * @return 策略
     */
    Optional<AppVersionPolicy> findForUpdate(String platform, String channel);

    /**
     * 新增策略
     *
     * @param policy 策略
     */
    void insert(AppVersionPolicy policy);

    /**
     * 按乐观锁更新策略
     *
     * @param policy              更新后的策略
     * @param expectedLockVersion 期望乐观锁版本
     * @return 影响行数
     */
    int update(AppVersionPolicy policy, int expectedLockVersion);
}
