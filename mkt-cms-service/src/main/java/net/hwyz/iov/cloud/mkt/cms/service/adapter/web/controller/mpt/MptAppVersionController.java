package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import com.github.pagehelper.PageHelper;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.framework.common.bean.PageResult;
import net.hwyz.iov.cloud.framework.security.annotation.RequiresPermissions;
import net.hwyz.iov.cloud.framework.web.controller.BaseController;
import net.hwyz.iov.cloud.framework.web.util.PageUtil;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler.AppVersionWebAssembler;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.support.OperatorResolver;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.AppVersionActionRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.AppVersionCreateRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.AppVersionPolicySaveRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.AppVersionUpdateRequest;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.AppVersionAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.util.AppVersionGuard;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersion;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionOperationSearchCriteria;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.AppVersionSearchCriteria;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * App 版本管理 API（营销管理 → App运营 → App版本管理）。
 * <p>
 * MKT-CMS-DSN-CR-017 §6 / D-034：路由前缀 /api/mpt/app-version/v1，
 * 权限码 mkt:cms:appVersion:list/query/add/edit/publish/disable/history；
 * 所有写操作单事务并写操作日志。
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mpt/app-version/v1")
public class MptAppVersionController extends BaseController {

    private final AppVersionAppService appService;

    /**
     * 元数据（平台/渠道、更新类型、状态、版本号格式、语言白名单与上限）
     *
     * @return 元数据
     */
    @RequiresPermissions("mkt:cms:appVersion:list")
    @GetMapping("/app-version-metadata")
    public ApiResponse<Map<String, Object>> metadata() {
        return ApiResponse.ok(appService.metadata());
    }

    /**
     * 版本列表（数据库物理分页）
     *
     * @param platform 平台（可选）
     * @param channel  渠道（可选）
     * @param status   状态（可选）
     * @param keyword  版本号/构建号关键词（可选）
     * @param pageNum  页码（默认 1）
     * @param pageSize 页大小（默认 10，1～100）
     * @return 版本分页列表（不含更新说明/商店地址/扩展大字段）
     */
    @RequiresPermissions("mkt:cms:appVersion:list")
    @GetMapping("/app-versions")
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @RequestParam(value = "platform", required = false) String platform,
            @RequestParam(value = "channel", required = false) String channel,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "pageNum", required = false) Integer pageNum,
            @RequestParam(value = "pageSize", required = false) Integer pageSize) {
        int page = AppVersionGuard.pageNum(pageNum);
        int size = AppVersionGuard.pageSize(pageSize);
        AppVersionSearchCriteria criteria = AppVersionSearchCriteria.builder()
                .platform(platform)
                .channel(channel)
                .status(status)
                .keyword(keyword)
                .build();
        PageHelper.startPage(page, size);
        try {
            List<Map<String, Object>> list = PageUtil.convert(appService.search(criteria),
                    AppVersionWebAssembler::toListView);
            return ApiResponse.ok(getPageResult(list));
        } finally {
            PageHelper.clearPage();
        }
    }

    /**
     * 版本详情
     *
     * @param versionId 版本标识
     * @return 版本详情
     */
    @RequiresPermissions("mkt:cms:appVersion:query")
    @GetMapping("/app-versions/{versionId}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("versionId") String versionId) {
        return ApiResponse.ok(AppVersionWebAssembler.toDetailView(appService.detail(versionId)));
    }

    /**
     * 新增版本（DRAFT）
     *
     * @param request 新增请求
     * @return 创建后的版本详情
     */
    @RequiresPermissions("mkt:cms:appVersion:add")
    @PostMapping("/app-versions")
    public ApiResponse<Map<String, Object>> create(@RequestBody AppVersionCreateRequest request) {
        AppVersion created = appService.create(AppVersionWebAssembler.toCreateCmd(
                request, OperatorResolver.currentOperator()));
        return ApiResponse.ok(AppVersionWebAssembler.toDetailView(created));
    }

    /**
     * 编辑版本（platform/channel/versionName 不可变）
     *
     * @param versionId 版本标识
     * @param request   编辑请求（必须携带 lockVersion）
     * @return 更新后的版本详情
     */
    @RequiresPermissions("mkt:cms:appVersion:edit")
    @PutMapping("/app-versions/{versionId}")
    public ApiResponse<Map<String, Object>> update(@PathVariable("versionId") String versionId,
                                                   @RequestBody AppVersionUpdateRequest request) {
        AppVersion updated = appService.update(versionId, AppVersionWebAssembler.toUpdateCmd(
                request, OperatorResolver.currentOperator()));
        return ApiResponse.ok(AppVersionWebAssembler.toDetailView(updated));
    }

    /**
     * 确认渠道已可下载
     *
     * @param versionId 版本标识
     * @param request   动作请求（lockVersion）
     * @return 确认后的版本详情
     */
    @RequiresPermissions("mkt:cms:appVersion:edit")
    @PostMapping("/app-versions/{versionId}/action/confirm-channel")
    public ApiResponse<Map<String, Object>> confirmChannel(
            @PathVariable("versionId") String versionId,
            @RequestBody AppVersionActionRequest request) {
        AppVersion confirmed = appService.confirmChannel(versionId,
                AppVersionWebAssembler.toActionCmd(request, OperatorResolver.currentOperator()));
        return ApiResponse.ok(AppVersionWebAssembler.toDetailView(confirmed));
    }

    /**
     * 发布版本（DRAFT/DISABLED → PUBLISHED）
     *
     * @param versionId 版本标识
     * @param request   动作请求（lockVersion）
     * @return 发布后的版本详情
     */
    @RequiresPermissions("mkt:cms:appVersion:publish")
    @PostMapping("/app-versions/{versionId}/action/publish")
    public ApiResponse<Map<String, Object>> publish(@PathVariable("versionId") String versionId,
                                                    @RequestBody AppVersionActionRequest request) {
        AppVersion published = appService.publish(versionId,
                AppVersionWebAssembler.toActionCmd(request, OperatorResolver.currentOperator()));
        return ApiResponse.ok(AppVersionWebAssembler.toDetailView(published));
    }

    /**
     * 停用版本（PUBLISHED → DISABLED）
     *
     * @param versionId 版本标识
     * @param request   动作请求（lockVersion）
     * @return 停用后的版本详情
     */
    @RequiresPermissions("mkt:cms:appVersion:disable")
    @PostMapping("/app-versions/{versionId}/action/disable")
    public ApiResponse<Map<String, Object>> disable(@PathVariable("versionId") String versionId,
                                                    @RequestBody AppVersionActionRequest request) {
        AppVersion disabled = appService.disable(versionId,
                AppVersionWebAssembler.toActionCmd(request, OperatorResolver.currentOperator()));
        return ApiResponse.ok(AppVersionWebAssembler.toDetailView(disabled));
    }

    /**
     * 读取平台+渠道更新策略（无记录返回默认空策略，不报 404）
     *
     * @param platform 平台
     * @param channel  渠道
     * @return 策略
     */
    @RequiresPermissions("mkt:cms:appVersion:query")
    @GetMapping("/policies/{platform}/{channel}")
    public ApiResponse<Map<String, Object>> policy(@PathVariable("platform") String platform,
                                                   @PathVariable("channel") String channel) {
        return ApiResponse.ok(AppVersionWebAssembler.toPolicyView(platform, channel,
                appService.getPolicy(platform, channel)));
    }

    /**
     * 保存/更新策略（必须携带 lockVersion；无记录时为 0）
     *
     * @param platform 平台
     * @param channel  渠道
     * @param request  策略保存请求
     * @return 保存后的策略
     */
    @RequiresPermissions("mkt:cms:appVersion:edit")
    @PutMapping("/policies/{platform}/{channel}")
    public ApiResponse<Map<String, Object>> savePolicy(
            @PathVariable("platform") String platform,
            @PathVariable("channel") String channel,
            @RequestBody AppVersionPolicySaveRequest request) {
        return ApiResponse.ok(AppVersionWebAssembler.toPolicyView(platform.trim(), channel.trim(),
                java.util.Optional.of(appService.savePolicy(platform, channel,
                        AppVersionWebAssembler.toPolicySaveCmd(request,
                                OperatorResolver.currentOperator())))));
    }

    /**
     * 操作记录检索（只读，按 operated_at DESC, id DESC）
     *
     * @param objectType 对象类型（APP_VERSION / POLICY，可选）
     * @param objectId   对象标识（可选）
     * @param action     动作（可选）
     * @param operator   操作人（精确匹配，可选）
     * @param startTime  开始时间（ISO-8601，闭区间，可选）
     * @param endTime    结束时间（ISO-8601，闭区间，可选）
     * @param pageNum    页码（默认 1）
     * @param pageSize   页大小（默认 10，1～100）
     * @return 操作记录分页列表
     */
    @RequiresPermissions("mkt:cms:appVersion:history")
    @GetMapping("/operation-logs")
    public ApiResponse<PageResult<Map<String, Object>>> operationLogs(
            @RequestParam(value = "objectType", required = false) String objectType,
            @RequestParam(value = "objectId", required = false) String objectId,
            @RequestParam(value = "action", required = false) String action,
            @RequestParam(value = "operator", required = false) String operator,
            @RequestParam(value = "startTime", required = false) Instant startTime,
            @RequestParam(value = "endTime", required = false) Instant endTime,
            @RequestParam(value = "pageNum", required = false) Integer pageNum,
            @RequestParam(value = "pageSize", required = false) Integer pageSize) {
        int page = AppVersionGuard.pageNum(pageNum);
        int size = AppVersionGuard.pageSize(pageSize);
        AppVersionOperationSearchCriteria criteria = AppVersionOperationSearchCriteria.builder()
                .objectType(AppVersionWebAssembler.parseObjectType(objectType))
                .objectId(objectId)
                .action(AppVersionWebAssembler.parseAction(action))
                .operator(operator)
                .startTime(startTime)
                .endTime(endTime)
                .build();
        PageHelper.startPage(page, size);
        try {
            List<Map<String, Object>> list = PageUtil.convert(appService.operationLogs(criteria),
                    AppVersionWebAssembler::toOperationLogView);
            return ApiResponse.ok(getPageResult(list));
        } finally {
            PageHelper.clearPage();
        }
    }
}
