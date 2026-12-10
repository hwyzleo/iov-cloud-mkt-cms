package net.hwyz.iov.cloud.mkt.cms.service.domain.repository;

import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleSearchCriteria;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 探索页文章仓储（根实体与不可变修订）。
 *
 * @author hwyz_leo
 */
public interface ExploreArticleRepository {

    void insert(ExploreArticle article);

    int update(ExploreArticle article, int expectedLockVersion);

    Optional<ExploreArticle> findByArticleId(String articleId);

    Optional<ExploreArticle> findByArticleIdForUpdate(String articleId);

    List<ExploreArticle> findByIds(Collection<String> articleIds);

    List<ExploreArticle> search(ExploreArticleSearchCriteria criteria);

    void insertRevision(ExploreArticleRevision revision);

    int updateDraftRevision(ExploreArticleRevision revision);

    int publishRevision(ExploreArticleRevision revision);

    Optional<ExploreArticleRevision> findRevision(String revisionId);

    Optional<ExploreArticleRevision> findLatestDraft(String articleId);

    Optional<ExploreArticleRevision> findLatestRevision(String articleId);

    /**
     * 替换修订图片（草稿可替换；发布修订不可变，不再调用）
     *
     * @param revisionId 修订标识
     * @param images     图片列表
     */
    void replaceRevisionImages(String revisionId, java.util.List<net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage> images);

    /**
     * 查询修订图片（按 sort_no）
     *
     * @param revisionId 修订标识
     * @return 图片列表
     */
    java.util.List<net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage> findRevisionImages(String revisionId);

    /**
     * 批量检索被引用的文章标识（页面条目、卡片条目或跳转目标引用）
     *
     * @param articleIds 文章标识集合
     * @return 被引用的文章标识集合
     */
    java.util.Set<String> findReferencedArticleIds(Collection<String> articleIds);

    /**
     * 查询文章四类引用明细（MKT-CMS-DSN-CR-011 §24.1.1）
     * <p>
     * 与 {@link #findReferencedArticleIds(Collection)} 使用同一领域判定，
     * 引用明细接口与删除门禁不得出现口径差；结果按稳定顺序排序。
     *
     * @param articleId 文章标识
     * @return 引用明细（无引用时为空列表）
     */
    java.util.List<net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleReference>
            findArticleReferences(String articleId);

    /**
     * 删除文章全部修订图片（仅未被引用的文章可删除）
     *
     * @param articleId 文章标识
     */
    void deleteRevisionImages(String articleId);

    /**
     * 删除文章全部修订（仅未被引用的文章可删除）
     *
     * @param articleId 文章标识
     */
    void deleteRevisions(String articleId);

    /**
     * 删除文章根实体（乐观锁）
     *
     * @param articleId          文章标识
     * @param expectedLockVersion 期望乐观锁版本
     * @return 影响行数
     */
    int deleteByArticleId(String articleId, int expectedLockVersion);
}
