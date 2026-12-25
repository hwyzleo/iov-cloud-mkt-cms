package net.hwyz.iov.cloud.mkt.cms.service.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServicePageStatus;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode;
import net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageCurrent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTargetingContext;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageCurrentRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.repository.ServicePageRepository;
import net.hwyz.iov.cloud.mkt.cms.service.domain.service.ServiceConditionMatcher;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.config.ServiceProperties;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 服务页手机端只读查询应用服务（当前发布、未下线、当前生效且命中版本）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.5 / §27.6：
 * <ul>
 *   <li>仅返回当前发布、未下线、当前生效且命中的版本；无当前有效页面返回 105025，不返回草稿/待发布内容；</li>
 *   <li>定向/灰度服务端求值：当前版本条件不命中或无上下文时回退默认版本（无条件发布版本必须存在）；</li>
 *   <li>数据源/求值内部异常且无法安全回退时映射 105030，不返回半套或假数据；</li>
 *   <li>只下发命中版本的组件 visible 布尔与过滤后的条目，不下发 conditions/targeting。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceMobileQueryAppService {

    private final ServicePageRepository pageRepository;
    private final ServicePageCurrentRepository currentRepository;
    private final ServicePageContentService contentService;
    private final ServiceTargetingContextResolver contextResolver;
    private final Clock clock;

    /**
     * 读取当前命中服务页
     *
     * @param headers 可信请求头（SGW 透传/注入）
     * @return 手机契约视图
     */
    public ServicePageView current(Map<String, String> headers) {
        ServiceTargetingContext context = contextResolver.resolve(headers);
        return current(context);
    }

    /**
     * 读取当前命中服务页（已解析上下文）
     *
     * @param context 定向/灰度上下文
     * @return 手机契约视图
     */
    public ServicePageView current(ServiceTargetingContext context) {
        try {
            Instant now = Instant.now(clock);
            ServicePageCurrent pointer = currentRepository.find(ServiceProperties.PAGE_CODE)
                    .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                            "服务页当前无有效页面"));
            if (pointer.getReleaseId() == null || pointer.getReleaseId().trim().isEmpty()) {
                throw new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, "服务页当前无有效页面");
            }
            ServicePage currentRelease = pageRepository.findById(pointer.getReleaseId())
                    .orElseThrow(() -> new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND,
                            "服务页当前无有效页面"));
            if (currentRelease.getStatus() != ServicePageStatus.PUBLISHED
                    || !isActive(currentRelease, now)) {
                throw new ServiceException(ServiceErrorCode.SERVICE_PAGE_NOT_FOUND, "服务页当前无有效页面");
            }
            ServicePage hit = currentRelease;
            if (!matches(currentRelease, context)) {
                hit = fallbackDefaultRelease(now, currentRelease.getPageId());
            }
            List<ServiceComponentData> content = contentService.load(hit.getPageId());
            return contentService.toPageView(hit, content, context, false);
        } catch (ServiceException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("服务页定向/灰度求值异常，无法安全回退: {}", e.getClass().getSimpleName());
            throw new ServiceException(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE,
                    "服务页服务暂不可用", e);
        }
    }

    private ServicePage fallbackDefaultRelease(Instant now, String currentReleaseId) {
        List<ServicePage> published = pageRepository.findPublishedReleases(ServiceProperties.PAGE_CODE);
        for (ServicePage release : published) {
            if (!release.getPageId().equals(currentReleaseId)
                    && release.unconditional() && isActive(release, now)) {
                return release;
            }
        }
        throw new ServiceException(ServiceErrorCode.SERVICE_TEMPORARILY_UNAVAILABLE,
                "服务页缺少可回退的默认版本");
    }

    private boolean matches(ServicePage page, ServiceTargetingContext context) {
        if (page.unconditional()) {
            return true;
        }
        return ServiceConditionMatcher.matches(page.getTargeting(), context);
    }

    private boolean isActive(ServicePage page, Instant now) {
        if (page.getEffectiveAt() != null && page.getEffectiveAt().isAfter(now)) {
            return false;
        }
        return page.getExpireAt() == null || page.getExpireAt().isAfter(now);
    }
}
