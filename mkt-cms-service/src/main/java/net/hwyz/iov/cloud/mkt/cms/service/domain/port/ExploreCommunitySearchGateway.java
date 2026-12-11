package net.hwyz.iov.cloud.mkt.cms.service.domain.port;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreSearchCommunityResult;

/**
 * 社区聚合搜索只读网关（mkt-comm，探索页聚合搜索专用）。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.3 / D-031-2：
 * <ul>
 *   <li>一次调用返回帖子 / 话题 / 群组三域，各域独立分页；</li>
 *   <li>运行时不落库、不缓存搜索结果（INV-040）；</li>
 *   <li>实现只返回 CMS 自有模型，禁止把 {@code mkt-comm-api} 类型泄出基础设施层。</li>
 * </ul>
 * 失败语义：超时、调用异常或上游降级统一返回 {@code null}，由应用层把三域统一标记为
 * {@code unavailable=true}（AC-133、INV-042），不得以空列表伪装「无结果」。
 *
 * @author hwyz_leo
 */
public interface ExploreCommunitySearchGateway {

    /**
     * 社区三域聚合搜索
     *
     * @param keyword    关键词（已由应用层 trim 并校验长度）
     * @param viewer     查看者 userId（可空；登录态由服务端从安全上下文透传，仅用于帖子域双向拉黑排除）
     * @param postsPage  帖子域页码（从 0 开始）
     * @param postsSize  帖子域页大小
     * @param topicsPage 话题域页码（从 0 开始）
     * @param topicsSize 话题域页大小
     * @param groupsPage 群组域页码（从 0 开始）
     * @param groupsSize 群组域页大小
     * @return 三域结果；社区服务不可用时返回 {@code null}
     */
    ExploreSearchCommunityResult search(String keyword, String viewer,
                                        int postsPage, int postsSize,
                                        int topicsPage, int topicsSize,
                                        int groupsPage, int groupsSize);
}
