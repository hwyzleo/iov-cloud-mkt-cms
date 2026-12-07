package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.framework.common.bean.PageResult;
import net.hwyz.iov.cloud.framework.security.annotation.RequiresPermissions;
import net.hwyz.iov.cloud.framework.web.controller.BaseController;
import net.hwyz.iov.cloud.framework.web.util.PageUtil;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.assembler.ExploreWebAssembler;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.support.OperatorResolver;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ExploreContentPublishRequest;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ExploreCardRequest;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ExploreCardAppService;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreContentSearchCriteria;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 探索页卡片管理（有序文章条目与四类跳转目标）。
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mpt/explore/v1/cards")
public class MptExploreCardController extends BaseController {

    private final ExploreCardAppService cardAppService;

    /**
     * 卡片物理分页检索
     *
     * @param status  根实体状态
     * @param keyword 名称模糊
     * @return 卡片分页列表
     */
    @RequiresPermissions("mkt:cms:explore:query")
    @GetMapping("/list")
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "keyword", required = false) String keyword) {
        startPage();
        List<Map<String, Object>> list = PageUtil.convert(cardAppService.search(
                        ExploreContentSearchCriteria.builder()
                                .status(status)
                                .keyword(keyword)
                                .build()),
                ExploreWebAssembler::toCardListView);
        return ApiResponse.ok(getPageResult(list));
    }

    /**
     * 新建卡片草稿
     *
     * @param request 新建请求
     * @return 卡片详情
     */
    @RequiresPermissions("mkt:cms:explore:add")
    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestBody @Valid ExploreCardRequest request) {
        return ApiResponse.ok(ExploreWebAssembler.toCardView(cardAppService.create(
                ExploreWebAssembler.toCmd(null, request, OperatorResolver.currentOperator()))));
    }

    /**
     * 查询卡片详情
     *
     * @param cardId 卡片标识
     * @return 卡片详情
     */
    @RequiresPermissions("mkt:cms:explore:query")
    @GetMapping("/{cardId}")
    public ApiResponse<Map<String, Object>> get(@PathVariable("cardId") String cardId) {
        return ApiResponse.ok(ExploreWebAssembler.toCardView(cardAppService.get(cardId)));
    }

    /**
     * 修改卡片（携带 lockVersion）
     *
     * @param cardId 卡片标识
     * @param request 修改请求
     * @return 卡片详情
     */
    @RequiresPermissions("mkt:cms:explore:edit")
    @PutMapping("/{cardId}")
    public ApiResponse<Map<String, Object>> update(@PathVariable("cardId") String cardId,
                                                   @RequestBody @Valid ExploreCardRequest request) {
        return ApiResponse.ok(ExploreWebAssembler.toCardView(cardAppService.update(
                ExploreWebAssembler.toCmd(cardId, request, OperatorResolver.currentOperator()))));
    }

    /**
     * 发布指定草稿修订
     *
     * @param cardId 卡片标识
     * @param request 发布请求
     * @return 卡片详情
     */
    @RequiresPermissions("mkt:cms:explore:publish")
    @PostMapping("/{cardId}/action/publish")
    public ApiResponse<Map<String, Object>> publish(
            @PathVariable("cardId") String cardId,
            @RequestBody(required = false) ExploreContentPublishRequest request) {
        return ApiResponse.ok(ExploreWebAssembler.toCardView(cardAppService.publish(
                ExploreWebAssembler.toContentPublishCmd(cardId, request, OperatorResolver.currentOperator()))));
    }

    /**
     * 立即下线卡片
     *
     * @param cardId 卡片标识
     * @return 卡片详情
     */
    @RequiresPermissions("mkt:cms:explore:offline")
    @PostMapping("/{cardId}/action/offline")
    public ApiResponse<Map<String, Object>> offline(@PathVariable("cardId") String cardId) {
        return ApiResponse.ok(ExploreWebAssembler.toCardView(cardAppService.offline(
                ExploreWebAssembler.toContentPublishCmd(cardId, null, OperatorResolver.currentOperator()))));
    }
}
