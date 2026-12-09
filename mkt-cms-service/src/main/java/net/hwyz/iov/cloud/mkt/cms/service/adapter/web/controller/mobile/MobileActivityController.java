package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mobile;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.framework.common.bean.PageResult;
import net.hwyz.iov.cloud.framework.web.controller.BaseController;
import net.hwyz.iov.cloud.framework.web.util.PageUtil;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler.ActivityWebAssembler;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ActivityPhase;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;

/**
 * 活动手机只读 API。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.5 / D-026：列表只含未结束已发布活动（默认含未开始），详情对已结束可读；
 * 响应含实时互动计数，因此不使用 ETag/304，统一 {@code Cache-Control: no-cache}。
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mobile/activity/v1")
public class MobileActivityController extends BaseController {

    private final ActivityAppService activityAppService;

    /**
     * 活动列表（物理分页，仅已发布且未结束）
     *
     * @param phase    展示状态筛选（UPCOMING / ONGOING；ENDED 返回空列表）
     * @param response HTTP 响应（写入 no-cache）
     * @return 活动分页列表
     */
    @GetMapping("/activities")
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @RequestParam(value = "phase", required = false) String phase,
            HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
        startPage();
        List<Map<String, Object>> list = PageUtil.convert(
                activityAppService.mobileList(ActivityPhase.parseNullable(phase)),
                view -> ActivityWebAssembler.toMobileView(view, false));
        return ApiResponse.ok(getPageResult(list));
    }

    /**
     * 活动详情（已发布即可读，含已结束；未发布/已下线返回 105019）
     *
     * @param activityId 活动标识
     * @param response   HTTP 响应（写入 no-cache，不使用 ETag）
     * @return 活动详情
     */
    @GetMapping("/activities/{activityId}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("activityId") String activityId,
                                                  HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
        return ApiResponse.ok(ActivityWebAssembler.toMobileView(
                activityAppService.mobileDetail(activityId), true));
    }
}
