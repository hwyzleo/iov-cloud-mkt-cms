package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ExploreException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticle;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreArticleRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreCardRevision;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreTarget;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ActivityRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreArticleRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ExploreCardRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ExploreMediaValidator;
import org.springframework.stereotype.Service;

/**
 * 探索页跳转目标校验与解析。
 * <p>
 * MKT-CMS-DSN-CR-006 §19.3 / D-021：卡片目标为空表示详情模式（打开卡片详情），
 * 非空表示直达模式；ARTICLE / CARD 目标必须指向存在且已发布、根实体未下线的修订；
 * H5 / NATIVE 走服务端白名单；卡片目标不允许自引用或一跳循环。
 *
 * @author hwyz_leo
 */
@Service
@RequiredArgsConstructor
public class ExploreTargetAppService {

    private final ExploreMediaValidator mediaValidator;
    private final ExploreArticleRepository articleRepository;
    private final ExploreCardRepository cardRepository;
    private final ActivityRepository activityRepository;

    /**
     * 校验目标结构与存在性
     * <p>
     * MKT-CMS-DSN-CR-007 §20.2：{@code POST} / {@code GROUP} 是只读生成类型，
     * 仅由服务端在读取社区内容时生成，管理端提交一律 105009。
     *
     * @param target 跳转目标
     */
    public void validate(ExploreTarget target) {
        if (target.getType() != null && target.getType().readOnlyGenerated()) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "不支持通过管理端提交社区跳转目标: " + target.getType().name());
        }
        mediaValidator.validateTarget(target);
        switch (target.getType()) {
            case ARTICLE -> validateArticleTarget(target);
            case CARD -> validateCardTarget(target, null);
            case ACTIVITY -> validateActivityTarget(target);
            case H5, NATIVE -> {
                // 白名单已在结构校验中完成
            }
            default -> throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "不支持的跳转目标");
        }
    }

    /**
     * 校验可选目标（为空时跳过）
     *
     * @param target 跳转目标
     */
    public void validateOptional(ExploreTarget target) {
        if (target != null && target.getType() != null) {
            validate(target);
        }
    }

    /**
     * 规范化卡片跳转模式（MKT-CMS-DSN-CR-006 §19.1）。
     * <p>
     * 空目标归一为卡片详情模式（返回 null）；CARD 目标不允许指向自身；
     * 其余类型继续做字段完整性与白名单校验。
     *
     * @param cardId 当前卡片标识
     * @param target 卡片修订目标（可为空）
     * @return 规范化目标；null 表示卡片详情模式
     */
    public ExploreTarget normalizeCardTarget(String cardId, ExploreTarget target) {
        if (target == null || target.getType() == null) {
            return null;
        }
        if (target.getType() == ExploreTargetType.CARD
                && cardId != null && cardId.equals(target.getRefId())) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "卡片详情模式请留空目标，卡片目标不允许指向自身");
        }
        validate(target);
        return target;
    }

    /**
     * 构造卡片详情目标（卡片跳转本卡片详情页）
     *
     * @param cardId     卡片标识
     * @param revisionId 修订标识
     * @return 卡片详情目标
     */
    public ExploreTarget cardDetailTarget(String cardId, String revisionId) {
        return ExploreTarget.builder()
                .type(ExploreTargetType.CARD)
                .refId(cardId)
                .revisionId(revisionId)
                .build();
    }

    /**
     * 校验卡片目标，拒绝自引用与一跳循环
     *
     * @param target       目标
     * @param currentCardId 当前卡片标识（可为空）
     */
    public void validateCardTarget(ExploreTarget target, String currentCardId) {
        if (target.getType() != ExploreTargetType.CARD) {
            return;
        }
        if (currentCardId != null && currentCardId.equals(target.getRefId())) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "卡片目标不允许指向自身");
        }
        ExploreCardRevision revision = cardRepository.findRevision(target.getRevisionId())
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                        "卡片目标修订不存在"));
        if (!target.getRefId().equals(revision.getCardId())
                || revision.getStatus() != ExploreRevisionStatus.PUBLISHED) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "卡片目标必须指向已发布卡片修订");
        }
        ExploreCard card = cardRepository.findByCardId(target.getRefId())
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                        "卡片目标不存在"));
        if (card.getStatus() != ExploreContentStatus.PUBLISHED) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "卡片目标已下线");
        }
        ExploreTarget nested = revision.getTarget();
        if (currentCardId != null && nested != null
                && nested.getType() == ExploreTargetType.CARD
                && currentCardId.equals(nested.getRefId())) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "卡片目标形成循环引用");
        }
    }

    private void validateActivityTarget(ExploreTarget target) {
        net.hwyz.iov.cloud.mkt.cms.service.domain.model.Activity activity = activityRepository
                .find(target.getRefId())
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                        "活动目标不存在: " + target.getRefId()));
        if (activity.getStatus() != ExploreContentStatus.PUBLISHED
                || activity.getCurrentRevisionId() == null) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "活动目标必须已发布且未下线: " + target.getRefId());
        }
    }

    private void validateArticleTarget(ExploreTarget target) {
        ExploreArticleRevision revision = articleRepository.findRevision(target.getRevisionId())
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                        "文章目标修订不存在"));
        if (!target.getRefId().equals(revision.getArticleId())
                || revision.getStatus() != ExploreRevisionStatus.PUBLISHED) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT,
                    "文章目标必须指向已发布文章修订");
        }
        ExploreArticle article = articleRepository.findByArticleId(target.getRefId())
                .orElseThrow(() -> new ExploreException(ExploreErrorCode.EXPLORE_CONTENT_NOT_FOUND,
                        "文章目标不存在"));
        if (article.getStatus() != ExploreContentStatus.PUBLISHED) {
            throw new ExploreException(ExploreErrorCode.EXPLORE_INVALID_ARGUMENT, "文章目标已下线");
        }
    }
}
