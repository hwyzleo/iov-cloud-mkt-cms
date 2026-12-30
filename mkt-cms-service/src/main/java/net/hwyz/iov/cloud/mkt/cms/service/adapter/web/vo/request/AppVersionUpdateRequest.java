package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import lombok.Data;

import java.util.Map;

/**
 * App 版本编辑请求（platform/channel/versionName 仅用于不可变校验，不同则拒绝）。
 *
 * @author hwyz_leo
 */
@Data
public class AppVersionUpdateRequest {

    private Integer lockVersion;

    private String buildNumber;

    private String updateType;

    private Map<String, Object> releaseNotes;

    private String storeUrl;

    private Map<String, Object> ext;

    private String platform;

    private String channel;

    private String versionName;
}
