package net.hwyz.iov.cloud.mkt.cms.service.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import net.hwyz.iov.cloud.framework.mysql.typehandler.UtcInstantTypeHandler;
import org.apache.ibatis.type.JdbcType;

import java.io.Serializable;
import java.time.Instant;

/**
 * 服务页当前版本指针持久化对象。
 *
 * @author hwyz_leo
 */
@Data
@TableName("cms_service_page_current")
public class ServicePageCurrentPo implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "page_code", type = IdType.INPUT)
    private String pageCode;

    @TableField("release_id")
    private String releaseId;

    @TableField("lock_version")
    private Integer lockVersion;

    @TableField(value = "updated_at", jdbcType = JdbcType.TIMESTAMP, typeHandler = UtcInstantTypeHandler.class)
    private Instant updatedAt;
}
