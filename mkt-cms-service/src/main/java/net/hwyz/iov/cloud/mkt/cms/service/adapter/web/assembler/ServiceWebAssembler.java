package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler;

import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ServiceIconRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ServicePagePublishRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ServicePageSaveRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ServiceTargetRequest;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePagePublishCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd.ServicePageSaveCmd;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServiceComponentData;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePageData;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePublishResult;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceIconKind;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceTargetType;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceConditionList;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceIcon;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceTarget;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务页 Web 层视图装配。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.7：管理视图包含草稿/当前/待生效元信息、组件与条目受控配置及条件；
 * 手机契约由领域视图 {@code ServicePageView#toView()} 输出，绝不下发 conditions/targeting。
 *
 * @author hwyz_leo
 */
public final class ServiceWebAssembler {

    private ServiceWebAssembler() {
    }

    /**
     * 保存请求 → 保存命令
     *
     * @param pageCode 页面编码
     * @param request  请求
     * @param operator 操作人
     * @return 命令
     */
    public static ServicePageSaveCmd toSaveCmd(String pageCode, ServicePageSaveRequest request,
                                               String operator) {
        List<ServicePageSaveCmd.Component> components = new ArrayList<>();
        if (request.getComponents() != null) {
            for (ServicePageSaveRequest.Component component : request.getComponents()) {
                List<ServicePageSaveCmd.Item> items = new ArrayList<>();
                if (component.getItems() != null) {
                    for (ServicePageSaveRequest.Item item : component.getItems()) {
                        items.add(ServicePageSaveCmd.Item.builder()
                                .entryKey(item.getEntryKey())
                                .titleKey(item.getTitleKey())
                                .subtitleKey(item.getSubtitleKey())
                                .icon(toIcon(item.getIcon()))
                                .target(toTarget(item.getTarget()))
                                .badge(item.getBadge())
                                .loginRequired(item.getLoginRequired())
                                .conditions(copyConditions(item.getConditions()))
                                .sortNo(item.getSortNo())
                                .imageUrl(item.getImageUrl())
                                .build());
                    }
                }
                components.add(ServicePageSaveCmd.Component.builder()
                        .type(component.getType())
                        .sortNo(component.getSortNo())
                        .config(component.getConfig() == null ? null : new LinkedHashMap<>(component.getConfig()))
                        .conditions(copyConditions(component.getConditions()))
                        .items(items)
                        .build());
            }
        }
        return ServicePageSaveCmd.builder()
                .pageCode(pageCode)
                .lockVersion(request.getLockVersion())
                .targeting(copyConditions(request.getTargeting()))
                .components(components)
                .operator(operator)
                .build();
    }

    /**
     * 发布请求 → 发布命令
     *
     * @param pageCode 页面编码
     * @param request  请求
     * @param operator 操作人
     * @return 命令
     */
    public static ServicePagePublishCmd toPublishCmd(String pageCode, ServicePagePublishRequest request,
                                                     String operator) {
        return ServicePagePublishCmd.builder()
                .pageCode(pageCode)
                .requestId(request.getRequestId())
                .expectedReleaseId(request.getExpectedReleaseId())
                .lockVersion(request.getLockVersion())
                .publishType(request.getPublishType())
                .effectiveAt(request.getEffectiveAt())
                .expireAt(request.getExpireAt())
                .operator(operator)
                .build();
    }

    /**
     * 草稿管理视图
     *
     * @param draft     草稿数据
     * @param current   当前版本数据（可空）
     * @param scheduled 待生效版本（可空）
     * @return 视图
     */
    public static Map<String, Object> toDraftView(ServicePageData draft, ServicePageData current,
                                                   ServicePage scheduled) {
        ServicePage page = draft.getPage();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("pageCode", page == null ? "SERVICE" : page.getPageCode());
        view.put("pageId", page == null ? null : page.getPageId());
        view.put("pageVersion", page == null ? 0 : page.getPageVersion());
        view.put("status", page == null ? "DRAFT" : page.getStatus().name());
        view.put("lockVersion", page == null ? 0 : page.getLockVersion());
        view.put("exists", page != null);
        view.put("targeting", page == null ? List.of() : ServiceConditionList.copy(page.getTargeting()));
        view.put("contentHash", page == null ? null : page.getContentHash());
        view.put("components", components(draft.getComponents()));
        view.put("current", current == null || current.getPage() == null
                ? null : toReleaseView(current.getPage()));
        view.put("scheduled", scheduled == null ? null : toReleaseView(scheduled));
        return view;
    }

    /**
     * 发布版本摘要视图
     *
     * @param page 发布版本
     * @return 视图
     */
    public static Map<String, Object> toReleaseView(ServicePage page) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("releaseId", page.getPageId());
        view.put("pageCode", page.getPageCode());
        view.put("pageVersion", page.getPageVersion());
        view.put("status", page.getStatus() == null ? null : page.getStatus().name());
        view.put("targeting", ServiceConditionList.copy(page.getTargeting()));
        view.put("contentHash", page.getContentHash());
        view.put("effectiveAt", iso(page.getEffectiveAt()));
        view.put("expireAt", iso(page.getExpireAt()));
        view.put("publishedAt", iso(page.getPublishedAt()));
        view.put("publishedBy", page.getPublishedBy());
        view.put("offlineAt", iso(page.getOfflineAt()));
        view.put("requestId", page.getRequestId());
        view.put("expectedReleaseId", page.getExpectedReleaseId());
        return view;
    }

    /**
     * 发布版本快照详情视图（含组件与条目）
     *
     * @param data 发布版本数据
     * @return 视图
     */
    public static Map<String, Object> toReleaseDetailView(ServicePageData data) {
        Map<String, Object> view = toReleaseView(data.getPage());
        view.put("components", components(data.getComponents()));
        return view;
    }

    /**
     * 发布结果视图
     *
     * @param result 发布结果
     * @return 视图
     */
    public static Map<String, Object> toPublishView(ServicePublishResult result) {
        return toReleaseView(result.getPage());
    }

    private static List<Map<String, Object>> components(List<ServiceComponentData> data) {
        List<Map<String, Object>> components = new ArrayList<>();
        for (ServiceComponentData componentData : data) {
            ServicePageComponent component = componentData.getComponent();
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("componentId", component.getComponentId());
            view.put("type", component.getComponentType() == null ? null : component.getComponentType().name());
            view.put("sortNo", component.getSortNo());
            view.put("config", component.configView());
            view.put("conditions", component.conditionView());
            view.put("contentHash", component.getContentHash());
            List<Map<String, Object>> items = new ArrayList<>();
            for (ServicePageItem item : componentData.getItems()) {
                Map<String, Object> itemView = new LinkedHashMap<>();
                itemView.put("itemId", item.getItemId());
                itemView.put("entryKey", item.getEntryKey());
                itemView.put("titleKey", item.getTitleKey());
                itemView.put("subtitleKey", item.getSubtitleKey());
                itemView.put("icon", item.icon() == null ? null : item.icon().toView());
                itemView.put("target", item.getTarget() == null ? Map.of() : item.getTarget().toView());
                itemView.put("badge", item.getBadge());
                itemView.put("loginRequired", item.isLoginRequired());
                itemView.put("conditions", item.conditionView());
                itemView.put("sortNo", item.getSortNo());
                itemView.put("displaySnapshot", item.snapshotView());
                itemView.put("contentHash", item.getContentHash());
                Object imageUrl = item.snapshotView().get("imageUrl");
                if (imageUrl != null) {
                    itemView.put("imageUrl", imageUrl);
                }
                items.add(itemView);
            }
            view.put("items", items);
            components.add(view);
        }
        return components;
    }

    private static ServiceIcon toIcon(ServiceIconRequest request) {
        if (request == null) {
            return null;
        }
        ServiceIconKind kind;
        try {
            kind = request.getKind() == null ? null
                    : ServiceIconKind.valueOf(request.getKind().trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException(
                    net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    "不支持的服务页图标类型: " + request.getKind());
        }
        return ServiceIcon.builder().kind(kind).value(request.getValue()).build();
    }

    private static ServiceTarget toTarget(ServiceTargetRequest request) {
        if (request == null) {
            return null;
        }
        ServiceTargetType type;
        try {
            type = request.getType() == null ? null
                    : ServiceTargetType.valueOf(request.getType().trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException(
                    net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    "不支持的服务页目标类型: " + request.getType());
        }
        return ServiceTarget.builder()
                .type(type)
                .url(request.getUrl())
                .routeCode(request.getRouteCode())
                .params(request.getParams() == null ? null : new LinkedHashMap<>(request.getParams()))
                .build();
    }

    private static List<Map<String, Object>> copyConditions(List<Map<String, Object>> conditions) {
        return ServiceConditionList.copy(conditions);
    }

    private static String iso(Instant value) {
        return value == null ? null : DateTimeFormatter.ISO_INSTANT.format(value);
    }
}
