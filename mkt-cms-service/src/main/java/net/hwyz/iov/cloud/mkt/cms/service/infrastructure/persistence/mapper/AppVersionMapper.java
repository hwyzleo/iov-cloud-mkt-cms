package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po.AppVersionPo;
import org.apache.ibatis.annotations.Mapper;

/**
 * AppVersion Mapper。
 *
 * @author hwyz_leo
 */
@Mapper
public interface AppVersionMapper extends BaseMapper<AppVersionPo> {
}
