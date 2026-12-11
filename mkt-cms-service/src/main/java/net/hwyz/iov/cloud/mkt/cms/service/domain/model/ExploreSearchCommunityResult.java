package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 聚合搜索社区三域结果（mkt-comm 单次调用返回帖子 / 话题 / 群组）。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.3：三域共用一个远程调用，任一域结构缺失按该域不可用处理；
 * 整体调用失败或降级时网关返回 {@code null}，由应用层把三域统一标记为 unavailable。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ExploreSearchCommunityResult {

    private final ExploreSearchPage<ExploreSearchPostItem> posts;

    private final ExploreSearchPage<ExploreSearchTopicItem> topics;

    private final ExploreSearchPage<ExploreSearchGroupItem> groups;
}
