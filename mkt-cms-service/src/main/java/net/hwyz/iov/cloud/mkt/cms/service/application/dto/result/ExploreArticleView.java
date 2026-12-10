package net.hwyz.iov.cloud.mkt.cms.service.application.dto.result;

import lombok.Getter;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision;

/**
 * 探索页文章管理视图（根实体 + 当前/最新修订 + 可删除标记）。
 * <p>
 * MKT-CMS-DSN-CR-003 §4.1：根实体状态为 PUBLISHED / OFFLINE，但新建文章在尚无当前发布修订前
 * 根状态同为 PUBLISHED，因此管理端必须结合 {@code publishState} 区分「未发布 / 已发布 / 已下线」，
 * 避免把未发布文章展示为已发布（同 MKT-CMS-DSN-CR-008 §21.11 活动口径）。
 *
 * @author hwyz_leo
 */
@Getter
public class ExploreArticleView {

    /**
     * 尚未发布（无当前发布修订）
     */
    public static final String PUBLISH_STATE_UNPUBLISHED = "UNPUBLISHED";

    /**
     * 已发布
     */
    public static final String PUBLISH_STATE_PUBLISHED = "PUBLISHED";

    /**
     * 已下线
     */
    public static final String PUBLISH_STATE_OFFLINE = "OFFLINE";

    private final ExploreArticle article;

    private final ExploreArticleRevision revision;

    /**
     * 是否可删除：未被任何页面条目、卡片条目或跳转目标引用
     */
    private final boolean deletable;

    public ExploreArticleView(ExploreArticle article, ExploreArticleRevision revision) {
        this(article, revision, false);
    }

    public ExploreArticleView(ExploreArticle article, ExploreArticleRevision revision, boolean deletable) {
        this.article = article;
        this.revision = revision;
        this.deletable = deletable;
    }

    /**
     * 发布状态（以当前发布修订是否存在为主，根状态只区分已发布/已下线）
     *
     * @return UNPUBLISHED / PUBLISHED / OFFLINE
     */
    public String getPublishState() {
        return publishStateOf(article);
    }

    /**
     * 派生指定文章根的发布状态
     *
     * @param article 文章根实体
     * @return UNPUBLISHED / PUBLISHED / OFFLINE
     */
    public static String publishStateOf(ExploreArticle article) {
        if (article == null || article.getCurrentRevisionId() == null) {
            return PUBLISH_STATE_UNPUBLISHED;
        }
        return article.getStatus() == ExploreContentStatus.OFFLINE
                ? PUBLISH_STATE_OFFLINE : PUBLISH_STATE_PUBLISHED;
    }
}
