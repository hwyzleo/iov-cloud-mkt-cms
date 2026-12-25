package net.hwyz.iov.cloud.mkt.cms.service.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 服务页当前版本指针（page_code 主键单一指针）。
 *
 * @author hwyz_leo
 */
@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class ServicePageCurrent {

    private String pageCode;

    private String releaseId;

    private int lockVersion;

    private Instant updatedAt;
}
