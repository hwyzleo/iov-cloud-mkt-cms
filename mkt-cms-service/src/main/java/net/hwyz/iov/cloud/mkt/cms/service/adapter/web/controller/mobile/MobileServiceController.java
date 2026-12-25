package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mobile;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServiceMobileQueryAppService;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.ServiceComponentType;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServiceComponentView;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageView;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 服务页手机端只读 API。
 * <p>
 * MKT-CMS-DSN-CR-013 §27.5 / D-032：
 * <ul>
 *   <li>仅返回当前发布、未下线、当前生效且命中的版本；无当前有效页面返回 105025；</li>
 *   <li>静态配置响应 {@code Cache-Control: no-cache} + 命中 releaseId 派生 ETag（允许 304），
 *       Vary 声明命中上下文头避免跨身份/上下文复用；含动态数据组件时禁用 ETag/304（预留 seam）；</li>
 *   <li>匿名可读：无令牌请求匿名 200；过期/坏令牌由 SGW 返回 401，不降级匿名，CMS 不解析令牌；</li>
 *   <li>只读、不接收用户画像/推荐/定位参数，不产生用户行为写入。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mobile/service/v1")
public class MobileServiceController {

    private static final String NO_CACHE = "no-cache";

    /**
     * 缓存键必须包含命中上下文：身份与客户端上下文头均参与 Vary，不得跨身份/上下文复用
     */
    private static final String VARY_HEADERS = "X-Account-Id, X-User-Id, X-Device-Id, X-App-Version, "
            + "X-Client-Version, X-Client-Type, X-Client-Id, X-Region-Code";

    private final ServiceMobileQueryAppService mobileQueryAppService;

    /**
     * 服务页当前命中版本
     *
     * @param headers     SGW 透传/注入的客户端标准头与身份头
     * @param ifNoneMatch 条件请求 ETag
     * @return 服务页移动契约
     */
    @GetMapping("/pages/current")
    public ResponseEntity<ApiResponse<Map<String, Object>>> current(
            @RequestHeader Map<String, String> headers,
            @RequestHeader(value = "If-None-Match", required = false) String ifNoneMatch) {
        ServicePageView page = mobileQueryAppService.current(headers);
        if (hasDynamicComponent(page)) {
            // 预留给动态数据组件：此类页面内容实时变化，禁用 ETag/304，始终 200
            return ResponseEntity.ok()
                    .header("Cache-Control", NO_CACHE)
                    .header("Vary", VARY_HEADERS)
                    .body(ApiResponse.ok(page.toView()));
        }
        String etag = "\"" + page.getReleaseId() + "\"";
        if (etag.equals(ifNoneMatch)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .header("Cache-Control", NO_CACHE)
                    .header("Vary", VARY_HEADERS)
                    .eTag(page.getReleaseId())
                    .build();
        }
        return ResponseEntity.ok()
                .header("Cache-Control", NO_CACHE)
                .header("Vary", VARY_HEADERS)
                .eTag(page.getReleaseId())
                .body(ApiResponse.ok(page.toView()));
    }

    /**
     * 当前页是否包含动态数据组件（本期无动态组件，按枚举 dynamic 标记预留）
     *
     * @param page 页面视图
     * @return 是否含动态组件
     */
    private boolean hasDynamicComponent(ServicePageView page) {
        if (page.getComponents() == null) {
            return false;
        }
        for (ServiceComponentView component : page.getComponents()) {
            if (component.getType() == null) {
                continue;
            }
            try {
                if (ServiceComponentType.valueOf(component.getType()).dynamic()) {
                    return true;
                }
            } catch (IllegalArgumentException ignored) {
                // 未知组件类型由客户端忽略，不视为动态组件
            }
        }
        return false;
    }
}
