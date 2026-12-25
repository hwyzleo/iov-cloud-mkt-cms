package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.ServicePagePo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 服务页页面版本 Mapper。
 *
 * @author hwyz_leo
 */
@Mapper
public interface ServicePageMapper extends BaseMapper<ServicePagePo> {
}
