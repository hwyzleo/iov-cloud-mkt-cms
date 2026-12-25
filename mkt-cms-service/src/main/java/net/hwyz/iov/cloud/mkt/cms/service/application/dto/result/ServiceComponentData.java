package net.hwyz.iov.cloud.mkt.cms.service.application.dto.result;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageComponent;
import net.hwyz.iov.cloud.mkt.cms.service.domain.model.ServicePageItem;

import java.util.List;

/**
 * 服务页组件与条目组装视图。
 *
 * @author hwyz_leo
 */
@Getter
@AllArgsConstructor
public class ServiceComponentData {

    private final ServicePageComponent component;

    private final List<ServicePageItem> items;
}
