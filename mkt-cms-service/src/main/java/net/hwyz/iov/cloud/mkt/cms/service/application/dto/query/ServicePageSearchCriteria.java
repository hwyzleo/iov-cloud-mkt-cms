package net.hwyz.iov.cloud.mkt.cms.service.application.dto.query;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 服务页发布历史检索条件（物理分页由调用方 PageHelper 提供）。
 *
 * @author hwyz_leo
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServicePageSearchCriteria {

    private String pageCode;

    private String status;
}
