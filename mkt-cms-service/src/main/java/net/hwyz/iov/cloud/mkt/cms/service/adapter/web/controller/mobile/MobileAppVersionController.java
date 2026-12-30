package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mobile;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.AppVersionCheckAppService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 移动端 App 版本匿名检查只读 API。
 * <p>
 * MKT-CMS-DSN-CR-017 §7 / D-034：不读取/不要求任何用户身份，不写业务数据；
 * 响应统一 Cache-Control: no-store、不返回 ETag/304、忽略 If-None-Match；
 * 查询失败返回错误而非伪装无更新。
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mobile/app/version/v1")
public class MobileAppVersionController {

    private final AppVersionCheckAppService checkAppService;

    /**
     * 检查更新（匿名只读）
     *
     * @param platform       平台（必填，首版 IOS）
     * @param channel        渠道（必填，首版 APP_STORE）
     * @param currentVersion 当前版本（必填，三段数字版本号）
     * @param buildNumber    当前构建号（可选，仅展示/诊断，不参与比较）
     * @param response       HTTP 响应（写入 no-store）
     * @return 检查结果
     */
    @GetMapping("/check")
    public ApiResponse<Map<String, Object>> check(
            @RequestParam("platform") String platform,
            @RequestParam("channel") String channel,
            @RequestParam("currentVersion") String currentVersion,
            @RequestParam(value = "buildNumber", required = false) String buildNumber,
            HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return ApiResponse.ok(checkAppService.check(platform, channel, currentVersion, buildNumber));
    }
}
