package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.service;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler.ActivityWebAssembler;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ActivityAppService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 活动互动目标只读服务接口（供 mkt-comm 写入前校验）。
 * <p>
 * MKT-CMS-DSN-CR-008 §21.6 / AC-108：
 * <ul>
 *   <li>路径与 mkt-comm {@code CmsActivityTargetClient} 对齐为 {@code /api/service/content/v1}；</li>
 *   <li>只读、无副作用、不走统一 {@code ApiResponse} 信封；开机埋点/异常由调用方 fail-closed 处理；</li>
 *   <li>{@code interactable = 已发布 && 未下线 && 对应开关为开}，与时间窗无关；</li>
 *   <li>不返回正文、草稿或任何互动明细。</li>
 * </ul>
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/service/content/v1")
public class ServiceActivityInteractionController {

    private final ActivityAppService activityAppService;

    /**
     * 活动互动目标状态
     *
     * @param activityId 活动标识
     * @return {activityId, exists, interactable, commentable, likeable, status, startAt, endAt}
     */
    @GetMapping("/activity-interaction-targets/{activityId}")
    public Map<String, Object> targetStatus(@PathVariable("activityId") String activityId) {
        return ActivityWebAssembler.toTargetStatusView(activityAppService.targetStatus(activityId));
    }
}
