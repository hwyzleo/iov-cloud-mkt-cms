package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 活动发布请求。
 *
 * @author hwyz_leo
 */
@Data
public class ActivityPublishRequest {

    @NotBlank(message = "requestId 不能为空")
    private String requestId;

    /**
     * 发布前提：读取到的当前发布修订标识；首次发布显式传 null
     */
    private String expectedCurrentRevisionId;

    @NotNull(message = "乐观锁版本不能为空")
    private Integer lockVersion;
}
