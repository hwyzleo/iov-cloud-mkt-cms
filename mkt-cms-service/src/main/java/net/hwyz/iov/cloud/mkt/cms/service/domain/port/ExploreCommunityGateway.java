package net.hwyz.iov.cloud.mkt.cms.service.domain.port;

import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityFeedPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCommunityGroupPage;

/**
 * 社区只读网关（mkt-comm，探索页社区动态组件专用）。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.5 / D-022-1：探索页对社区内容是<b>运行时只读</b>——
 * 不物化、不落库、不写回。实现返回 CMS 自有模型，禁止把 {@code mkt-comm-api} 类型泄出基础设施层。
 * <p>
 * 失败语义：任何超时、调用异常、降级或返回结构不可用，统一抛
 * {@link ExploreErrorCode#EXPLORE_TEMPORARILY_UNAVAILABLE}；首页与预览由应用层降级为
 * {@code unavailable=true}，翻页则直接返回 105016，不得以空列表伪造末页（INV-029）。
 *
 * @author hwyz_leo
 */
public interface ExploreCommunityGateway {

    /**
     * 社区信息流（keyset 游标分页）
     *
     * @param sort   排序：{@code latest} 最新 / {@code hot} 热门
     * @param cursor 社区侧不透明游标（首页为空）
     * @param limit  每批条数（CMS 侧已收敛，恒不超过社区上限）
     * @return 游标分页结果
     */
    ExploreCommunityFeedPage fetchFeed(String sort, String cursor, int limit);

    /**
     * 社区群组（offset 分页，仅正常且非私密群组）
     *
     * @param groupType 群组类型（可空表示不筛选）
     * @param page      页码（从 0 开始）
     * @param size      页大小
     * @return 页码分页结果
     */
    ExploreCommunityGroupPage fetchGroups(String groupType, int page, int size);

    /**
     * 构造社区服务不可用异常
     *
     * @param detail 明细（不得包含帖子正文）
     * @param cause  原因（可空）
     * @return 业务异常
     */
    static ExploreException unavailable(String detail, Throwable cause) {
        return new ExploreException(ExploreErrorCode.EXPLORE_TEMPORARILY_UNAVAILABLE, detail, cause);
    }
}
