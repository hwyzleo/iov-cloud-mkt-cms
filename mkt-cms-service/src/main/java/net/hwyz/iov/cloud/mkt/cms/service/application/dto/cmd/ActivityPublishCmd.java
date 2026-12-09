package net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 活动发布命令。
 *
 * @author hwyz_leo
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityPublishCmd {

    private String activityId;

    /**
     * 幂等请求标识
     */
    private String requestId;

    /**
     * 发布前提：期望的当前发布修订标识（首次发布为 null，字段本身必须出现）
     */
    private String expectedCurrentRevisionId;

    private Integer lockVersion;

    private String operator;
}
