package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.framework.common.bean.PageResult;
import net.hwyz.iov.cloud.framework.security.annotation.RequiresPermissions;
import net.hwyz.iov.cloud.framework.web.controller.BaseController;
import net.hwyz.iov.cloud.framework.web.util.PageUtil;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler.ServiceWebAssembler;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.support.OperatorResolver;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ServicePageOfflineRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ServicePagePublishRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ServicePageSaveRequest;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.query.ServicePageSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.application.dto.result.ServicePageData;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServiceMobileQueryAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServicePageAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServicePublishAppService;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePage;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务页编排管理 API（服务 Tab 单页 SERVICE）。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.7 / D-032：路由前缀 /api/mpt/service/v1，权限码 mkt:cms:service:*；
 * 独立于探索页命名空间，管理字段与手机契约字段严格区分（管理端含 conditions/displaySnapshot）。
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mpt/service/v1")
public class MptServicePageController extends BaseController {

    private final ServicePageAppService pageAppService;
    private final ServicePublishAppService publishAppService;

    /**
     * 读取服务页草稿与当前/待生效元信息
     *
     * @param pageCode 页面编码（SERVICE）
     * @return 草稿管理视图
     */
    @RequiresPermissions("mkt:cms:service:query")
    @GetMapping("/pages/{pageCode}")
    public ApiResponse<Map<String, Object>> getDraft(@PathVariable("pageCode") String pageCode) {
        String code = pageAppService.normalizePageCode(pageCode);
        if (!"SERVICE".equals(code)) {
            throw new net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceException(
                    net.hwyz.iov.cloud.mkt.cms.service.common.exception.ServiceErrorCode.SERVICE_INVALID_ARGUMENT,
                    "仅支持 SERVICE 服务页");
        }
        ServicePageData draft = pageAppService.getDraft();
        ServicePageData current = pageAppService.getCurrentRelease();
        ServicePage scheduled = pageAppService.getScheduledRelease();
        return ApiResponse.ok(ServiceWebAssembler.toDraftView(draft, current, scheduled));
    }

    /**
     * 整体保存服务页草稿（必须携带 lockVersion）
     *
     * @param pageCode 页面编码
     * @param request  保存请求
     * @return 保存后的草稿视图
     */
    @RequiresPermissions("mkt:cms:service:edit")
    @PutMapping("/pages/{pageCode}")
    public ApiResponse<Map<String, Object>> save(@PathVariable("pageCode") String pageCode,
                                                 @RequestBody @Valid ServicePageSaveRequest request) {
        ServicePageData draft = pageAppService.save(ServiceWebAssembler.toSaveCmd(
                pageCode, request, OperatorResolver.currentOperator()));
        return ApiResponse.ok(ServiceWebAssembler.toDraftView(draft,
                pageAppService.getCurrentRelease(), pageAppService.getScheduledRelease()));
    }

    /**
     * 立即或定时发布服务页
     *
     * @param pageCode 页面编码
     * @param request  发布请求
     * @return 发布版本
     */
    @RequiresPermissions("mkt:cms:service:publish")
    @PostMapping("/pages/{pageCode}/action/publish")
    public ApiResponse<Map<String, Object>> publish(@PathVariable("pageCode") String pageCode,
                                                    @RequestBody @Valid ServicePagePublishRequest request) {
        return ApiResponse.ok(ServiceWebAssembler.toPublishView(publishAppService.publish(
                ServiceWebAssembler.toPublishCmd(pageCode, request, OperatorResolver.currentOperator()))));
    }

    /**
     * 立即下线服务页并取消待生效版本
     *
     * @param pageCode 页面编码
     * @param request  可选请求（lockVersion/requestId）
     * @return 下线结果；无当前版本时为 null
     */
    @RequiresPermissions("mkt:cms:service:offline")
    @PostMapping("/pages/{pageCode}/action/offline")
    public ApiResponse<Map<String, Object>> offline(@PathVariable("pageCode") String pageCode,
                                                    @RequestBody(required = false) ServicePageOfflineRequest request) {
        Integer lockVersion = request == null ? null : request.getLockVersion();
        String requestId = request == null ? null : request.getRequestId();
        ServicePage offline = publishAppService.offline(pageCode,
                OperatorResolver.currentOperator(), lockVersion, requestId);
        if (offline == null) {
            return ApiResponse.ok(null);
        }
        return ApiResponse.ok(ServiceWebAssembler.toReleaseView(offline));
    }

    /**
     * 取消待生效版本（不改变当前页面）
     *
     * @param pageCode 页面编码
     * @return 取消结果
     */
    @RequiresPermissions("mkt:cms:service:publish")
    @PostMapping("/pages/{pageCode}/action/cancel-schedule")
    public ApiResponse<Map<String, Object>> cancelSchedule(@PathVariable("pageCode") String pageCode) {
        ServicePage canceled = publishAppService.cancelSchedule(pageCode, OperatorResolver.currentOperator());
        return ApiResponse.ok(ServiceWebAssembler.toReleaseView(canceled));
    }

    /**
     * 发布历史物理分页检索
     *
     * @param pageCode 页面编码
     * @param status   发布状态（可选）
     * @return 发布版本分页列表
     */
    @RequiresPermissions("mkt:cms:service:query")
    @GetMapping("/pages/{pageCode}/releases/list")
    public ApiResponse<PageResult<Map<String, Object>>> releases(
            @PathVariable("pageCode") String pageCode,
            @RequestParam(value = "status", required = false) String status) {
        String code = pageAppService.normalizePageCode(pageCode);
        startPage();
        List<Map<String, Object>> list = PageUtil.convert(pageAppService.searchReleases(
                        ServicePageSearchCriteria.builder().pageCode(code).status(status).build()),
                ServiceWebAssembler::toReleaseView);
        return ApiResponse.ok(getPageResult(list));
    }

    /**
     * 发布版本快照详情
     *
     * @param releaseId 发布版本标识
     * @return 快照详情
     */
    @RequiresPermissions("mkt:cms:service:query")
    @GetMapping("/page-releases/{releaseId}")
    public ApiResponse<Map<String, Object>> releaseDetail(@PathVariable("releaseId") String releaseId) {
        return ApiResponse.ok(ServiceWebAssembler.toReleaseDetailView(
                pageAppService.releaseDetail(releaseId)));
    }

    /**
     * 历史版本复制为新草稿（不修改历史与当前指针）
     *
     * @param releaseId 发布版本标识
     * @return 草稿视图
     */
    @RequiresPermissions("mkt:cms:service:edit")
    @PostMapping("/page-releases/{releaseId}/action/copy-to-draft")
    public ApiResponse<Map<String, Object>> copyToDraft(@PathVariable("releaseId") String releaseId) {
        ServicePageData draft = pageAppService.copyToDraft(releaseId, OperatorResolver.currentOperator());
        return ApiResponse.ok(ServiceWebAssembler.toDraftView(draft,
                pageAppService.getCurrentRelease(), pageAppService.getScheduledRelease()));
    }

    /**
     * 管理侧草稿预览（与手机契约同构，preview=true，不影响线上指针；可指定模拟上下文）
     *
     * @param pageId       草稿页面标识
     * @param headers      请求头（可选可信上下文）
     * @param appVersion   预览模拟 App 版本
     * @param channel      预览模拟渠道
     * @param login        预览模拟登录态
     * @param ownerBound   预览模拟车主/绑定车辆
     * @param vehicleModel 预览模拟车型
     * @param regionCode   预览模拟地域码
     * @param abBucket     预览模拟 AB 分桶
     * @return 与手机契约同构的预览视图
     */
    @RequiresPermissions("mkt:cms:service:query")
    @GetMapping("/page-drafts/{pageId}/preview")
    public ApiResponse<Map<String, Object>> preview(
            @PathVariable("pageId") String pageId,
            @RequestHeader Map<String, String> headers,
            @RequestParam(value = "appVersion", required = false) String appVersion,
            @RequestParam(value = "channel", required = false) String channel,
            @RequestParam(value = "login", required = false) String login,
            @RequestParam(value = "ownerBound", required = false) String ownerBound,
            @RequestParam(value = "vehicleModel", required = false) String vehicleModel,
            @RequestParam(value = "regionCode", required = false) String regionCode,
            @RequestParam(value = "abBucket", required = false) String abBucket) {
        Map<String, String> overrides = new LinkedHashMap<>();
        putIfPresent(overrides, "appVersion", appVersion);
        putIfPresent(overrides, "channel", channel);
        putIfPresent(overrides, "login", login);
        putIfPresent(overrides, "ownerBound", ownerBound);
        putIfPresent(overrides, "vehicleModel", vehicleModel);
        putIfPresent(overrides, "regionCode", regionCode);
        putIfPresent(overrides, "abBucket", abBucket);
        return ApiResponse.ok(pageAppService.preview(pageId, headers, overrides).toView());
    }

    private void putIfPresent(Map<String, String> map, String key, String value) {
        if (value != null) {
            map.put(key, value);
        }
    }
}
