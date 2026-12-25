package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 服务页图标请求。
 *
 * @author hwyz_leo
 */
@Data
public class ServiceIconRequest {

    @NotBlank(message = "图标类型不能为空")
    private String kind;

    @NotBlank(message = "图标值不能为空")
    private String value;
}
