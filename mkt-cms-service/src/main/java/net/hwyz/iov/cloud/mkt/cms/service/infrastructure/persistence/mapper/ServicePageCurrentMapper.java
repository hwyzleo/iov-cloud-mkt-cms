package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper;

import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePageCurrentPo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

/**
 * 服务页当前版本指针 Mapper。
 *
 * @author hwyz_leo
 */
@Mapper
public interface ServicePageCurrentMapper {

    /**
     * 查询全部当前指针（调度扫描）
     *
     * @return 当前指针列表
     */
    List<ServicePageCurrentPo> selectAll();

    /**
     * 查询当前指针
     *
     * @param pageCode 页面编码
     * @return 当前指针
     */
    ServicePageCurrentPo selectByPageCode(@Param("pageCode") String pageCode);

    /**
     * 锁读当前指针
     *
     * @param pageCode 页面编码
     * @return 当前指针
     */
    ServicePageCurrentPo selectByPageCodeForUpdate(@Param("pageCode") String pageCode);

    /**
     * 初始化空当前指针（唯一键竞争由调用方重试）
     *
     * @param pageCode 页面编码
     * @param now      服务端时间
     * @return 影响行数
     */
    int insertEmpty(@Param("pageCode") String pageCode, @Param("now") Instant now);

    /**
     * 按乐观锁切换当前指针
     *
     * @param pageCode           页面编码
     * @param expectedLockVersion 期望指针版本
     * @param releaseId          新版本标识
     * @param now                服务端时间
     * @return 影响行数
     */
    int switchPointer(@Param("pageCode") String pageCode,
                      @Param("expectedLockVersion") int expectedLockVersion,
                      @Param("releaseId") String releaseId,
                      @Param("now") Instant now);

    /**
     * 按乐观锁清空当前指针
     *
     * @param pageCode            页面编码
     * @param expectedLockVersion 期望指针版本
     * @param now                 服务端时间
     * @return 影响行数
     */
    int clearPointer(@Param("pageCode") String pageCode,
                     @Param("expectedLockVersion") int expectedLockVersion,
                     @Param("now") Instant now);

    /**
     * 调度激活：按 releaseId 比较后切换
     *
     * @param pageCode          页面编码
     * @param expectedReleaseId 期望当前版本（可为空）
     * @param newReleaseId      新版本标识
     * @param now               服务端时间
     * @return 影响行数
     */
    int activate(@Param("pageCode") String pageCode,
                 @Param("expectedReleaseId") String expectedReleaseId,
                 @Param("newReleaseId") String newReleaseId,
                 @Param("now") Instant now);

    /**
     * 调度到期：按 releaseId 比较后清空指针（不回退旧版本）
     *
     * @param pageCode          页面编码
     * @param expectedReleaseId 当前版本
     * @param now               服务端时间
     * @return 影响行数
     */
    int expire(@Param("pageCode") String pageCode,
               @Param("expectedReleaseId") String expectedReleaseId,
               @Param("now") Instant now);
}
