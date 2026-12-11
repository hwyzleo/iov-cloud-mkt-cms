package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/**
 * 探索页聚合搜索单域结果（分域独立分页）。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.2 / D-031-3、D-031-4、INV-042：
 * 「真无结果（total=0 且 unavailable=false）」与「域不可用（unavailable=true）」必须显式区分，
 * 不得以空列表伪装不可用。
 *
 * @param <T> 条目类型
 * @author hwyz_leo
 */
@Getter
@Builder
@AllArgsConstructor
public class ExploreSearchPage<T> {

    /**
     * 本页条目（不可用时恒为空列表）
     */
    private final List<T> items;

    /**
     * 该域命中总数（不可用时为 0，无业务含义）
     */
    private final long total;

    /**
     * 该域页码（从 0 开始）
     */
    private final int page;

    /**
     * 该域页大小
     */
    private final int size;

    /**
     * 是否还有下一页
     */
    private final boolean hasMore;

    /**
     * 该域是否不可用（超时、异常或上游降级）
     */
    private final boolean unavailable;

    /**
     * 正常分页结果（据本页条数与总数推导 hasMore）
     *
     * @param items 本页条目
     * @param total 命中总数
     * @param page  页码（从 0 开始）
     * @param size  页大小
     * @param <T>   条目类型
     * @return 分页结果
     */
    public static <T> ExploreSearchPage<T> of(List<T> items, long total, int page, int size) {
        List<T> safeItems = items == null ? List.of() : items;
        long offset = (long) page * size;
        return new ExploreSearchPage<>(safeItems, total, page, size,
                offset + safeItems.size() < total, false);
    }

    /**
     * 域不可用结果
     *
     * @param page 页码（从 0 开始）
     * @param size 页大小
     * @param <T>  条目类型
     * @return 不可用结果
     */
    public static <T> ExploreSearchPage<T> unavailable(int page, int size) {
        return new ExploreSearchPage<>(List.of(), 0L, page, size, false, true);
    }
}
