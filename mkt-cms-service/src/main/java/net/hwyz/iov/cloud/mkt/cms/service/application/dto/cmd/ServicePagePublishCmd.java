package net.hwyz.iov.cloud.mkt.cms.service.application.dto.cmd;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * 服务页发布命令。
 *
 * @author hwyz_leo
 */
@Getter
@Builder
public class ServicePagePublishCmd {

    private final String pageCode;

    private final String requestId;

    private final String expectedReleaseId;

    private final Integer lockVersion;

    private final String publishType;

    private final Instant effectiveAt;

    private final Instant expireAt;

    private final String operator;
}
