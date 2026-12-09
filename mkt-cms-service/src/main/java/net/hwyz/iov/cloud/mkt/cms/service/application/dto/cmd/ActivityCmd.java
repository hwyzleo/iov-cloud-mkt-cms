package net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ExploreImage;

import java.time.Instant;
import java.util.List;

/**
 * 活动草稿命令（新增 / 修改）。
 *
 * @author hwyz_leo
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityCmd {

    /**
     * 活动标识（修改时必填）
     */
    private String activityId;

    private String title;

    /**
     * 可选摘要（≤200）
     */
    private String summary;

    private String regionText;

    private Instant startAt;

    private Instant endAt;

    /**
     * 是否允许评论（缺省 true）
     */
    private Boolean commentable;

    /**
     * 是否允许点赞（缺省 true）
     */
    private Boolean likeable;

    /**
     * 安全 HTML 原文（服务端清洗后保存）
     */
    private String body;

    /**
     * 有序封面图集（1～9，首图为封面）
     */
    private List<ExploreImage> images;

    /**
     * 乐观锁版本（修改时必填）
     */
    private Integer lockVersion;

    private String operator;
}
