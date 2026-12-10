package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExploreContentPublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ExploreCardCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ExploreCardView;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExploreGuard;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExploreIdGenerator;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExploreJson;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ExplorePageList;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.HexSha256;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.TraceContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreContentSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreCardRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreDisplaySnapshot;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreMediaValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 探索页卡片应用服务（不可变卡片修订、有序文章条目、目标校验与发布/下线）。
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExploreCardAppService {

    /**
     * 卡片图集上限（与文章图集一致）
     */
    private static final int MAX_CARD_IMAGES = 9;

    private final ExploreCardRepository cardRepository;
    private final ExploreArticleRepository articleRepository;
    private final ExploreOperationRepository operationRepository;
    private final ExploreMediaValidator mediaValidator;
    private final ExploreTargetAppService targetAppService;
    private final Clock clock;

    public List<ExploreCardView> search(ExploreContentSearchCriteria criteria) {
        List<ExploreCard> cards = cardRepository.search(criteria);
        Map<String, ExploreCardRevision> revisionsByCard = new LinkedHashMap<>();
        List<String> revisionIds = new ArrayList<>();
        for (ExploreCard card : cards) {
            ExploreCardRevision revision = latestRevision(card);
            if (revision == null) {
                continue;
            }
            revisionsByCard.put(card.getCardId(), revision);
            revisionIds.add(revision.getRevisionId());
        }
        Map<String, List<ExploreImage>> images = cardRepository.findRevisionImagesByIds(revisionIds);
        return ExplorePageList.map(cards, card -> buildView(card, revisionsByCard.get(card.getCardId()), images));
    }

    public ExploreCardView get(String cardId) {
        ExploreCard card = cardRepository.findByCardId(cardId)
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                        "卡片不存在: " + cardId));
        ExploreCardRevision revision = latestRevision(card);
        if (revision == null) {
            return new ExploreCardView(card, null, List.of());
        }
        return new ExploreCardView(card,
                withImages(revision, cardRepository.findRevisionImages(revision.getRevisionId())),
                cardRepository.listItems(revision.getRevisionId()));
    }

    private ExploreCardView buildView(ExploreCard card, ExploreCardRevision revision,
                                       Map<String, List<ExploreImage>> images) {
        if (revision == null) {
            return new ExploreCardView(card, null, List.of());
        }
        return new ExploreCardView(card,
                withImages(revision, images == null ? null : images.get(revision.getRevisionId())),
                cardRepository.listItems(revision.getRevisionId()));
    }

    /**
     * 新建卡片（根实体 + 草稿修订 + 有序文章条目）
     *
     * @param cmd 新建命令
     * @return 卡片管理视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ExploreCardView create(ExploreCardCmd cmd) {
        String operator = ExploreGuard.requireOperator(cmd.getOperator());
        Instant now = Instant.now(clock);
        String cardId = ExploreIdGenerator.cardId();
        ExploreCard card = ExploreCard.create(cardId, operator, now);
        ExploreCardRevision revision = buildRevision(cardId, 1, cmd, operator, now);
        cardRepository.insert(card);
        cardRepository.insertRevision(revision);
        cardRepository.replaceRevisionImages(revision.getRevisionId(), revision.getImages());
        cardRepository.replaceItems(revision.getRevisionId(),
                buildItems(revision.getRevisionId(), cmd.getArticleRevisionIds(), operator, now));
        audit(ExploreAction.CREATE, cardId, operator, now, null);
        log.info("探索页卡片创建成功: cardId={}, operator={}", cardId, operator);
        return get(cardId);
    }

    /**
     * 修改卡片：草稿修订原地更新，否则创建新草稿修订
     *
     * @param cmd 修改命令
     * @return 卡片管理视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ExploreCardView update(ExploreCardCmd cmd) {
        String operator = ExploreGuard.requireOperator(cmd.getOperator());
        int expectedLockVersion = ExploreGuard.requireLockVersion(cmd.getLockVersion());
        String cardId = ExploreGuard.requireText(cmd.getCardId(), "卡片标识", 64);
        ExploreCard card = cardRepository.findByCardIdForUpdate(cardId)
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                        "卡片不存在: " + cardId));
        if (card.getLockVersion() != expectedLockVersion) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_VERSION_CONFLICT,
                    "卡片已被修改，请基于最新乐观锁版本重试");
        }
        Instant now = Instant.now(clock);
        ExploreCardRevision draft = cardRepository.findLatestDraft(cardId).orElse(null);
        ExploreCardRevision revision;
        if (draft != null) {
            revision = buildRevision(cardId, draft.getRevisionNo(), cmd, operator, now)
                    .toBuilder()
                    .revisionId(draft.getRevisionId())
                    .createBy(draft.getCreateBy())
                    .createTime(draft.getCreateTime())
                    .build();
            if (cardRepository.updateDraftRevision(revision) == 0) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_VERSION_CONFLICT,
                        "卡片草稿修订已被并发修改，请重试");
            }
            cardRepository.replaceRevisionImages(revision.getRevisionId(), revision.getImages());
        } else {
            int nextRevisionNo = cardRepository.findLatestRevision(cardId)
                    .map(latest -> latest.getRevisionNo() + 1)
                    .orElse(1);
            revision = buildRevision(cardId, nextRevisionNo, cmd, operator, now);
            cardRepository.insertRevision(revision);
            cardRepository.replaceRevisionImages(revision.getRevisionId(), revision.getImages());
        }
        cardRepository.replaceItems(revision.getRevisionId(),
                buildItems(revision.getRevisionId(), cmd.getArticleRevisionIds(), operator, now));
        ExploreCard updated = card.touched(operator, now);
        if (cardRepository.update(updated, expectedLockVersion) == 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_VERSION_CONFLICT, "卡片已被并发修改，请重试");
        }
        audit(ExploreAction.UPDATE, cardId, operator, now, "revisionNo=" + revision.getRevisionNo());
        log.info("探索页卡片修改成功: cardId={}, revisionNo={}, operator={}",
                cardId, revision.getRevisionNo(), operator);
        return get(cardId);
    }

    /**
     * 发布指定草稿修订（默认最新草稿）
     *
     * @param cmd 发布命令
     * @return 卡片管理视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ExploreCardView publish(ExploreContentPublishCmd cmd) {
        String operator = ExploreGuard.requireOperator(cmd.getOperator());
        String cardId = ExploreGuard.requireText(cmd.getObjectId(), "卡片标识", 64);
        ExploreCard card = cardRepository.findByCardIdForUpdate(cardId)
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                        "卡片不存在: " + cardId));
        ExploreCardRevision revision = StringUtils.hasText(cmd.getRevisionId())
                ? cardRepository.findRevision(cmd.getRevisionId().trim()).orElse(null)
                : cardRepository.findLatestDraft(cardId).orElse(null);
        if (revision == null || !cardId.equals(revision.getCardId())) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND, "待发布卡片修订不存在");
        }
        if (revision.getStatus() == ExploreRevisionStatus.PUBLISHED) {
            if (!revision.getRevisionId().equals(card.getCurrentRevisionId())) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_VERSION_CONFLICT,
                        "已发布修订不可重复发布，请创建新草稿修订");
            }
            if (card.getStatus() != ExploreContentStatus.OFFLINE) {
                return get(cardId);
            }
            return restoreOnline(card, revision, operator);
        }
        validateCardContentForPublish(revision);
        validateItemsForPublish(revision.getRevisionId());
        Instant now = Instant.now(clock);
        ExploreCardRevision published = revision.published(operator, now);
        if (cardRepository.publishRevision(published) == 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_VERSION_CONFLICT, "修订状态已变化，发布失败");
        }
        ExploreCard updated = card.published(revision.getRevisionId(), operator, now);
        if (cardRepository.update(updated, card.getLockVersion()) == 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_VERSION_CONFLICT,
                    "卡片已被并发修改，发布失败");
        }
        audit(ExploreAction.PUBLISH, cardId, operator, now, "revisionId=" + revision.getRevisionId());
        log.info("探索页卡片发布成功: cardId={}, revisionId={}", cardId, revision.getRevisionId());
        return get(cardId);
    }

    /**
     * 恢复上线：已下线卡片的当前发布修订直接上线（不新建修订、不改写历史）
     *
     * @param card     卡片根实体
     * @param revision 当前已发布修订
     * @param operator 操作人
     * @return 卡片管理视图
     */
    private ExploreCardView restoreOnline(ExploreCard card, ExploreCardRevision revision, String operator) {
        Instant now = Instant.now(clock);
        ExploreCard restored = card.published(revision.getRevisionId(), operator, now);
        if (cardRepository.update(restored, card.getLockVersion()) == 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_VERSION_CONFLICT,
                    "卡片已被并发修改，上线失败");
        }
        audit(ExploreAction.PUBLISH, card.getCardId(), operator, now,
                "revisionId=" + revision.getRevisionId() + ",restore=true");
        log.info("探索页卡片恢复上线成功: cardId={}, revisionId={}", card.getCardId(), revision.getRevisionId());
        return get(card.getCardId());
    }

    /**
     * 立即下线卡片
     *
     * @param cmd 下线命令
     * @return 卡片管理视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ExploreCardView offline(ExploreContentPublishCmd cmd) {
        String operator = ExploreGuard.requireOperator(cmd.getOperator());
        String cardId = ExploreGuard.requireText(cmd.getObjectId(), "卡片标识", 64);
        ExploreCard card = cardRepository.findByCardIdForUpdate(cardId)
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                        "卡片不存在: " + cardId));
        if (card.getStatus() == ExploreContentStatus.OFFLINE) {
            return get(cardId);
        }
        Instant now = Instant.now(clock);
        ExploreCard updated = card.offline(operator, now);
        if (cardRepository.update(updated, card.getLockVersion()) == 0) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_VERSION_CONFLICT, "卡片已被并发修改，下线失败");
        }
        audit(ExploreAction.OFFLINE, cardId, operator, now, null);
        log.info("探索页卡片下线成功: cardId={}", cardId);
        return get(cardId);
    }

    private ExploreCardRevision latestRevision(ExploreCard card) {
        return cardRepository.findLatestDraft(card.getCardId())
                .or(() -> card.getCurrentRevisionId() == null
                        ? cardRepository.findLatestRevision(card.getCardId())
                        : cardRepository.findRevision(card.getCurrentRevisionId()))
                .orElse(null);
    }

    private ExploreCardRevision buildRevision(String cardId, int revisionNo, ExploreCardCmd cmd,
                                               String operator, Instant now) {
        String name = ExploreGuard.requireText(cmd.getName(), "卡片名称", 128);
        String summary = ExploreGuard.optionalText(cmd.getSummary(), "卡片摘要", 1024);
        List<ExploreImage> images = normalizeImages(cmd);
        ExploreImage cover = images.isEmpty() ? null : images.get(0);
        ExploreTarget target = targetAppService.normalizeCardTarget(cardId, cmd.getTarget());
        List<String> articleRevisionIds = normalizeRevisionIds(cmd.getArticleRevisionIds());
        requireArticlesAllowed(target, articleRevisionIds);
        return ExploreCardRevision.builder()
                .revisionId(ExploreIdGenerator.cardRevisionId())
                .cardId(cardId)
                .revisionNo(revisionNo)
                .status(ExploreRevisionStatus.DRAFT)
                .name(name)
                .summary(summary)
                .cover(cover)
                .images(images)
                .target(target)
                .contentHash(contentHash(name, summary, images, target, articleRevisionIds))
                .createBy(operator)
                .createTime(now)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
    }

    private List<ExploreCardItem> buildItems(String cardRevisionId, List<String> articleRevisionIds,
                                              String operator, Instant now) {
        List<String> revisionIds = normalizeRevisionIds(articleRevisionIds);
        List<ExploreCardItem> items = new ArrayList<>();
        int sortNo = 10;
        for (String revisionId : revisionIds) {
            ExploreArticleRevision revision = articleRepository.findRevision(revisionId)
                    .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                            "卡片条目文章修订不存在: " + revisionId));
            if (revision.getStatus() != ExploreRevisionStatus.PUBLISHED) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                        "卡片条目必须引用已发布文章修订: " + revisionId);
            }
            ExploreArticle article = articleRepository.findByArticleId(revision.getArticleId())
                    .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                            "卡片条目文章不存在: " + revision.getArticleId()));
            if (article.getStatus() != ExploreContentStatus.PUBLISHED) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                        "卡片条目引用的文章已下线: " + revision.getArticleId());
            }
            Map<String, Object> snapshot = ExploreDisplaySnapshot.article(
                    article.getArticleId(), revision.getRevisionId(), article.getSourceType().name(),
                    revision.getTitle(), revision.getSummary(),
                    articleRepository.findRevisionImages(revision.getRevisionId()),
                    revision.getAuthorName(), revision.getAuthorAvatarUrl(),
                    revision.getDisplayAt() == null ? null : DateTimeFormatter.ISO_INSTANT.format(revision.getDisplayAt()));
            items.add(ExploreCardItem.builder()
                    .cardRevisionId(cardRevisionId)
                    .articleRevisionId(revisionId)
                    .sortNo(sortNo)
                    .displaySnapshot(snapshot)
                    .createBy(operator)
                    .createTime(now)
                    .modifyBy(operator)
                    .modifyTime(now)
                    .build());
            sortNo += 10;
        }
        return items;
    }

    private void validateItemsForPublish(String cardRevisionId) {
        for (ExploreCardItem item : cardRepository.listItems(cardRevisionId)) {
            ExploreArticleRevision revision = articleRepository.findRevision(item.getArticleRevisionId())
                    .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                            "卡片条目文章修订不存在: " + item.getArticleRevisionId()));
            if (revision.getStatus() != ExploreRevisionStatus.PUBLISHED) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                        "卡片条目引用的文章修订未发布: " + item.getArticleRevisionId());
            }
            ExploreArticle article = articleRepository.findByArticleId(revision.getArticleId())
                    .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                            "卡片条目文章不存在: " + revision.getArticleId()));
            if (article.getStatus() != ExploreContentStatus.PUBLISHED) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                        "卡片条目引用的文章已下线，无法发布卡片: " + revision.getArticleId());
            }
        }
    }

    private List<String> normalizeRevisionIds(List<String> articleRevisionIds) {
        if (articleRevisionIds == null || articleRevisionIds.isEmpty()) {
            return List.of();
        }
        List<String> ids = new ArrayList<>();
        for (String id : articleRevisionIds) {
            if (!StringUtils.hasText(id)) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                        "卡片条目文章修订标识不能为空");
            }
            if (ids.contains(id.trim())) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                        "卡片条目不允许重复引用同一文章修订: " + id);
            }
            ids.add(id.trim());
        }
        return ids;
    }

    private String contentHash(String name, String summary, List<ExploreImage> images, ExploreTarget target,
                               List<String> articleRevisionIds) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", name);
        payload.put("summary", summary);
        payload.put("images", imageHashPayload(images));
        payload.put("target", target == null ? null : target.toView());
        payload.put("articleRevisionIds", articleRevisionIds);
        return HexSha256.ofUtf8(ExploreJson.write(payload));
    }

    private List<Map<String, Object>> imageHashPayload(List<ExploreImage> images) {
        List<Map<String, Object>> payload = new ArrayList<>();
        for (ExploreImage image : images) {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("url", image.getUrl());
            view.put("width", image.getWidth());
            view.put("height", image.getHeight());
            view.put("mime", image.getMime());
            view.put("size", image.getSize());
            view.put("showInDetail", image.detailVisible());
            payload.add(view);
        }
        return payload;
    }

    /**
     * 规范化卡片图集（MKT-CMS-DSN-CR-006 §19.1）
     * <p>
     * images 缺省时兼容旧的单封面字段；images 非空时忽略独立 cover。
     *
     * @param cmd 新建/修改命令
     * @return 有序图集
     */
    private List<ExploreImage> normalizeImages(ExploreCardCmd cmd) {
        List<ExploreImage> images = cmd.getImages() == null ? List.of() : cmd.getImages();
        if (images.isEmpty() && cmd.getCover() != null) {
            images = List.of(cmd.getCover());
        }
        if (images.size() > MAX_CARD_IMAGES) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "卡片图片最多 " + MAX_CARD_IMAGES + " 张");
        }
        for (int index = 0; index < images.size(); index++) {
            ExploreImage image = images.get(index);
            if (image == null) {
                throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                        "第 " + (index + 1) + " 张图片不能为空");
            }
            mediaValidator.validateRequiredImage(image, "第 " + (index + 1) + " 张图片");
        }
        List<ExploreImage> normalized = new ArrayList<>();
        for (ExploreImage image : images) {
            normalized.add(image.toBuilder().showInDetail(image.detailVisible()).build());
        }
        return List.copyOf(normalized);
    }

    /**
     * 校验非卡片详情模式不得关联文章列表（MKT-CMS-DSN-CR-006 §19.1）
     *
     * @param target             已规范化目标（null 表示卡片详情模式）
     * @param articleRevisionIds 文章修订集合
     */
    private void requireArticlesAllowed(ExploreTarget target, List<String> articleRevisionIds) {
        if (target != null && articleRevisionIds != null && !articleRevisionIds.isEmpty()) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "非卡片详情模式的卡片不允许关联文章列表");
        }
    }

    /**
     * 发布前复校已持久化修订的目标、图集与文章互斥关系
     *
     * @param revision 待发布修订
     */
    private void validateCardContentForPublish(ExploreCardRevision revision) {
        ExploreTarget target = targetAppService.normalizeCardTarget(revision.getCardId(), revision.getTarget());
        List<String> articleRevisionIds = cardRepository.listItems(revision.getRevisionId()).stream()
                .map(ExploreCardItem::getArticleRevisionId)
                .toList();
        requireArticlesAllowed(target, articleRevisionIds);
        List<ExploreImage> images = cardRepository.findRevisionImages(revision.getRevisionId());
        if (images.size() > MAX_CARD_IMAGES) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "卡片图片最多 " + MAX_CARD_IMAGES + " 张");
        }
        for (int index = 0; index < images.size(); index++) {
            mediaValidator.validateRequiredImage(images.get(index), "第 " + (index + 1) + " 张图片");
        }
    }

    private ExploreCardRevision withImages(ExploreCardRevision revision, List<ExploreImage> images) {
        if (revision == null) {
            return null;
        }
        List<ExploreImage> safeImages = images == null ? List.of() : images;
        if (safeImages.isEmpty() && revision.getCover() != null) {
            safeImages = List.of(revision.getCover());
        }
        return revision.toBuilder()
                .cover(safeImages.isEmpty() ? null : safeImages.get(0))
                .images(safeImages)
                .build();
    }

    private void audit(ExploreAction action, String cardId, String operator, Instant now, String detail) {
        operationRepository.insert(ExploreOperation.success(ExploreIdGenerator.operationId(),
                action, "EXPLORE_CARD", cardId, operator, now, null,
                TraceContext.currentTraceId(), detail));
    }
}
