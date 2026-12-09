package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreContentStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ExploreRevisionStatus;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.Activity;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityImage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivityRevision;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ActivityImagePo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ActivityOperationPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ActivityPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ActivityRevisionPo;

/**
 * 活动领域对象与持久化对象显式转换。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.2：跨层显式转换，不把 PO 泄漏到领域/应用层。
 *
 * @author hwyz_leo
 */
public final class ActivityConverter {

    private ActivityConverter() {
    }

    public static ActivityPo fromDomain(Activity domain) {
        ActivityPo po = new ActivityPo();
        po.setId(domain.getId());
        po.setActivityId(domain.getActivityId());
        po.setStatus(domain.getStatus() == null ? null : domain.getStatus().name());
        po.setDraftRevisionId(domain.getDraftRevisionId());
        po.setCurrentRevisionId(domain.getCurrentRevisionId());
        po.setLockVersion((long) domain.getLockVersion());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setModifyBy(domain.getModifyBy());
        po.setModifyTime(domain.getModifyTime());
        return po;
    }

    public static Activity toDomain(ActivityPo po) {
        return Activity.builder()
                .id(po.getId())
                .activityId(po.getActivityId())
                .status(po.getStatus() == null ? null : ExploreContentStatus.valueOf(po.getStatus()))
                .draftRevisionId(po.getDraftRevisionId())
                .currentRevisionId(po.getCurrentRevisionId())
                .lockVersion(po.getLockVersion() == null ? 0 : po.getLockVersion().intValue())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .modifyBy(po.getModifyBy())
                .modifyTime(po.getModifyTime())
                .build();
    }

    public static ActivityRevisionPo fromDomain(ActivityRevision domain) {
        ActivityRevisionPo po = new ActivityRevisionPo();
        po.setId(domain.getId());
        po.setRevisionId(domain.getRevisionId());
        po.setActivityId(domain.getActivityId());
        po.setRevisionNo(domain.getRevisionNo());
        po.setTitle(domain.getTitle());
        po.setSummary(domain.getSummary());
        po.setRegionText(domain.getRegionText());
        po.setStartAt(domain.getStartAt());
        po.setEndAt(domain.getEndAt());
        po.setCommentable(domain.isCommentable());
        po.setLikeable(domain.isLikeable());
        po.setContentType(domain.getContentType());
        po.setBody(domain.getBody());
        po.setContentHash(domain.getContentHash());
        po.setRevisionStatus(domain.getRevisionStatus() == null ? null : domain.getRevisionStatus().name());
        po.setRequestId(domain.getRequestId());
        po.setRequestHash(domain.getRequestHash());
        po.setExpectedCurrentRevisionId(domain.getExpectedCurrentRevisionId());
        po.setPublishedBy(domain.getPublishedBy());
        po.setPublishedAt(domain.getPublishedAt());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setModifyBy(domain.getModifyBy());
        po.setModifyTime(domain.getModifyTime());
        return po;
    }

    public static ActivityRevision toDomain(ActivityRevisionPo po) {
        return ActivityRevision.builder()
                .id(po.getId())
                .revisionId(po.getRevisionId())
                .activityId(po.getActivityId())
                .revisionNo(po.getRevisionNo() == null ? 0 : po.getRevisionNo())
                .title(po.getTitle())
                .summary(po.getSummary())
                .regionText(po.getRegionText())
                .startAt(po.getStartAt())
                .endAt(po.getEndAt())
                .commentable(po.getCommentable() == null || po.getCommentable())
                .likeable(po.getLikeable() == null || po.getLikeable())
                .contentType(po.getContentType())
                .body(po.getBody())
                .contentHash(po.getContentHash())
                .revisionStatus(po.getRevisionStatus() == null
                        ? null : ExploreRevisionStatus.valueOf(po.getRevisionStatus()))
                .requestId(po.getRequestId())
                .requestHash(po.getRequestHash())
                .expectedCurrentRevisionId(po.getExpectedCurrentRevisionId())
                .publishedBy(po.getPublishedBy())
                .publishedAt(po.getPublishedAt())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .modifyBy(po.getModifyBy())
                .modifyTime(po.getModifyTime())
                .build();
    }

    public static ActivityImagePo fromDomain(ActivityImage domain, String revisionId, int sortNo,
                                             String operator, java.time.Instant now) {
        ActivityImagePo po = new ActivityImagePo();
        po.setActivityRevisionId(revisionId);
        po.setSortNo(sortNo);
        po.setUrl(domain.getUrl());
        po.setWidth(domain.getWidth());
        po.setHeight(domain.getHeight());
        po.setMime(domain.getMime());
        po.setSize(domain.getSize());
        po.setCreateBy(operator);
        po.setCreateTime(now);
        po.setModifyBy(operator);
        po.setModifyTime(now);
        return po;
    }

    public static ActivityImage toDomain(ActivityImagePo po) {
        return ActivityImage.builder()
                .url(po.getUrl())
                .width(po.getWidth())
                .height(po.getHeight())
                .mime(po.getMime())
                .size(po.getSize())
                .build();
    }

    public static ActivityOperationPo fromDomain(ActivityOperation domain) {
        ActivityOperationPo po = new ActivityOperationPo();
        po.setId(domain.getId());
        po.setOperationId(domain.getOperationId());
        po.setActivityId(domain.getActivityId());
        po.setAction(domain.getAction() == null ? null : domain.getAction().name());
        po.setOperator(domain.getOperator());
        po.setOperatedAt(domain.getOperatedAt());
        po.setResult(domain.getResult());
        po.setRequestId(domain.getRequestId());
        po.setTraceId(domain.getTraceId());
        po.setDetail(domain.getDetail());
        return po;
    }

    public static ActivityOperation toDomain(ActivityOperationPo po) {
        return ActivityOperation.builder()
                .id(po.getId())
                .operationId(po.getOperationId())
                .activityId(po.getActivityId())
                .action(po.getAction() == null ? null : ActivityAction.valueOf(po.getAction()))
                .operator(po.getOperator())
                .operatedAt(po.getOperatedAt())
                .result(po.getResult())
                .requestId(po.getRequestId())
                .traceId(po.getTraceId())
                .detail(po.getDetail())
                .build();
    }
}
