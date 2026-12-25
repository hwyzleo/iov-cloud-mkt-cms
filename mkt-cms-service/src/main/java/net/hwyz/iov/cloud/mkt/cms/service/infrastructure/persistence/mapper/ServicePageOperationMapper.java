package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePageOperationPo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 服务页操作留痕 Mapper。
 *
 * @author hwyz_leo
 */
@Mapper
public interface ServicePageOperationMapper extends BaseMapper<ServicePageOperationPo> {
}
