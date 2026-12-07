package net.hwyz.iov.cloud.mkt.cms.service.domain.repository;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreContentSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardRevision;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 探索页卡片仓储（根实体、修订与有序文章条目）。
 *
 * @author hwyz_leo
 */
public interface ExploreCardRepository {

    void insert(ExploreCard card);

    int update(ExploreCard card, int expectedLockVersion);

    Optional<ExploreCard> findByCardId(String cardId);

    Optional<ExploreCard> findByCardIdForUpdate(String cardId);

    List<ExploreCard> search(ExploreContentSearchCriteria criteria);

    void insertRevision(ExploreCardRevision revision);

    int updateDraftRevision(ExploreCardRevision revision);

    int publishRevision(ExploreCardRevision revision);

    Optional<ExploreCardRevision> findRevision(String revisionId);

    Optional<ExploreCardRevision> findLatestDraft(String cardId);

    Optional<ExploreCardRevision> findLatestRevision(String cardId);

    void replaceItems(String cardRevisionId, List<ExploreCardItem> items);

    List<ExploreCardItem> listItems(String cardRevisionId);

    /**
     * 指定卡片修订的卡片详情页 keyset 分页（按人工顺序）
     *
     * @param cardRevisionId 卡片修订标识
     * @param lastSortNo      游标排序（首页为空）
     * @param limit           页大小
     * @return 条目列表
     */
    List<ExploreCardItem> listItemsAfter(String cardRevisionId, Integer lastSortNo, int limit);

    /**
     * 替换卡片修订图集（草稿修订专用；已发布修订不可改删）
     *
     * @param cardRevisionId 卡片修订标识
     * @param images          有序图集
     */
    void replaceRevisionImages(String cardRevisionId, List<ExploreImage> images);

    /**
     * 查询卡片修订图集
     *
     * @param cardRevisionId 卡片修订标识
     * @return 有序图集
     */
    List<ExploreImage> findRevisionImages(String cardRevisionId);

    /**
     * 批量查询卡片修订图集
     *
     * @param cardRevisionIds 卡片修订标识集合
     * @return 修订标识 → 有序图集
     */
    Map<String, List<ExploreImage>> findRevisionImagesByIds(Collection<String> cardRevisionIds);

    /**
     * 批量查询卡片根实体
     *
     * @param cardIds 卡片标识集合
     * @return 卡片列表
     */
    List<ExploreCard> findByIds(java.util.Collection<String> cardIds);
}
