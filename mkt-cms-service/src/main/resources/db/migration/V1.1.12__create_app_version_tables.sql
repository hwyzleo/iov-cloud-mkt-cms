# ============================================================
# MKT-CMS App 版本管理子域（MKT-CMS-DSN-CR-017 §3 / D-034）
# Flyway 版本：V1.1.12
# 说明：
#   1) 纯新增 3 张 cms_app_version* 表：版本记录、平台+渠道更新策略、操作留痕；
#   2) 环境维度采用部署环境隔离，三张表均不设 environment 字段；
#   3) 模型预留 platform / channel / ext_json 扩展字段；首版仅 IOS / APP_STORE；
#   4) 版本与策略不做物理删除，操作日志只追加不修改；
#   5) 本脚本为纯新增，不改写 V1.0.0～V1.1.11 历史脚本。
# ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- App版本记录表（版本标识 platform/channel/versionName 创建后不可变）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_app_version` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `version_id` VARCHAR(64) NOT NULL COMMENT '版本业务标识（av_）',
    `platform` VARCHAR(16) NOT NULL COMMENT '平台：IOS（首版）',
    `channel` VARCHAR(32) NOT NULL COMMENT '渠道：APP_STORE（首版）',
    `version_name` VARCHAR(32) NOT NULL COMMENT '版本号 versionName，三段数字',
    `build_number` VARCHAR(64) NOT NULL COMMENT '构建号，仅展示/记录，不参与比较',
    `release_notes_json` JSON NOT NULL COMMENT '更新说明多语言 JSON：{"zh-CN":"..."}；首版 zh-CN 必填',
    `store_url` VARCHAR(1024) NOT NULL COMMENT '应用商店地址，HTTPS 绝对 URL',
    `update_type` VARCHAR(16) NOT NULL DEFAULT 'OPTIONAL' COMMENT '更新类型：OPTIONAL / FORCE',
    `channel_confirmed` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '渠道已确认可下载：0 否 1 是',
    `channel_confirmed_by` VARCHAR(64) DEFAULT NULL COMMENT '渠道确认人',
    `channel_confirmed_at` DATETIME(3) DEFAULT NULL COMMENT '渠道确认时间（UTC）',
    `status` VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT / PUBLISHED / DISABLED',
    `published_by` VARCHAR(64) DEFAULT NULL COMMENT '发布人',
    `published_at` DATETIME(3) DEFAULT NULL COMMENT '发布时间（UTC）',
    `disabled_by` VARCHAR(64) DEFAULT NULL COMMENT '停用人',
    `disabled_at` DATETIME(3) DEFAULT NULL COMMENT '停用时间（UTC）',
    `ext_json` JSON DEFAULT NULL COMMENT '扩展字段（预留，受控对象）',
    `lock_version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_app_version_id` (`version_id`),
    UNIQUE KEY `uk_app_version_platform_channel_name` (`platform`, `channel`, `version_name`),
    KEY `idx_app_version_lookup` (`platform`, `channel`, `status`),
    KEY `idx_app_version_created` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='App版本记录表';

-- ------------------------------------------------------------
-- App版本更新策略表（platform+channel 唯一）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_app_version_policy` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `policy_id` VARCHAR(64) NOT NULL COMMENT '策略业务标识（ap_）',
    `platform` VARCHAR(16) NOT NULL COMMENT '平台',
    `channel` VARCHAR(32) NOT NULL COMMENT '渠道',
    `min_supported_version` VARCHAR(32) DEFAULT NULL COMMENT '最低支持版本（三段数字）；空表示未配置',
    `enabled` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '策略是否启用：0 否 1 是',
    `ext_json` JSON DEFAULT NULL COMMENT '扩展字段（预留，受控对象）',
    `lock_version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_app_version_policy_id` (`policy_id`),
    UNIQUE KEY `uk_app_version_policy_platform_channel` (`platform`, `channel`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='App版本更新策略表（platform+channel）';

-- ------------------------------------------------------------
-- App版本管理操作记录表（成功操作与业务同事务；只追加不修改）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_app_version_operation_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `log_id` VARCHAR(64) NOT NULL COMMENT '日志业务标识（alog_）',
    `object_type` VARCHAR(32) NOT NULL COMMENT '对象类型：APP_VERSION / POLICY',
    `object_id` VARCHAR(64) NOT NULL COMMENT '对象业务标识（version_id 或 policy_id）',
    `action` VARCHAR(32) NOT NULL COMMENT '动作：CREATE/EDIT/CONFIRM_CHANNEL/PUBLISH/DISABLE/POLICY_UPDATE',
    `operator` VARCHAR(64) NOT NULL COMMENT '操作人',
    `operated_at` DATETIME(3) NOT NULL COMMENT '操作时间（UTC）',
    `before_status` VARCHAR(32) DEFAULT NULL COMMENT '操作前状态（版本 DRAFT/PUBLISHED/DISABLED；策略 ENABLED/DISABLED/ABSENT）',
    `after_status` VARCHAR(32) DEFAULT NULL COMMENT '操作后状态',
    `before_snapshot` JSON DEFAULT NULL COMMENT '操作前业务快照（不含敏感信息）',
    `after_snapshot` JSON DEFAULT NULL COMMENT '操作后业务快照（不含敏感信息）',
    `trace_id` VARCHAR(64) DEFAULT NULL COMMENT '链路追踪 ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_app_version_operation_log_id` (`log_id`),
    KEY `idx_app_version_operation_object` (`object_type`, `object_id`, `operated_at`),
    KEY `idx_app_version_operation_time` (`operated_at`),
    KEY `idx_app_version_operation_action` (`action`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='App版本管理操作记录表';
