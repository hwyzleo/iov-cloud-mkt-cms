package net.hwyz.iov.cloud.mkt.cms.service.application.dto.result;

import lombok.Getter;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleReference;

import java.util.List;

/**
 * 文章引用明细视图（MKT-CMS-DSN-CR-011 §24.1.1 / D-029）。
 * <p>
 * 删除前预检与删除被拒后的明细展示共用本视图，与删除门禁口径完全一致。
 *
 * @author hwyz_leo
 */
@Getter
public class ExploreArticleReferenceView {

    private final String articleId;

    /**
     * 发布状态三态（UNPUBLISHED / PUBLISHED / OFFLINE）
     */
    private final String publishState;

    /**
     * 是否可删除（未被引用且非已发布）
     */
    private final boolean deletable;

    /**
     * 引用明细（稳定排序）
     */
    private final List<ExploreArticleReference> references;

    public ExploreArticleReferenceView(String articleId, String publishState, boolean deletable,
                                       List<ExploreArticleReference> references) {
        this.articleId = articleId;
        this.publishState = publishState;
        this.deletable = deletable;
        this.references = references == null ? List.of() : List.copyOf(references);
    }

    /**
     * 引用总数
     *
     * @return 引用总数
     */
    public int getReferenceCount() {
        return references.size();
    }
}
