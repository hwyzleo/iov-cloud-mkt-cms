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
 * App 版本记录持久化对象。
 *
 * @author hwyz_leo
 */
@Data
@TableName("cms_app_version")
public class AppVersionPo implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("version_id")
    private String versionId;

    @TableField("platform")
    private String platform;

    @TableField("channel")
    private String channel;

    @TableField("version_name")
    private String versionName;

    @TableField("build_number")
    private String buildNumber;

    @TableField("release_notes_json")
    private String releaseNotesJson;

    @TableField("store_url")
    private String storeUrl;

    @TableField("update_type")
    private String updateType;

    @TableField("channel_confirmed")
    private Boolean channelConfirmed;

    @TableField("channel_confirmed_by")
    private String channelConfirmedBy;

    @TableField(value = "channel_confirmed_at", jdbcType = JdbcType.TIMESTAMP, typeHandler = UtcInstantTypeHandler.class)
    private Instant channelConfirmedAt;

    @TableField("status")
    private String status;

    @TableField("published_by")
    private String publishedBy;

    @TableField(value = "published_at", jdbcType = JdbcType.TIMESTAMP, typeHandler = UtcInstantTypeHandler.class)
    private Instant publishedAt;

    @TableField("disabled_by")
    private String disabledBy;

    @TableField(value = "disabled_at", jdbcType = JdbcType.TIMESTAMP, typeHandler = UtcInstantTypeHandler.class)
    private Instant disabledAt;

    @TableField("ext_json")
    private String extJson;

    @TableField("lock_version")
    private Integer lockVersion;

    @TableField("create_by")
    private String createBy;

    @TableField(value = "create_time", jdbcType = JdbcType.TIMESTAMP, typeHandler = UtcInstantTypeHandler.class)
    private Instant createTime;

    @TableField("modify_by")
    private String modifyBy;

    @TableField(value = "modify_time", jdbcType = JdbcType.TIMESTAMP, typeHandler = UtcInstantTypeHandler.class)
    private Instant modifyTime;
}
