package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import lombok.Data;

import java.util.Map;

/**
 * App 版本更新策略保存请求。
 *
 * @author hwyz_leo
 */
@Data
public class AppVersionPolicySaveRequest {

    private String minSupportedVersion;

    private Boolean enabled;

    private Integer lockVersion;

    private Map<String, Object> ext;
}
