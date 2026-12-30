package net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 新增 App 版本命令。
 *
 * @author hwyz_leo
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class AppVersionCreateCmd {

    private String platform;

    private String channel;

    private String versionName;

    private String buildNumber;

    private String updateType;

    private Map<String, Object> releaseNotes;

    private String storeUrl;

    private Map<String, Object> ext;

    private String operator;
}
