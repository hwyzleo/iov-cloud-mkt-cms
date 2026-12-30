package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request;

import lombok.Data;

import java.util.Map;

/**
 * App 版本新增请求。
 *
 * @author hwyz_leo
 */
@Data
public class AppVersionCreateRequest {

    private String platform;

    private String channel;

    private String versionName;

    private String buildNumber;

    private String updateType;

    private Map<String, Object> releaseNotes;

    private String storeUrl;

    private Map<String, Object> ext;
}
