package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePagePublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.query.ServicePageSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePageData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePublishType;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceGuard;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.ServiceIdGenerator;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.TraceContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceConditionList;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageOperation;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageOperationRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceContentHash;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 服务页编排管理应用服务（草稿保存、预览、发布历史与历史复制）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.2～§27.7 / D-032：页面编码固定 SERVICE；草稿可改且携带 lockVersion；
 * 预览读取草稿并输出与手机契约同构视图（preview=true），不影响线上指针；
 * 发布与下线事务见 {@link ServicePublishTxService} / {@link ServiceScheduleTxService}。
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServicePageAppService {

    private final ServicePageRepository pageRepository;
    private final ServicePageCurrentRepository currentRepository;
    private final ServicePageOperationRepository operationRepository;
    private final ServicePageContentService contentService;
    private final ServicePageValidator validator;
    private final ServiceTargetingContextResolver contextResolver;
    private final Clock clock;

    /**
     * 读取服务页草稿（不存在时 page 为空）
     *
     * @return 草稿页面数据
     */
    public ServicePageData getDraft() {
        return pageRepository.findDraft(ServiceProperties.PAGE_CODE)
                .map(this::loadPageData)
                .orElseGet(() -> new ServicePageData(null, List.of()));
    }

    /**
     * 读取当前生效发布版本（用于管理端展示 expectedReleaseId）
     *
     * @return 当前版本数据；不存在时 page 为空
     */
    public ServicePageData getCurrentRelease() {
        return pageRepository.findCurrentPage(ServiceProperties.PAGE_CODE)
                .map(this::loadPageData)
                .orElseGet(() -> new ServicePageData(null, List.of()));
    }

    /**
     * 读取待生效定时版本（若有）
     *
     * @return 待生效版本；不存在时返回 null
     */
    public ServicePage getScheduledRelease() {
        return pageRepository.findScheduled(ServiceProperties.PAGE_CODE).orElse(null);
    }

    /**
     * 整体保存服务页草稿（必须携带 lockVersion，冲突 105026）
     *
     * @param cmd 保存命令
     * @return 保存后的草稿数据
     */
    @Transactional(rollbackFor = Exception.class)
    public ServicePageData save(ServicePageSaveCmd cmd) {
        String operator = ServiceGuard.requireOperator(cmd.getOperator());
        String pageCode = normalizePageCode(cmd.getPageCode());
        int expectedLockVersion = ServiceGuard.requireLockVersion(cmd.getLockVersion());
        Instant now = Instant.now(clock);

        ServicePage draft = pageRepository.findDraftForUpdate(pageCode).orElse(null);
        if (draft == null) {
            if (expectedLockVersion != 0) {
                throw new ServiceException(ServiceErrorCode.SERVICE_VERSION_CONFLICT,
                        "服务页尚无草稿，lockVersion 应为 0");
            }
            draft = ServicePage.draft(ServiceIdGenerator.pageId(), pageCode, operator, now);
            pageRepository.insert(draft);
        } else if (draft.getLockVersion() != expectedLockVersion) {
            throw new ServiceException(ServiceErrorCode.SERVICE_VERSION_CONFLICT,
                    "服务页草稿已被修改，请基于最新乐观锁版本重试");
        }

        ServicePageValidator.ValidatedContent content = validator.validateAndBuild(
                draft.getPageId(), pageCode, cmd.getTargeting(), cmd.getComponents(), operator, now);
        pageRepository.deletePageContent(draft.getPageId());
        insertContent(content.components());
        ServicePage saved = draft.toBuilder()
                .targeting(content.targeting())
                .contentHash(content.contentHash())
                .lockVersion(draft.getLockVersion() + 1)
                .modifyBy(operator)
                .modifyTime(now)
                .build();
        if (pageRepository.updateDraft(saved, expectedLockVersion) == 0) {
            throw new ServiceException(ServiceErrorCode.SERVICE_VERSION_CONFLICT,
                    "服务页草稿已被并发修改，请重试");
        }
        audit(ServiceAction.SAVE_DRAFT, draft.getPageId(), operator, now, null,
                "pageCode=" + pageCode + ", components=" + content.components().size());
        log.info("服务页草稿保存成功: pageCode={}, pageId={}, lockVersion={}",
                pageCode, draft.getPageId(), saved.getLockVersion());
        return getDraft();
    }

    /**
     * 管理侧手机预览（读取草稿，与手机契约同构，preview=true，不影响线上）
     *
     * @param pageId  草稿页面标识
     * @param headers 请求头（用于解析上下文）
     * @param overrides 预览模拟上下文覆盖（管理端可选）
     * @return 预览视图
     */
    public ServicePageView preview(String pageId, Map<String, String> headers, Map<String, String> overrides) {
        ServicePage page = pageRepository.findById(pageId)
                .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                        "服务页草稿不存在: " + pageId));
        if (page.getPageVersion() != 0) {
            throw new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, "仅草稿页面支持预览");
        }
        ServiceTargetingContext context = contextResolver.resolve(headers, overrides);
        return contentService.toPageView(page, contentService.load(pageId), context, true);
    }

    /**
     * 发布历史检索（物理分页由调用方 PageHelper 提供）
     *
     * @param criteria 检索条件
     * @return 发布版本列表
     */
    public List<ServicePage> searchReleases(ServicePageSearchCriteria criteria) {
        return pageRepository.searchReleases(criteria);
    }

    /**
     * 发布版本快照详情
     *
     * @param releaseId 发布版本标识
     * @return 页面内容
     */
    public ServicePageData releaseDetail(String releaseId) {
        ServicePage release = pageRepository.findById(releaseId)
                .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                        "服务页发布版本不存在: " + releaseId));
        if (release.getPageVersion() <= 0) {
            throw new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, "指定标识不是发布版本");
        }
        return loadPageData(release);
    }

    /**
     * 历史版本复制为新草稿（不修改历史，不影响当前指针）
     *
     * @param releaseId 发布版本标识
     * @param operator  操作人
     * @return 草稿数据
     */
    @Transactional(rollbackFor = Exception.class)
    public ServicePageData copyToDraft(String releaseId, String operator) {
        String currentOperator = ServiceGuard.requireOperator(operator);
        ServicePage release = pageRepository.findById(releaseId)
                .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                        "服务页发布版本不存在: " + releaseId));
        if (release.getPageVersion() <= 0) {
            throw new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, "指定标识不是发布版本");
        }
        Instant now = Instant.now(clock);
        String pageCode = normalizePageCode(release.getPageCode());
        ServicePage draft = pageRepository.findDraftForUpdate(pageCode).orElse(null);
        if (draft == null) {
            draft = ServicePage.draft(ServiceIdGenerator.pageId(), pageCode, currentOperator, now);
            pageRepository.insert(draft);
        }
        List<ServiceComponentData> copied = contentService.copyContent(
                contentService.load(releaseId), draft.getPageId());
        pageRepository.deletePageContent(draft.getPageId());
        insertContent(copied);
        List<String> componentHashes = copied.stream()
                .map(data -> data.getComponent().getContentHash()).toList();
        String contentHash = ServiceContentHash.pageHash(ServicePage.builder()
                .pageCode(pageCode).targeting(ServiceConditionList.copy(release.getTargeting()))
                .contentHash(release.getContentHash()).build(), componentHashes);
        ServicePage saved = draft.toBuilder()
                .targeting(ServiceConditionList.copy(release.getTargeting()))
                .contentHash(contentHash)
                .lockVersion(draft.getLockVersion() + 1)
                .modifyBy(currentOperator)
                .modifyTime(now)
                .build();
        if (pageRepository.updateDraft(saved, draft.getLockVersion()) == 0) {
            throw new ServiceException(ServiceErrorCode.SERVICE_VERSION_CONFLICT,
                    "服务页草稿已被并发修改，请重试");
        }
        audit(ServiceAction.COPY_TO_DRAFT, releaseId, currentOperator, now, null,
                "pageCode=" + pageCode + ", sourceReleaseId=" + releaseId);
        log.info("服务页历史版本复制为新草稿成功: releaseId={}, draftPageId={}",
                releaseId, draft.getPageId());
        return getDraft();
    }

    /**
     * 校验发布类型与时间（立即/定时发布）
     *
     * @param cmd 发布命令
     */
    public void validatePublishTimes(ServicePagePublishCmd cmd) {
        Instant now = Instant.now(clock);
        ServicePublishType publishType = ServicePublishType.parse(cmd.getPublishType());
        if (publishType == ServicePublishType.SCHEDULED) {
            if (cmd.getEffectiveAt() == null) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        "定时发布必须提供生效时间");
            }
            if (!cmd.getEffectiveAt().isAfter(now)) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        "定时发布时间必须晚于服务端当前时间");
            }
        } else {
            if (cmd.getEffectiveAt() != null && cmd.getEffectiveAt().isAfter(now)) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        "立即发布不接受未来生效时间，请使用定时发布");
            }
        }
        if (cmd.getExpireAt() != null) {
            Instant base = cmd.getEffectiveAt() == null ? now : cmd.getEffectiveAt();
            if (!cmd.getExpireAt().isAfter(base)) {
                throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                        "到期时间必须晚于生效时间");
            }
        }
    }

    /**
     * 规范化并校验页面编码（固定 SERVICE 单页）
     *
     * @param pageCode 页面编码
     * @return 规范化页面编码
     */
    public String normalizePageCode(String pageCode) {
        if (pageCode == null || pageCode.trim().isEmpty()) {
            return ServiceProperties.PAGE_CODE;
        }
        String normalized = pageCode.trim().toUpperCase(java.util.Locale.ROOT);
        if (!ServiceProperties.PAGE_CODE.equals(normalized)) {
            throw new ServiceException(ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    "仅支持 SERVICE 服务页: " + pageCode);
        }
        return normalized;
    }

    /**
     * 记录服务页成功操作留痕（与业务同事务）
     *
     * @param action   动作
     * @param objectId 对象标识
     * @param operator 操作人
     * @param now      服务端时间
     * @param requestId 幂等请求标识（可空）
     * @param detail   受控摘要
     */
    public void audit(ServiceAction action, String objectId, String operator, Instant now,
                      String requestId, String detail) {
        operationRepository.insert(ServicePageOperation.success(ServiceIdGenerator.operationId(),
                action, "SERVICE_PAGE", objectId, operator, now, requestId,
                TraceContext.currentTraceId(), detail));
    }

    private void insertContent(List<ServiceComponentData> content) {
        for (ServiceComponentData data : content) {
            pageRepository.insertComponent(data.getComponent());
            for (ServicePageItem item : data.getItems()) {
                pageRepository.insertItem(item);
            }
        }
    }

    private ServicePageData loadPageData(ServicePage page) {
        return new ServicePageData(page, contentService.load(page.getPageId()));
    }
}
