package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExplorePageList;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreArticleReferenceSourceType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreItemType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleReference;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.ExploreConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreArticleImageMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreArticleMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreArticleRevisionMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreCardItemMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreCardMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreCardRevisionMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreChannelMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreChannelRevisionMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExplorePageComponentMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExplorePageCurrentMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExplorePageItemMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExplorePageMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreArticleImagePo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreArticlePo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreArticleRevisionPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreCardItemPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreCardPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreCardRevisionPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreChannelPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreChannelRevisionPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExplorePageComponentPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExplorePageCurrentPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExplorePageItemPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExplorePagePo;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 探索页文章仓储实现。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class ExploreArticleRepositoryImpl implements ExploreArticleRepository {

    private final ExploreArticleMapper articleMapper;
    private final ExploreArticleRevisionMapper revisionMapper;
    private final ExploreArticleImageMapper imageMapper;
    private final ExploreCardItemMapper cardItemMapper;
    private final ExploreCardRevisionMapper cardRevisionMapper;
    private final ExploreCardMapper cardMapper;
    private final ExplorePageItemMapper pageItemMapper;
    private final ExplorePageComponentMapper pageComponentMapper;
    private final ExplorePageMapper pageMapper;
    private final ExplorePageCurrentMapper pageCurrentMapper;
    private final ExploreChannelMapper channelMapper;
    private final ExploreChannelRevisionMapper channelRevisionMapper;

    @Override
    public void insert(ExploreArticle article) {
        articleMapper.insert(ExploreConverter.fromDomain(article));
    }

    @Override
    public int update(ExploreArticle article, int expectedLockVersion) {
        UpdateWrapper<ExploreArticlePo> wrapper = new UpdateWrapper<>();
        wrapper.eq("article_id", article.getArticleId())
                .eq("lock_version", expectedLockVersion)
                .set("status", article.getStatus() == null ? null : article.getStatus().name())
                .set("current_revision_id", article.getCurrentRevisionId())
                .set("lock_version", article.getLockVersion())
                .set("modify_by", article.getModifyBy())
                .set("modify_time", article.getModifyTime());
        return articleMapper.update(null, wrapper);
    }

    @Override
    public Optional<ExploreArticle> findByArticleId(String articleId) {
        return Optional.ofNullable(articleMapper.selectOne(new QueryWrapper<ExploreArticlePo>()
                        .eq("article_id", articleId)))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public Optional<ExploreArticle> findByArticleIdForUpdate(String articleId) {
        return Optional.ofNullable(articleMapper.selectOne(new QueryWrapper<ExploreArticlePo>()
                        .eq("article_id", articleId)
                        .last("FOR UPDATE")))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public List<ExploreArticle> findByIds(Collection<String> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return List.of();
        }
        return articleMapper.selectList(new QueryWrapper<ExploreArticlePo>()
                        .in("article_id", articleIds)).stream()
                .map(ExploreConverter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ExploreArticle> search(ExploreArticleSearchCriteria criteria) {
        QueryWrapper<ExploreArticlePo> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(criteria.getSourceType())) {
            wrapper.eq("source_type", criteria.getSourceType().trim());
        }
        if (StringUtils.hasText(criteria.getStatus())) {
            wrapper.eq("status", criteria.getStatus().trim());
        }
        if (StringUtils.hasText(criteria.getTitle())) {
            wrapper.apply("EXISTS (SELECT 1 FROM cms_explore_article_revision r"
                            + " WHERE r.article_id = cms_explore_article.article_id"
                            + " AND r.title LIKE CONCAT('%', {0}, '%'))", criteria.getTitle().trim());
        }
        wrapper.orderByDesc("create_time");
        return ExplorePageList.map(articleMapper.selectList(wrapper), ExploreConverter::toDomain);
    }

    @Override
    public void insertRevision(ExploreArticleRevision revision) {
        revisionMapper.insert(ExploreConverter.fromDomain(revision));
    }

    @Override
    public int updateDraftRevision(ExploreArticleRevision revision) {
        ExploreArticleRevisionPo po = ExploreConverter.fromDomain(revision);
        UpdateWrapper<ExploreArticleRevisionPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("revision_id", revision.getRevisionId())
                .eq("status", ExploreRevisionStatus.DRAFT.name())
                .set("title", po.getTitle())
                .set("summary", po.getSummary())
                .set("cover_url", po.getCoverUrl())
                .set("cover_width", po.getCoverWidth())
                .set("cover_height", po.getCoverHeight())
                .set("cover_mime", po.getCoverMime())
                .set("cover_size", po.getCoverSize())
                .set("author_name", po.getAuthorName())
                .set("author_avatar_url", po.getAuthorAvatarUrl())
                .set("display_at", po.getDisplayAt())
                .set("content_type", po.getContentType())
                .set("body", po.getBody())
                .set("content_hash", po.getContentHash())
                .set("sanitizer_version", po.getSanitizerVersion())
                .set("source_content_id", po.getSourceContentId())
                .set("native_route_code", po.getNativeRouteCode())
                .set("modify_by", po.getModifyBy())
                .set("modify_time", po.getModifyTime());
        return revisionMapper.update(null, wrapper);
    }

    @Override
    public int publishRevision(ExploreArticleRevision revision) {
        UpdateWrapper<ExploreArticleRevisionPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("revision_id", revision.getRevisionId())
                .eq("status", ExploreRevisionStatus.DRAFT.name())
                .set("status", ExploreRevisionStatus.PUBLISHED.name())
                .set("published_at", revision.getPublishedAt())
                .set("modify_by", revision.getModifyBy())
                .set("modify_time", revision.getModifyTime());
        return revisionMapper.update(null, wrapper);
    }

    @Override
    public Optional<ExploreArticleRevision> findRevision(String revisionId) {
        return Optional.ofNullable(revisionMapper.selectOne(new QueryWrapper<ExploreArticleRevisionPo>()
                        .eq("revision_id", revisionId)))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public Optional<ExploreArticleRevision> findLatestDraft(String articleId) {
        return Optional.ofNullable(revisionMapper.selectOne(new QueryWrapper<ExploreArticleRevisionPo>()
                        .eq("article_id", articleId)
                        .eq("status", ExploreRevisionStatus.DRAFT.name())
                        .orderByDesc("revision_no")
                        .last("LIMIT 1")))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public Optional<ExploreArticleRevision> findLatestRevision(String articleId) {
        return Optional.ofNullable(revisionMapper.selectOne(new QueryWrapper<ExploreArticleRevisionPo>()
                        .eq("article_id", articleId)
                        .orderByDesc("revision_no")
                        .last("LIMIT 1")))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public void replaceRevisionImages(String revisionId, List<ExploreImage> images) {
        imageMapper.delete(new QueryWrapper<ExploreArticleImagePo>()
                .eq("article_revision_id", revisionId));
        if (images == null || images.isEmpty()) {
            return;
        }
        int sortNo = 10;
        for (ExploreImage image : images) {
            ExploreArticleImagePo po = new ExploreArticleImagePo();
            po.setArticleRevisionId(revisionId);
            po.setSortNo(sortNo);
            po.setUrl(image.getUrl());
            po.setWidth(image.getWidth());
            po.setHeight(image.getHeight());
            po.setMime(image.getMime());
            po.setSize(image.getSize());
            imageMapper.insert(po);
            sortNo += 10;
        }
    }

    @Override
    public List<ExploreImage> findRevisionImages(String revisionId) {
        return imageMapper.selectList(new QueryWrapper<ExploreArticleImagePo>()
                        .eq("article_revision_id", revisionId)
                        .orderByAsc("sort_no")).stream()
                .map(po -> ExploreImage.builder()
                        .url(po.getUrl())
                        .width(po.getWidth())
                        .height(po.getHeight())
                        .mime(po.getMime())
                        .size(po.getSize())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public List<ExploreArticleReference> findArticleReferences(String articleId) {
        if (!StringUtils.hasText(articleId)) {
            return List.of();
        }
        return collectReferences(List.of(articleId)).getOrDefault(articleId, List.of());
    }

    @Override
    public Set<String> findReferencedArticleIds(Collection<String> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return Set.of();
        }
        List<String> ids = articleIds.stream()
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Set.of();
        }
        return new LinkedHashSet<>(collectReferences(ids).keySet());
    }

    /**
     * 按文章标识批量聚合四类引用（MKT-CMS-DSN-CR-011 §24.1.1）。
     * <p>
     * 引用明细接口与删除门禁共用本方法，保证两者口径完全一致；
     * 每个文章的引用按 sourceType → channelCode → pageVersion → sortNo → cardName → revisionNo 稳定排序。
     *
     * @param articleIds 文章标识集合
     * @return 文章标识 → 引用明细（仅包含存在引用的文章）
     */
    private Map<String, List<ExploreArticleReference>> collectReferences(Collection<String> articleIds) {
        Map<String, String> revisionToArticle = new LinkedHashMap<>();
        revisionMapper.selectList(new QueryWrapper<ExploreArticleRevisionPo>()
                        .select("revision_id", "article_id")
                        .in("article_id", articleIds)).stream()
                .forEach(po -> revisionToArticle.put(po.getRevisionId(), po.getArticleId()));
        List<String> revisionIds = List.copyOf(revisionToArticle.keySet());
        Map<String, List<ExploreArticleReference>> collected = new LinkedHashMap<>();
        collectPageReferences(articleIds, revisionIds, revisionToArticle, collected);
        if (!revisionIds.isEmpty()) {
            collectCardReferences(articleIds, revisionIds, revisionToArticle, collected);
        }
        collected.replaceAll((articleId, references) -> {
            List<ExploreArticleReference> sorted = new ArrayList<>(references);
            sorted.sort(ExploreArticleReference.stableOrder());
            return List.copyOf(sorted);
        });
        return collected;
    }

    private void collectPageReferences(Collection<String> articleIds, List<String> revisionIds,
                                       Map<String, String> revisionToArticle,
                                       Map<String, List<ExploreArticleReference>> collected) {
        QueryWrapper<ExplorePageItemPo> wrapper = new QueryWrapper<ExplorePageItemPo>()
                .select("item_id", "component_id", "item_type", "ref_id", "sort_no",
                        "target_type", "target_ref_id", "target_revision_id");
        wrapper.and(outer -> {
            outer.and(direct -> direct.eq("item_type", ExploreItemType.ARTICLE.name())
                    .in("ref_id", articleIds));
            if (revisionIds.isEmpty()) {
                outer.or(target -> target.eq("target_type", ExploreTargetType.ARTICLE.name())
                        .in("target_ref_id", articleIds));
            } else {
                outer.or(target -> target.eq("target_type", ExploreTargetType.ARTICLE.name())
                        .and(inner -> inner.in("target_ref_id", articleIds)
                                .or().in("target_revision_id", revisionIds)));
            }
        });
        List<ExplorePageItemPo> items = pageItemMapper.selectList(wrapper);
        if (items.isEmpty()) {
            return;
        }
        Map<String, ExplorePageComponentPo> components = loadComponents(items.stream()
                .map(ExplorePageItemPo::getComponentId)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet()));
        Map<String, ExplorePagePo> pages = loadPages(components.values().stream()
                .map(ExplorePageComponentPo::getPageId)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet()));
        Set<String> channelCodes = pages.values().stream()
                .map(ExplorePagePo::getChannelCode)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());
        Map<String, String> currentReleases = loadCurrentReleases(channelCodes);
        Map<String, String> channelNames = loadChannelNames(channelCodes);
        for (ExplorePageItemPo item : items) {
            ExplorePageComponentPo component = components.get(item.getComponentId());
            ExplorePagePo page = component == null ? null : pages.get(component.getPageId());
            ExploreArticleReference.ExploreArticleReferenceBuilder builder = ExploreArticleReference.builder()
                    .componentId(item.getComponentId())
                    .componentType(component == null ? null : component.getComponentType())
                    .itemId(item.getItemId())
                    .sortNo(item.getSortNo())
                    .pageId(page == null ? null : page.getPageId())
                    .pageVersion(page == null ? null : page.getPageVersion())
                    .pageStatus(page == null ? null : page.getStatus())
                    .draft(page != null && page.getPageVersion() != null && page.getPageVersion() == 0)
                    .channelCode(page == null ? null : page.getChannelCode())
                    .channelName(page == null ? null : channelNames.get(page.getChannelCode()))
                    .current(page != null && page.getPageId() != null
                            && page.getPageId().equals(currentReleases.get(page.getChannelCode())));
            String directArticleId = ExploreItemType.ARTICLE.name().equals(item.getItemType())
                    && articleIds.contains(item.getRefId()) ? item.getRefId() : null;
            String targetArticleId = ExploreTargetType.ARTICLE.name().equals(item.getTargetType())
                    ? resolveTargetArticleId(item.getTargetRefId(), item.getTargetRevisionId(),
                    articleIds, revisionToArticle) : null;
            if (directArticleId != null) {
                collected.computeIfAbsent(directArticleId, key -> new ArrayList<>())
                        .add(builder.sourceType(ExploreArticleReferenceSourceType.PAGE_ITEM).build());
            }
            if (targetArticleId != null) {
                collected.computeIfAbsent(targetArticleId, key -> new ArrayList<>())
                        .add(builder.sourceType(ExploreArticleReferenceSourceType.PAGE_TARGET)
                                .targetType(ExploreTargetType.ARTICLE).build());
            }
        }
    }

    private void collectCardReferences(Collection<String> articleIds, List<String> revisionIds,
                                       Map<String, String> revisionToArticle,
                                       Map<String, List<ExploreArticleReference>> collected) {
        List<ExploreCardItemPo> cardItems = cardItemMapper.selectList(new QueryWrapper<ExploreCardItemPo>()
                .select("card_revision_id", "article_revision_id", "sort_no")
                .in("article_revision_id", revisionIds));
        List<ExploreCardRevisionPo> targetRevisions = cardRevisionMapper.selectList(
                new QueryWrapper<ExploreCardRevisionPo>()
                        .select("revision_id", "card_id", "revision_no", "name",
                                "target_ref_id", "target_revision_id")
                        .eq("target_type", ExploreTargetType.ARTICLE.name())
                        .and(inner -> inner.in("target_ref_id", articleIds)
                                .or().in("target_revision_id", revisionIds)));
        if (cardItems.isEmpty() && targetRevisions.isEmpty()) {
            return;
        }
        Set<String> cardRevisionIds = new LinkedHashSet<>();
        cardItems.forEach(item -> cardRevisionIds.add(item.getCardRevisionId()));
        targetRevisions.forEach(revision -> cardRevisionIds.add(revision.getRevisionId()));
        cardRevisionIds.removeIf(id -> !StringUtils.hasText(id));
        Map<String, ExploreCardRevisionPo> revisions = cardRevisionIds.isEmpty() ? Map.of()
                : cardRevisionMapper.selectList(new QueryWrapper<ExploreCardRevisionPo>()
                                .select("revision_id", "card_id", "revision_no", "name")
                                .in("revision_id", cardRevisionIds)).stream()
                        .collect(Collectors.toMap(ExploreCardRevisionPo::getRevisionId, po -> po, (a, b) -> a));
        Map<String, ExploreCardPo> cards = loadCards(revisions.values().stream()
                .map(ExploreCardRevisionPo::getCardId)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet()));
        for (ExploreCardItemPo item : cardItems) {
            String articleId = revisionToArticle.get(item.getArticleRevisionId());
            if (articleId == null) {
                continue;
            }
            collected.computeIfAbsent(articleId, key -> new ArrayList<>())
                    .add(cardReference(ExploreArticleReferenceSourceType.CARD_ITEM, item.getCardRevisionId(),
                            item.getSortNo(), null, revisions, cards));
        }
        for (ExploreCardRevisionPo targetRevision : targetRevisions) {
            String articleId = resolveTargetArticleId(targetRevision.getTargetRefId(),
                    targetRevision.getTargetRevisionId(), articleIds, revisionToArticle);
            if (articleId == null) {
                continue;
            }
            collected.computeIfAbsent(articleId, key -> new ArrayList<>())
                    .add(cardReference(ExploreArticleReferenceSourceType.CARD_TARGET,
                            targetRevision.getRevisionId(), null, ExploreTargetType.ARTICLE, revisions, cards));
        }
    }

    private ExploreArticleReference cardReference(ExploreArticleReferenceSourceType sourceType, String cardRevisionId,
                                                 Integer sortNo, ExploreTargetType targetType,
                                                 Map<String, ExploreCardRevisionPo> revisions,
                                                 Map<String, ExploreCardPo> cards) {
        ExploreCardRevisionPo revision = revisions.get(cardRevisionId);
        String cardId = revision == null ? null : revision.getCardId();
        ExploreCardPo card = cardId == null ? null : cards.get(cardId);
        return ExploreArticleReference.builder()
                .sourceType(sourceType)
                .cardId(cardId)
                .cardName(revision == null ? null : revision.getName())
                .cardRevisionId(cardRevisionId)
                .revisionNo(revision == null ? null : revision.getRevisionNo())
                .cardCurrent(card != null && cardRevisionId != null
                        && cardRevisionId.equals(card.getCurrentRevisionId()))
                .sortNo(sortNo)
                .targetType(targetType)
                .build();
    }

    private Map<String, ExplorePageComponentPo> loadComponents(Set<String> componentIds) {
        if (componentIds.isEmpty()) {
            return Map.of();
        }
        return pageComponentMapper.selectList(new QueryWrapper<ExplorePageComponentPo>()
                        .select("component_id", "page_id", "component_type", "sort_no")
                        .in("component_id", componentIds)).stream()
                .collect(Collectors.toMap(ExplorePageComponentPo::getComponentId, po -> po, (a, b) -> a));
    }

    private Map<String, ExplorePagePo> loadPages(Set<String> pageIds) {
        if (pageIds.isEmpty()) {
            return Map.of();
        }
        return pageMapper.selectList(new QueryWrapper<ExplorePagePo>()
                        .select("page_id", "channel_code", "page_version", "status")
                        .in("page_id", pageIds)).stream()
                .collect(Collectors.toMap(ExplorePagePo::getPageId, po -> po, (a, b) -> a));
    }

    private Map<String, String> loadCurrentReleases(Set<String> channelCodes) {
        if (channelCodes.isEmpty()) {
            return Map.of();
        }
        Map<String, String> currentReleases = new LinkedHashMap<>();
        for (ExplorePageCurrentPo pointer : pageCurrentMapper.selectAll()) {
            if (channelCodes.contains(pointer.getChannelCode())) {
                currentReleases.put(pointer.getChannelCode(), pointer.getReleaseId());
            }
        }
        return currentReleases;
    }

    private Map<String, String> loadChannelNames(Set<String> channelCodes) {
        if (channelCodes.isEmpty()) {
            return Map.of();
        }
        List<ExploreChannelPo> roots = channelMapper.selectList(new QueryWrapper<ExploreChannelPo>()
                .select("channel_code", "name", "current_revision_id")
                .in("channel_code", channelCodes));
        Set<String> revisionIds = roots.stream()
                .map(ExploreChannelPo::getCurrentRevisionId)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());
        Map<String, String> revisionNames = revisionIds.isEmpty() ? Map.of()
                : channelRevisionMapper.selectList(new QueryWrapper<ExploreChannelRevisionPo>()
                                .select("revision_id", "name")
                                .in("revision_id", revisionIds)).stream()
                        .collect(Collectors.toMap(ExploreChannelRevisionPo::getRevisionId,
                                ExploreChannelRevisionPo::getName, (a, b) -> a));
        Map<String, String> names = new LinkedHashMap<>();
        for (ExploreChannelPo root : roots) {
            String name = revisionNames.get(root.getCurrentRevisionId());
            names.put(root.getChannelCode(), name == null ? root.getName() : name);
        }
        return names;
    }

    private Map<String, ExploreCardPo> loadCards(Set<String> cardIds) {
        if (cardIds.isEmpty()) {
            return Map.of();
        }
        return cardMapper.selectList(new QueryWrapper<ExploreCardPo>()
                        .select("card_id", "current_revision_id")
                        .in("card_id", cardIds)).stream()
                .collect(Collectors.toMap(ExploreCardPo::getCardId, po -> po, (a, b) -> a));
    }

    private String resolveTargetArticleId(String targetRefId, String targetRevisionId,
                                          Collection<String> articleIds,
                                          Map<String, String> revisionToArticle) {
        if (StringUtils.hasText(targetRefId) && articleIds.contains(targetRefId)) {
            return targetRefId;
        }
        if (StringUtils.hasText(targetRevisionId)) {
            String articleId = revisionToArticle.get(targetRevisionId);
            if (articleId != null && articleIds.contains(articleId)) {
                return articleId;
            }
        }
        return null;
    }

    @Override
    public void deleteRevisionImages(String articleId) {
        List<String> revisionIds = revisionIds(articleId);
        if (revisionIds.isEmpty()) {
            return;
        }
        imageMapper.delete(new QueryWrapper<ExploreArticleImagePo>()
                .in("article_revision_id", revisionIds));
    }

    @Override
    public void deleteRevisions(String articleId) {
        revisionMapper.delete(new QueryWrapper<ExploreArticleRevisionPo>()
                .eq("article_id", articleId));
    }

    @Override
    public int deleteByArticleId(String articleId, int expectedLockVersion) {
        return articleMapper.delete(new QueryWrapper<ExploreArticlePo>()
                .eq("article_id", articleId)
                .eq("lock_version", expectedLockVersion));
    }

    private List<String> revisionIds(String articleId) {
        return revisionMapper.selectList(new QueryWrapper<ExploreArticleRevisionPo>()
                        .select("revision_id")
                        .eq("article_id", articleId)).stream()
                .map(ExploreArticleRevisionPo::getRevisionId)
                .collect(Collectors.toList());
    }
}
