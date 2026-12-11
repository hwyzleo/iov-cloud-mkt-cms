package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mobile;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.framework.security.util.SecurityUtils;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreSearchAppService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 探索页聚合搜索手机端只读 API。
 * <p>
 * MKT-CMS-DSN-CR-011 §25.1.2 / §25.1.4 / D-031：
 * <ul>
 *   <li>单一 C 端入口，服务端并行聚合「帖子 / 用户 / 话题 / 群组 / 活动」五域；</li>
 *   <li>分域独立分页，不承诺全局 total，综合 Tab 由端上拼接；</li>
 *   <li>与发布版本无关：不接收 {@code releaseId / componentId}，不写 ETag、不比对
 *       {@code If-None-Match}，始终 200 + {@code Cache-Control: no-cache}；</li>
 *   <li>允许匿名访问，不接收用户画像、定位、推荐参数；登录态仅由服务端读取安全上下文
 *       作为社区帖子域拉黑排除的 viewer，端上不可声明。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mobile/explore/v1")
public class MobileExploreSearchController {

    private static final String NO_CACHE = "no-cache";

    private final ExploreSearchAppService searchAppService;

    /**
     * 聚合搜索（五域分域分页；域不可用时该域 unavailable=true，整体 200）
     *
     * @param keyword        关键词（必填，trim 后 1~64）
     * @param postsPage      帖子域页码（可空，0 起）
     * @param postsSize      帖子域页大小（可空，缺省 10，上限 50）
     * @param usersPage      用户域页码（可空，0 起）
     * @param usersSize      用户域页大小（可空）
     * @param topicsPage     话题域页码（可空，0 起）
     * @param topicsSize     话题域页大小（可空）
     * @param groupsPage     群组域页码（可空，0 起）
     * @param groupsSize     群组域页大小（可空）
     * @param activitiesPage 活动域页码（可空，0 起）
     * @param activitiesSize 活动域页大小（可空）
     * @return 五域聚合结果
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Map<String, Object>>> search(
            @RequestParam("keyword") String keyword,
            @RequestParam(value = "postsPage", required = false) Integer postsPage,
            @RequestParam(value = "postsSize", required = false) Integer postsSize,
            @RequestParam(value = "usersPage", required = false) Integer usersPage,
            @RequestParam(value = "usersSize", required = false) Integer usersSize,
            @RequestParam(value = "topicsPage", required = false) Integer topicsPage,
            @RequestParam(value = "topicsSize", required = false) Integer topicsSize,
            @RequestParam(value = "groupsPage", required = false) Integer groupsPage,
            @RequestParam(value = "groupsSize", required = false) Integer groupsSize,
            @RequestParam(value = "activitiesPage", required = false) Integer activitiesPage,
            @RequestParam(value = "activitiesSize", required = false) Integer activitiesSize) {
        Map<String, Object> view = searchAppService.search(keyword,
                postsPage, postsSize, usersPage, usersSize, topicsPage, topicsSize,
                groupsPage, groupsSize, activitiesPage, activitiesSize, currentViewer());
        // MKT-CMS-DSN-CR-011 §25.1.4：结果实时且与发布版本无关，禁用 ETag/304，始终 200
        return ResponseEntity.ok()
                .header("Cache-Control", NO_CACHE)
                .body(ApiResponse.ok(view));
    }

    /**
     * 登录态查看者（匿名返回 null；仅用于社区帖子域双向拉黑排除，不参与个性化）
     *
     * @return userId 字符串，或 null
     */
    private String currentViewer() {
        Long userId = SecurityUtils.getUserId();
        return userId == null ? null : String.valueOf(userId);
    }
}
