package net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 保存 App 版本更新策略命令。
 *
 * @author hwyz_leo
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppVersionPolicySaveCmd {

    private String minSupportedVersion;

    private Boolean enabled;

    private Integer lockVersion;

    private Map<String, Object> ext;

    private String operator;
}
