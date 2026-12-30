package net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 编辑 App 版本命令（platform/channel/versionName 创建后不可变）。
 *
 * @author hwyz_leo
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class AppVersionUpdateCmd {

    private Integer lockVersion;

    private String buildNumber;

    private String updateType;

    private Map<String, Object> releaseNotes;

    private String storeUrl;

    private Map<String, Object> ext;

    /**
     * 可选传入，仅用于不可变校验（传入且与现值不同返回 105031）
     */
    private String platform;

    private String channel;

    private String versionName;

    private String operator;
}
