package net.hwyz.iov.cloud.mkt.cms.service.application.dto.result;

import lombok.AllArgsConstructor;
import lombok.Getter;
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

    private final ExploreCard card;

    private final ExploreCardRevision revision;

    private final List<ExploreCardItem> items;
}
