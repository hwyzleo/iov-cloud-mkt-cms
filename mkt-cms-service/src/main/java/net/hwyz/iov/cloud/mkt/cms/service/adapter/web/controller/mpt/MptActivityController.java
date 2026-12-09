package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.framework.common.bean.PageResult;
import net.hwyz.iov.cloud.framework.security.annotation.RequiresPermissions;
import net.hwyz.iov.cloud.framework.web.controller.BaseController;
import net.hwyz.iov.cloud.framework.web.util.PageUtil;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler.ActivityWebAssembler;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.support.OperatorResolver;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ActivityPublishRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ActivityRequest;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityAppService;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityMetadataAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ActivitySearchCriteria;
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
 * 活动管理 API（营销管理 → 内容管理 → 活动管理）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.4 / D-025：权限码 mkt:cms:activity:query / add / edit / publish / offline；
 * 检索使用数据库物理分页并返回 total，列表不返回富文本正文。
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mpt/activity/v1")
public class MptActivityController extends BaseController {

    private final ActivityAppService activityAppService;
    private final ActivityMetadataAppService metadataAppService;

    /**
     * 活动物理分页检索（列表不含正文）
     *
     * @param keyword   标题/摘要/地区模糊
     * @param region    地区模糊
     * @param status    根状态
     * @param phase     展示状态
     * @param startFrom 开始时间下界
     * @param startTo   开始时间上界
     * @return 活动分页列表
     */
    @RequiresPermissions("mkt:cms:activity:query")
    @GetMapping("/activities/list")
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "region", required = false) String region,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "phase", required = false) String phase,
            @RequestParam(value = "startFrom", required = false) Instant startFrom,
            @RequestParam(value = "startTo", required = false) Instant startTo) {
        startPage();
        List<Map<String, Object>> list = PageUtil.convert(activityAppService.search(
                        ActivitySearchCriteria.builder()
                                .keyword(keyword)
                                .region(region)
                                .status(status)
                                .phase(ActivityPhase.parseNullable(phase))
                                .startFrom(startFrom)
                                .startTo(startTo)
                                .build()),
                ActivityWebAssembler::toListView);
        return ApiResponse.ok(getPageResult(list));
    }

    /**
     * 新建活动草稿
     *
     * @param request 新建请求
     * @return 活动详情
     */
    @RequiresPermissions("mkt:cms:activity:add")
    @PostMapping("/activities")
    public ApiResponse<Map<String, Object>> create(@RequestBody @Valid ActivityRequest request) {
        return ApiResponse.ok(ActivityWebAssembler.toView(activityAppService.create(
                ActivityWebAssembler.toCmd(null, request, OperatorResolver.currentOperator()))));
    }

    /**
     * 活动详情（含草稿与当前发布修订、正文）
     *
     * @param activityId 活动标识
     * @return 活动详情
     */
    @RequiresPermissions("mkt:cms:activity:query")
    @GetMapping("/activities/{activityId}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("activityId") String activityId) {
        return ApiResponse.ok(ActivityWebAssembler.toView(activityAppService.view(activityId)));
    }

    /**
     * 保存活动草稿
     *
     * @param activityId 活动标识
     * @param request    修改请求（必须携带 lockVersion）
     * @return 活动详情
     */
    @RequiresPermissions("mkt:cms:activity:edit")
    @PutMapping("/activities/{activityId}")
    public ApiResponse<Map<String, Object>> update(@PathVariable("activityId") String activityId,
                                                  @RequestBody @Valid ActivityRequest request) {
        return ApiResponse.ok(ActivityWebAssembler.toView(activityAppService.update(
                ActivityWebAssembler.toCmd(activityId, request, OperatorResolver.currentOperator()))));
    }

    /**
     * 发布活动草稿
     *
     * @param activityId 活动标识
     * @param request    发布请求（requestId + expectedCurrentRevisionId + lockVersion）
     * @return 活动详情
     */
    @RequiresPermissions("mkt:cms:activity:publish")
    @PostMapping("/activities/{activityId}/action/publish")
    public ApiResponse<Map<String, Object>> publish(@PathVariable("activityId") String activityId,
                                                    @RequestBody @Valid ActivityPublishRequest request) {
        return ApiResponse.ok(ActivityWebAssembler.toView(activityAppService.publish(
                ActivityWebAssembler.toPublishCmd(activityId, request, OperatorResolver.currentOperator()))));
    }

    /**
     * 立即下线活动
     *
     * @param activityId  活动标识
     * @param lockVersion 期望乐观锁版本
     * @return 活动详情
     */
    @RequiresPermissions("mkt:cms:activity:offline")
    @PostMapping("/activities/{activityId}/action/offline")
    public ApiResponse<Map<String, Object>> offline(@PathVariable("activityId") String activityId,
                                                    @RequestParam("lockVersion") Integer lockVersion) {
        return ApiResponse.ok(ActivityWebAssembler.toView(activityAppService.offline(
                activityId, lockVersion, OperatorResolver.currentOperator())));
    }

    /**
     * 活动元数据（上限、枚举与可配置目标类型）
     *
     * @return 元数据
     */
    @RequiresPermissions("mkt:cms:activity:query")
    @GetMapping("/activity-metadata")
    public ApiResponse<Map<String, Object>> metadata() {
        return ApiResponse.ok(metadataAppService.metadata());
    }
}
