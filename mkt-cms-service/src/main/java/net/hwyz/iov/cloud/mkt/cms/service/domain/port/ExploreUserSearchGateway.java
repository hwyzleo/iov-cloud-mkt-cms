package net.hwyz.iov.cloud.mkt.cms.service.domain.port;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchPage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchUserItem;

/**
 * 用户聚合搜索只读网关（sec-ciam，探索页聚合搜索专用）。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.3 / D-031-2：按昵称模糊检索，只返回 ACTIVE 用户
 * （封禁/未激活过滤由 sec-ciam 内部完成）；CMS 不落库、不缓存（INV-040）。
 * <p>
 * 失败语义：超时、调用异常或降级统一返回 {@code null}，由应用层标记
 * {@code unavailable=true}（AC-133、INV-042）。
 *
 * @author hwyz_leo
 */
public interface ExploreUserSearchGateway {

    /**
     * 按昵称检索用户
     *
     * @param keyword 关键词（已由应用层 trim 并校验长度）
     * @param page    页码（从 0 开始，与手机契约一致）
     * @param size    页大小
     * @return 用户域分页结果；服务不可用时返回 {@code null}
     */
    ExploreSearchPage<ExploreSearchUserItem> search(String keyword, int page, int size);
}
