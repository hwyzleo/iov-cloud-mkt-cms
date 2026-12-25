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
 * 服务页页面条目持久化对象。
 *
 * @author hwyz_leo
 */
@Data
@TableName("cms_service_page_item")
public class ServicePageItemPo implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("item_id")
    private String itemId;

    @TableField("component_id")
    private String componentId;

    @TableField("entry_key")
    private String entryKey;

    @TableField("title_key")
    private String titleKey;

    @TableField("subtitle_key")
    private String subtitleKey;

    @TableField("icon_kind")
    private String iconKind;

    @TableField("icon_value")
    private String iconValue;

    @TableField("target_type")
    private String targetType;

    @TableField("target_ref")
    private String targetRef;

    @TableField("target_params_json")
    private String targetParamsJson;

    @TableField("badge")
    private String badge;

    @TableField("login_required")
    private Boolean loginRequired;

    @TableField("conditions_json")
    private String conditionsJson;

    @TableField("sort_no")
    private Integer sortNo;

    @TableField("display_snapshot")
    private String displaySnapshot;

    @TableField("content_hash")
    private String contentHash;

    @TableField("create_by")
    private String createBy;

    @TableField(value = "create_time", jdbcType = JdbcType.TIMESTAMP, typeHandler = UtcInstantTypeHandler.class)
    private Instant createTime;

    @TableField("modify_by")
    private String modifyBy;

    @TableField(value = "modify_time", jdbcType = JdbcType.TIMESTAMP, typeHandler = UtcInstantTypeHandler.class)
    private Instant modifyTime;
}
