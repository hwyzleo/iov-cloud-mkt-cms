package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.repository;

import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExplorePageList;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreContentSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreCardRepository;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter.ExploreConverter;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreCardImageMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreCardItemMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreCardMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper.ExploreCardRevisionMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreCardImagePo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreCardItemPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreCardPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ExploreCardRevisionPo;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 探索页卡片仓储实现。
 *
 * @author hwyz_leo
 */
@Repository
@RequiredArgsConstructor
public class ExploreCardRepositoryImpl implements ExploreCardRepository {

    private final ExploreCardMapper cardMapper;
    private final ExploreCardRevisionMapper cardRevisionMapper;
    private final ExploreCardItemMapper cardItemMapper;
    private final ExploreCardImageMapper cardImageMapper;

    @Override
    public void insert(ExploreCard card) {
        cardMapper.insert(ExploreConverter.fromDomain(card));
    }

    @Override
    public int update(ExploreCard card, int expectedLockVersion) {
        UpdateWrapper<ExploreCardPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("card_id", card.getCardId())
                .eq("lock_version", expectedLockVersion)
                .set("status", card.getStatus() == null ? null : card.getStatus().name())
                .set("current_revision_id", card.getCurrentRevisionId())
                .set("lock_version", card.getLockVersion())
                .set("modify_by", card.getModifyBy())
                .set("modify_time", card.getModifyTime());
        return cardMapper.update(null, wrapper);
    }

    @Override
    public Optional<ExploreCard> findByCardId(String cardId) {
        return Optional.ofNullable(cardMapper.selectOne(new QueryWrapper<ExploreCardPo>()
                        .eq("card_id", cardId)))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public Optional<ExploreCard> findByCardIdForUpdate(String cardId) {
        return Optional.ofNullable(cardMapper.selectOne(new QueryWrapper<ExploreCardPo>()
                        .eq("card_id", cardId)
                        .last("FOR UPDATE")))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public List<ExploreCard> search(ExploreContentSearchCriteria criteria) {
        QueryWrapper<ExploreCardPo> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(criteria.getStatus())) {
            wrapper.eq("status", criteria.getStatus().trim());
        }
        if (StringUtils.hasText(criteria.getKeyword())) {
            wrapper.apply("EXISTS (SELECT 1 FROM cms_explore_card_revision r"
                            + " WHERE r.card_id = cms_explore_card.card_id"
                            + " AND r.name LIKE CONCAT('%', {0}, '%'))", criteria.getKeyword().trim());
        }
        wrapper.orderByDesc("create_time");
        return ExplorePageList.map(cardMapper.selectList(wrapper), ExploreConverter::toDomain);
    }

    @Override
    public void insertRevision(ExploreCardRevision revision) {
        cardRevisionMapper.insert(ExploreConverter.fromDomain(revision));
    }

    @Override
    public int updateDraftRevision(ExploreCardRevision revision) {
        ExploreCardRevisionPo po = ExploreConverter.fromDomain(revision);
        UpdateWrapper<ExploreCardRevisionPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("revision_id", revision.getRevisionId())
                .eq("status", ExploreRevisionStatus.DRAFT.name())
                .set("name", po.getName())
                .set("summary", po.getSummary())
                .set("cover_url", po.getCoverUrl())
                .set("cover_width", po.getCoverWidth())
                .set("cover_height", po.getCoverHeight())
                .set("cover_mime", po.getCoverMime())
                .set("cover_size", po.getCoverSize())
                .set("target_type", po.getTargetType())
                .set("target_ref_id", po.getTargetRefId())
                .set("target_revision_id", po.getTargetRevisionId())
                .set("target_url", po.getTargetUrl())
                .set("target_route_code", po.getTargetRouteCode())
                .set("target_params", po.getTargetParams())
                .set("content_hash", po.getContentHash())
                .set("modify_by", po.getModifyBy())
                .set("modify_time", po.getModifyTime());
        return cardRevisionMapper.update(null, wrapper);
    }

    @Override
    public int publishRevision(ExploreCardRevision revision) {
        UpdateWrapper<ExploreCardRevisionPo> wrapper = new UpdateWrapper<>();
        wrapper.eq("revision_id", revision.getRevisionId())
                .eq("status", ExploreRevisionStatus.DRAFT.name())
                .set("status", ExploreRevisionStatus.PUBLISHED.name())
                .set("published_at", revision.getPublishedAt())
                .set("modify_by", revision.getModifyBy())
                .set("modify_time", revision.getModifyTime());
        return cardRevisionMapper.update(null, wrapper);
    }

    @Override
    public Optional<ExploreCardRevision> findRevision(String revisionId) {
        return Optional.ofNullable(cardRevisionMapper.selectOne(new QueryWrapper<ExploreCardRevisionPo>()
                        .eq("revision_id", revisionId)))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public Optional<ExploreCardRevision> findLatestDraft(String cardId) {
        return Optional.ofNullable(cardRevisionMapper.selectOne(new QueryWrapper<ExploreCardRevisionPo>()
                        .eq("card_id", cardId)
                        .eq("status", ExploreRevisionStatus.DRAFT.name())
                        .orderByDesc("revision_no")
                        .last("LIMIT 1")))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public Optional<ExploreCardRevision> findLatestRevision(String cardId) {
        return Optional.ofNullable(cardRevisionMapper.selectOne(new QueryWrapper<ExploreCardRevisionPo>()
                        .eq("card_id", cardId)
                        .orderByDesc("revision_no")
                        .last("LIMIT 1")))
                .map(ExploreConverter::toDomain);
    }

    @Override
    public void replaceItems(String cardRevisionId, List<ExploreCardItem> items) {
        cardItemMapper.delete(new QueryWrapper<ExploreCardItemPo>().eq("card_revision_id", cardRevisionId));
        if (items == null) {
            return;
        }
        for (ExploreCardItem item : items) {
            cardItemMapper.insert(ExploreConverter.fromDomain(item));
        }
    }

    @Override
    public List<ExploreCardItem> listItems(String cardRevisionId) {
        return cardItemMapper.selectList(new QueryWrapper<ExploreCardItemPo>()
                        .eq("card_revision_id", cardRevisionId)
                        .orderByAsc("sort_no")).stream()
                .map(ExploreConverter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ExploreCardItem> listItemsAfter(String cardRevisionId, Integer lastSortNo, int limit) {
        QueryWrapper<ExploreCardItemPo> wrapper = new QueryWrapper<>();
        wrapper.eq("card_revision_id", cardRevisionId);
        if (lastSortNo != null) {
            wrapper.gt("sort_no", lastSortNo);
        }
        wrapper.orderByAsc("sort_no").last("LIMIT " + limit);
        return cardItemMapper.selectList(wrapper).stream()
                .map(ExploreConverter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ExploreCard> findByIds(java.util.Collection<String> cardIds) {
        if (cardIds == null || cardIds.isEmpty()) {
            return List.of();
        }
        return cardMapper.selectList(new QueryWrapper<ExploreCardPo>()
                        .in("card_id", cardIds)).stream()
                .map(ExploreConverter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void replaceRevisionImages(String cardRevisionId, List<ExploreImage> images) {
        cardImageMapper.delete(new QueryWrapper<ExploreCardImagePo>()
                .eq("card_revision_id", cardRevisionId));
        if (images == null || images.isEmpty()) {
            return;
        }
        int sortNo = 10;
        for (ExploreImage image : images) {
            ExploreCardImagePo po = new ExploreCardImagePo();
            po.setCardRevisionId(cardRevisionId);
            po.setSortNo(sortNo);
            po.setUrl(image.getUrl());
            po.setWidth(image.getWidth());
            po.setHeight(image.getHeight());
            po.setMime(image.getMime());
            po.setSize(image.getSize());
            po.setShowInDetail(image.detailVisible());
            cardImageMapper.insert(po);
            sortNo += 10;
        }
    }

    @Override
    public List<ExploreImage> findRevisionImages(String cardRevisionId) {
        return cardImageMapper.selectList(new QueryWrapper<ExploreCardImagePo>()
                        .eq("card_revision_id", cardRevisionId)
                        .orderByAsc("sort_no")).stream()
                .map(ExploreCardRepositoryImpl::image)
                .collect(Collectors.toList());
    }

    @Override
    public Map<String, List<ExploreImage>> findRevisionImagesByIds(Collection<String> cardRevisionIds) {
        if (cardRevisionIds == null || cardRevisionIds.isEmpty()) {
            return Map.of();
        }
        Map<String, List<ExploreImage>> result = new LinkedHashMap<>();
        for (ExploreCardImagePo po : cardImageMapper.selectList(new QueryWrapper<ExploreCardImagePo>()
                .in("card_revision_id", cardRevisionIds)
                .orderByAsc("card_revision_id", "sort_no"))) {
            result.computeIfAbsent(po.getCardRevisionId(), key -> new java.util.ArrayList<>())
                    .add(image(po));
        }
        return result;
    }

    private static ExploreImage image(ExploreCardImagePo po) {
        return ExploreImage.builder()
                .url(po.getUrl())
                .width(po.getWidth())
                .height(po.getHeight())
                .mime(po.getMime())
                .size(po.getSize())
                .showInDetail(po.getShowInDetail() == null || po.getShowInDetail())
                .build();
    }
}
