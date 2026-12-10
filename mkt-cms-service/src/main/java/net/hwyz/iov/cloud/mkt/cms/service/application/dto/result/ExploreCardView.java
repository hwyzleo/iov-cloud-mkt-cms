package net.hwyz.iov.cloud.mkt.cms.service.application.dto.result;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardRevision;

import java.util.List;

/**
 * 探索页卡片管理视图（根实体 + 修订 + 有序文章条目）。
 *
 * @author hwyz_leo
 */
@Getter
@AllArgsConstructor
public class ExploreCardView {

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

    private final ExploreCard card;

    private final ExploreCardRevision revision;

    private final List<ExploreCardItem> items;

    /**
     * 发布状态（以当前发布修订是否存在为主，根状态只区分已发布/已下线）
     *
     * @return UNPUBLISHED / PUBLISHED / OFFLINE
     */
    public String getPublishState() {
        if (card == null || card.getCurrentRevisionId() == null) {
            return PUBLISH_STATE_UNPUBLISHED;
        }
        return card.getStatus() == ExploreContentStatus.OFFLINE
                ? PUBLISH_STATE_OFFLINE : PUBLISH_STATE_PUBLISHED;
    }
}
