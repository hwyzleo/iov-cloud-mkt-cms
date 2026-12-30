package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionObjectType;

import java.time.Instant;

/**
 * App 版本管理操作留痕（cms_app_version_operation_log）。
 * <p>
 * MKT-CMS-DSN-CR-017 §3.3 / §9：成功操作与业务同事务写入，只追加不修改；
 * 快照保存关键业务字段，不含 IP/令牌等敏感信息。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class AppVersionOperationLog {

    private Long id;

    private String logId;

    private AppVersionObjectType objectType;

    private String objectId;

    private AppVersionAction action;

    private String operator;

    private Instant operatedAt;

    private String beforeStatus;

    private String afterStatus;

    private String beforeSnapshot;

    private String afterSnapshot;

    private String traceId;
}
