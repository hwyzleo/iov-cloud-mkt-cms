package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionAction;
import net.hwyz.iov.cloud.mkt.cms.service.common.enums.AppVersionObjectType;

import java.time.Instant;

/**
 * App 版本管理操作记录检索条件。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppVersionOperationSearchCriteria {

    private AppVersionObjectType objectType;

    private String objectId;

    private AppVersionAction action;

    private String operator;

    private Instant startTime;

    private Instant endTime;
}
