package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

/**
 * 探索页跳转目标请求（判别联合）。
 *
 * @author hwyz_leo
 */
@Data
public class ExploreTargetRequest {

    /**
     * ARTICLE / CARD / ACTIVITY / H5 / NATIVE
     */
    @NotBlank(message = "跳转类型不能为空")
    private String type;

    /**
     * ARTICLE 目标文章标识
     */
    private String articleId;

    /**
     * CARD 目标卡片标识
     */
    private String cardId;

    /**
     * ACTIVITY 目标活动标识（MKT-CMS-DSN-CR-008）
     */
    private String activityId;

    /**
     * ARTICLE / CARD 目标修订标识
     */
    private String revisionId;

    /**
     * H5 目标 URL
     */
    private String url;

    /**
     * NATIVE 路由编码
     */
    private String routeCode;

    /**
     * NATIVE 受控参数
     */
    private Map<String, String> params;
}
