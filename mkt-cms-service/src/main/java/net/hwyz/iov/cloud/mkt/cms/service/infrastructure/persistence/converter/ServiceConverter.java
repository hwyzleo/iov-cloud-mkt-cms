package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.converter;

import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceJson;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageCurrent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePageComponentPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePageCurrentPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePageItemPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePageOperationPo;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePagePo;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;

/**
 * 服务页领域对象与持久化对象显式转换（JSON 确定性序列化/解析）。
 *
 * @author hwyz_leo
 */
public final class ServiceConverter {

    private ServiceConverter() {
    }

    public static ServicePagePo fromDomain(ServicePage domain) {
        ServicePagePo po = new ServicePagePo();
        po.setId(domain.getId());
        po.setPageId(domain.getPageId());
        po.setPageCode(domain.getPageCode());
        po.setPageVersion(domain.getPageVersion());
        po.setStatus(domain.getStatus() == null ? null : domain.getStatus().name());
        po.setTargetingJson(domain.getTargeting() == null || domain.getTargeting().isEmpty()
                ? null : ServiceJson.write(domain.getTargeting()));
        po.setContentHash(domain.getContentHash());
        po.setEffectiveAt(domain.getEffectiveAt());
        po.setExpireAt(domain.getExpireAt());
        po.setRequestId(domain.getRequestId());
        po.setRequestHash(domain.getRequestHash());
        po.setExpectedReleaseId(domain.getExpectedReleaseId());
        po.setPublishedBy(domain.getPublishedBy());
        po.setPublishedAt(domain.getPublishedAt());
        po.setOfflineAt(domain.getOfflineAt());
        po.setLockVersion(domain.getLockVersion());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setModifyBy(domain.getModifyBy());
        po.setModifyTime(domain.getModifyTime());
        return po;
    }

    public static ServicePage toDomain(ServicePagePo po) {
        return ServicePage.builder()
                .id(po.getId())
                .pageId(po.getPageId())
                .pageCode(po.getPageCode())
                .pageVersion(po.getPageVersion() == null ? 0 : po.getPageVersion())
                .status(po.getStatus() == null ? null : ServicePageStatus.valueOf(po.getStatus()))
                .targeting(ServiceJson.readMapList(po.getTargetingJson()))
                .contentHash(po.getContentHash())
                .effectiveAt(po.getEffectiveAt())
                .expireAt(po.getExpireAt())
                .requestId(po.getRequestId())
                .requestHash(po.getRequestHash())
                .expectedReleaseId(po.getExpectedReleaseId())
                .publishedBy(po.getPublishedBy())
                .publishedAt(po.getPublishedAt())
                .offlineAt(po.getOfflineAt())
                .lockVersion(po.getLockVersion() == null ? 0 : po.getLockVersion())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .modifyBy(po.getModifyBy())
                .modifyTime(po.getModifyTime())
                .build();
    }

    public static ServicePageComponentPo fromDomain(ServicePageComponent domain) {
        ServicePageComponentPo po = new ServicePageComponentPo();
        po.setId(domain.getId());
        po.setComponentId(domain.getComponentId());
        po.setPageId(domain.getPageId());
        po.setComponentType(domain.getComponentType() == null ? null : domain.getComponentType().name());
        po.setSortNo(domain.getSortNo());
        po.setConfigJson(domain.getConfig() == null || domain.getConfig().isEmpty()
                ? null : ServiceJson.write(domain.getConfig()));
        po.setConditionsJson(domain.getConditions() == null || domain.getConditions().isEmpty()
                ? null : ServiceJson.write(domain.getConditions()));
        po.setContentHash(domain.getContentHash());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setModifyBy(domain.getModifyBy());
        po.setModifyTime(domain.getModifyTime());
        return po;
    }

    public static ServicePageComponent toDomain(ServicePageComponentPo po) {
        return ServicePageComponent.builder()
                .id(po.getId())
                .componentId(po.getComponentId())
                .pageId(po.getPageId())
                .componentType(po.getComponentType() == null
                        ? null : ServiceComponentType.valueOf(po.getComponentType()))
                .sortNo(po.getSortNo() == null ? 0 : po.getSortNo())
                .config(ServiceJson.readMap(po.getConfigJson()))
                .conditions(ServiceJson.readMapList(po.getConditionsJson()))
                .contentHash(po.getContentHash())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .modifyBy(po.getModifyBy())
                .modifyTime(po.getModifyTime())
                .build();
    }

    public static ServicePageItemPo fromDomain(ServicePageItem domain) {
        ServicePageItemPo po = new ServicePageItemPo();
        po.setId(domain.getId());
        po.setItemId(domain.getItemId());
        po.setComponentId(domain.getComponentId());
        po.setEntryKey(domain.getEntryKey());
        po.setTitleKey(domain.getTitleKey());
        po.setSubtitleKey(domain.getSubtitleKey());
        po.setIconKind(domain.getIconKind() == null ? null : domain.getIconKind().name());
        po.setIconValue(domain.getIconValue());
        ServiceTarget target = domain.getTarget() == null ? ServiceTarget.none() : domain.getTarget();
        po.setTargetType(target.getType() == null ? ServiceTargetType.NONE.name() : target.getType().name());
        switch (target.getType() == null ? ServiceTargetType.NONE : target.getType()) {
            case H5 -> {
                po.setTargetRef(target.getUrl());
                po.setTargetParamsJson(null);
            }
            case NATIVE -> {
                po.setTargetRef(target.getRouteCode());
                po.setTargetParamsJson(target.getParams() == null || target.getParams().isEmpty()
                        ? null : ServiceJson.write(target.getParams()));
            }
            case NONE -> {
                po.setTargetRef(null);
                po.setTargetParamsJson(null);
            }
        }
        po.setBadge(domain.getBadge());
        po.setLoginRequired(domain.isLoginRequired());
        po.setConditionsJson(domain.getConditions() == null || domain.getConditions().isEmpty()
                ? null : ServiceJson.write(domain.getConditions()));
        po.setSortNo(domain.getSortNo());
        po.setDisplaySnapshot(domain.getDisplaySnapshot() == null || domain.getDisplaySnapshot().isEmpty()
                ? null : ServiceJson.write(domain.getDisplaySnapshot()));
        po.setContentHash(domain.getContentHash());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setModifyBy(domain.getModifyBy());
        po.setModifyTime(domain.getModifyTime());
        return po;
    }

    public static ServicePageItem toDomain(ServicePageItemPo po) {
        ServiceIconKind iconKind = null;
        if (StringUtils.hasText(po.getIconKind())) {
            iconKind = ServiceIconKind.valueOf(po.getIconKind());
        }
        return ServicePageItem.builder()
                .id(po.getId())
                .itemId(po.getItemId())
                .componentId(po.getComponentId())
                .entryKey(po.getEntryKey())
                .titleKey(po.getTitleKey())
                .subtitleKey(po.getSubtitleKey())
                .iconKind(iconKind)
                .iconValue(po.getIconValue())
                .target(target(po.getTargetType(), po.getTargetRef(), po.getTargetParamsJson()))
                .badge(po.getBadge())
                .loginRequired(Boolean.TRUE.equals(po.getLoginRequired()))
                .conditions(ServiceJson.readMapList(po.getConditionsJson()))
                .sortNo(po.getSortNo() == null ? 0 : po.getSortNo())
                .displaySnapshot(ServiceJson.readMap(po.getDisplaySnapshot()))
                .contentHash(po.getContentHash())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .modifyBy(po.getModifyBy())
                .modifyTime(po.getModifyTime())
                .build();
    }

    public static ServicePageCurrentPo fromDomain(ServicePageCurrent domain) {
        ServicePageCurrentPo po = new ServicePageCurrentPo();
        po.setPageCode(domain.getPageCode());
        po.setReleaseId(domain.getReleaseId());
        po.setLockVersion(domain.getLockVersion());
        po.setUpdatedAt(domain.getUpdatedAt());
        return po;
    }

    public static ServicePageCurrent toDomain(ServicePageCurrentPo po) {
        return ServicePageCurrent.builder()
                .pageCode(po.getPageCode())
                .releaseId(po.getReleaseId())
                .lockVersion(po.getLockVersion() == null ? 0 : po.getLockVersion())
                .updatedAt(po.getUpdatedAt())
                .build();
    }

    public static ServicePageOperationPo fromDomain(ServicePageOperation domain) {
        ServicePageOperationPo po = new ServicePageOperationPo();
        po.setId(domain.getId());
        po.setOperationId(domain.getOperationId());
        po.setObjectType(domain.getObjectType());
        po.setObjectId(domain.getObjectId());
        po.setAction(domain.getAction() == null ? null : domain.getAction().name());
        po.setOperator(domain.getOperator());
        po.setOperatedAt(domain.getOperatedAt());
        po.setResult(domain.getResult());
        po.setRequestId(domain.getRequestId());
        po.setTraceId(domain.getTraceId());
        po.setDetail(domain.getDetail());
        return po;
    }

    public static ServiceTarget target(String targetType, String targetRef, String paramsJson) {
        if (!StringUtils.hasText(targetType)) {
            return ServiceTarget.none();
        }
        ServiceTargetType type = ServiceTargetType.valueOf(targetType);
        return switch (type) {
            case H5 -> ServiceTarget.builder().type(ServiceTargetType.H5).url(targetRef).build();
            case NATIVE -> ServiceTarget.builder().type(ServiceTargetType.NATIVE)
                    .routeCode(targetRef)
                    .params(new LinkedHashMap<>(ServiceJson.readStringMap(paramsJson)))
                    .build();
            case NONE -> ServiceTarget.none();
        };
    }
}
