package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ExploreImageRequest;

import java.time.Instant;
import java.util.List;

/**
 * 活动新建 / 修改请求。
 *
 * @author hwyz_leo
 */
@Data
public class ActivityRequest {

    @NotBlank(message = "活动标题不能为空")
    private String title;

    /**
     * 可选摘要（≤200）
     */
    private String summary;

    @NotBlank(message = "活动所在地区不能为空")
    private String regionText;

    @NotNull(message = "活动开始时间不能为空")
    private Instant startAt;

    @NotNull(message = "活动结束时间不能为空")
    private Instant endAt;

    /**
     * 是否允许评论（缺省 true）
     */
    private Boolean commentable;

    /**
     * 是否允许点赞（缺省 true）
     */
    private Boolean likeable;

    @NotBlank(message = "活动正文不能为空")
    private String body;

    /**
     * 有序封面图集（1～9，首图为封面）
     */
    private List<ExploreImageRequest> images;

    /**
     * 乐观锁版本（修改必填）
     */
    private Integer lockVersion;
}
