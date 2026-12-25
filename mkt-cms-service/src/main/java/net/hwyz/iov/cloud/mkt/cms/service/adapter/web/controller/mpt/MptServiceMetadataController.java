package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.controller.mpt;

import lombok.RequiredArgsConstructor;
import net.hwyz.iov.cloud.framework.common.bean.ApiResponse;
import net.hwyz.iov.cloud.framework.security.annotation.RequiresPermissions;
import net.hwyz.iov.cloud.mkt.cms.service.application.service.ServiceMetadataAppService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 服务页管理元数据（组件类型、白名单、条件维度与约束）。
 *
 * @author hwyz_leo
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/mpt/service/v1")
public class MptServiceMetadataController {

    private final ServiceMetadataAppService metadataAppService;

    /**
     * 服务页元数据
     *
     * @return 元数据
     */
    @RequiresPermissions("mkt:cms:service:query")
    @GetMapping("/service-metadata")
    public ApiResponse<Map<String, Object>> metadata() {
        return ApiResponse.ok(metadataAppService.metadata());
    }
}
