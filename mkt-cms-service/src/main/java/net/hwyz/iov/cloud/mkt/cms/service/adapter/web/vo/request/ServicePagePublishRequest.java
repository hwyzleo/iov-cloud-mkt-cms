package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;

/**
 * 服务页发布请求（立即/定时发布）。
 *
 * @author hwyz_leo
 */
@Data
public class ServicePagePublishRequest {

    @NotBlank(message = "requestId 不能为空")
    private String requestId;

    /**
     * 发布前提：读取到的当前版本；首次发布显式传 null
     */
    private String expectedReleaseId;

    @NotNull(message = "lockVersion 不能为空")
    private Integer lockVersion;

    @NotBlank(message = "发布类型不能为空")
    private String publishType;

    private Instant effectiveAt;

    private Instant expireAt;
}
