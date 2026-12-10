package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreArticleReferenceSourceType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;

import java.util.Comparator;

/**
 * 文章引用明细（MKT-CMS-DSN-CR-011 §24.1.1 / D-029）。
 * <p>
 * 覆盖四类引用，与删除门禁口径完全一致：页面条目直接引用、页面条目跳转目标、
 * 卡片条目引用修订、卡片修订跳转目标。只读聚合，不含文章正文与作者敏感信息。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ExploreArticleReference {

    /**
     * 引用来源类型（固定排序依据）
     */
    private ExploreArticleReferenceSourceType sourceType;

    /**
     * 频道编码（页面侧定位）
     */
    private String channelCode;

    /**
     * 频道名称（当前发布修订名称）
     */
    private String channelName;

    /**
     * 页面标识
     */
    private String pageId;

    /**
     * 页面版本号（0 为草稿）
     */
    private Integer pageVersion;

    /**
     * 页面状态（DRAFT/SCHEDULED/PUBLISHED/EXPIRED/OFFLINE/CANCELED）
     */
    private String pageStatus;

    /**
     * 是否当前生效版本
     */
    private boolean current;

    /**
     * 是否草稿版本（pageVersion=0）
     */
    private boolean draft;

    /**
     * 页面组件类型（页面内定位）
     */
    private String componentType;

    /**
     * 页面组件标识
     */
    private String componentId;

    /**
     * 页面条目标识
     */
    private String itemId;

    /**
     * 条目排序号或卡片条目排序号
     */
    private Integer sortNo;

    /**
     * 卡片标识（卡片侧定位）
     */
    private String cardId;

    /**
     * 卡片名称
     */
    private String cardName;

    /**
     * 卡片修订标识
     */
    private String cardRevisionId;

    /**
     * 卡片修订号
     */
    private Integer revisionNo;

    /**
     * 是否卡片当前发布修订
     */
    private boolean cardCurrent;

    /**
     * 命中跳转目标时的目标类型（应为 ARTICLE）；条目引用为 null
     */
    private ExploreTargetType targetType;

    /**
     * 稳定排序：sourceType 固定顺序 → channelCode → pageVersion → sortNo → cardName → revisionNo
     * <p>
     * 空值统一排在最后，保证管理端展示与 105009 摘要顺序稳定可复现。
     *
     * @return 排序比较器
     */
    public static Comparator<ExploreArticleReference> stableOrder() {
        return Comparator
                .comparingInt((ExploreArticleReference reference) -> reference.getSourceType() == null
                        ? Integer.MAX_VALUE : reference.getSourceType().getOrder())
                .thenComparing(ExploreArticleReference::getChannelCode,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ExploreArticleReference::getPageVersion,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ExploreArticleReference::getSortNo,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ExploreArticleReference::getCardName,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ExploreArticleReference::getRevisionNo,
                        Comparator.nullsLast(Comparator.naturalOrder()));
    }
}
