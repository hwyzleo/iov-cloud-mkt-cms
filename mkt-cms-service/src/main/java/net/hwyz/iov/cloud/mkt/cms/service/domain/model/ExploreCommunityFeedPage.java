package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 社区信息流游标分页结果（社区侧 keyset 分页透传）。
 * <p>
 * MKT-CMS-DSN-CR-007 §20.3 / D-022-3：{@code nextCursor} 为社区侧不透明游标，
 * CMS 不解析，仅重新封入自身信封后下发客户端；{@code hasMore=false} 时不返回游标。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExploreCommunityFeedPage {

    private List<ExploreCommunityPost> items;

    /**
     * 社区侧续翻游标（不透明，CMS 不解析）
     */
    private String nextCursor;

    private boolean hasMore;
}
