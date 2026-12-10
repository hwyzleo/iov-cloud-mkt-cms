package net.hwyz.iov.cloud.mkt.cms.service.common.enums;

/**
 * 文章引用来源类型（MKT-CMS-DSN-CR-011 §24.1.1 / D-029）。
 * <p>
 * 与删除门禁四类引用口径完全一致：页面条目直接引用（{@link #PAGE_ITEM}）、
 * 页面条目跳转目标（{@link #PAGE_TARGET}）、卡片条目引用修订（{@link #CARD_ITEM}）、
 * 卡片修订跳转目标（{@link #CARD_TARGET}）。
 * 序号用于引用明细的固定排序（sourceType 固定顺序优先）。
 *
 * @author hwyz_leo
 */
public enum ExploreArticleReferenceSourceType {

    /**
     * 页面条目直接引用文章（cms_explore_page_item.item_type=ARTICLE）
     */
    PAGE_ITEM(1, "页面条目", "条目"),

    /**
     * 页面条目跳转目标指向文章或文章修订（target_type=ARTICLE）
     */
    PAGE_TARGET(2, "页面跳转目标", "跳转目标"),

    /**
     * 卡片条目引用文章修订（cms_explore_card_item.article_revision_id）
     */
    CARD_ITEM(3, "卡片条目", "条目"),

    /**
     * 卡片修订跳转目标指向文章或文章修订（target_type=ARTICLE）
     */
    CARD_TARGET(4, "卡片跳转目标", "跳转目标");

    private final int order;

    private final String label;

    private final String summaryLabel;

    ExploreArticleReferenceSourceType(int order, String label, String summaryLabel) {
        this.order = order;
        this.label = label;
        this.summaryLabel = summaryLabel;
    }

    /**
     * 固定排序序号
     *
     * @return 排序序号
     */
    public int getOrder() {
        return order;
    }

    /**
     * 中文标签（管理端引用明细展示）
     *
     * @return 中文标签
     */
    public String getLabel() {
        return label;
    }

    /**
     * 摘要标签（105009 detail 摘要）
     *
     * @return 摘要标签
     */
    public String getSummaryLabel() {
        return summaryLabel;
    }
}
