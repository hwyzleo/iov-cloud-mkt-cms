package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

/**
 * 服务页条目跳转目标请求（NATIVE / H5 / NONE）。
 *
 * @author hwyz_leo
 */
@Data
public class ServiceTargetRequest {

    @NotBlank(message = "目标类型不能为空")
    private String type;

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
