# ============================================================
# MKT-CMS 服务页编排子域建表（MKT-CMS-DSN-CR-013 §27.2 / D-032）
# Flyway 版本：V1.1.10
# 说明：
#   1) 独立命名空间 cms_service_*：页面草稿/不可变发布版本、组件、条目、当前指针、操作留痕；
#   2) 草稿版本 0 唯一；发布版本不可改删；当前版本由显式指针决定；
#   3) 定向/灰度优先级：targeting_json / conditions_json 受控 Schema，服务端求值，不下发手机端；
#   4) 时间列统一 DATETIME(3)，按 UTC 墙钟存储（会话 UTC，见 FW-MYSQL）；
#   5) 不修改历史迁移脚本，与探索页/协议/活动表无外键耦合。
# ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 服务页页面版本（版本 0 唯一草稿；>0 不可变发布版本）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_service_page` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `page_id` VARCHAR(64) NOT NULL COMMENT '页面/发布版本业务标识（草稿 sp_，发布版本 sr_）',
    `page_code` VARCHAR(32) NOT NULL DEFAULT 'SERVICE' COMMENT '固定页面编码 SERVICE（单页身份）',
    `page_version` INT NOT NULL COMMENT '版本：0 草稿；>0 发布版本',
    `status` VARCHAR(16) NOT NULL COMMENT '状态：DRAFT / SCHEDULED / PUBLISHED / EXPIRED / OFFLINE / CANCELED',
    `targeting_json` JSON DEFAULT NULL COMMENT '页面级定向/灰度条件（受控 Schema；空/NULL 为默认版本）',
    `content_hash` CHAR(64) DEFAULT NULL COMMENT '页面/发布版本内容 SHA-256',
    `effective_at` DATETIME(3) DEFAULT NULL COMMENT '生效时间（UTC）；立即发布为空',
    `expire_at` DATETIME(3) DEFAULT NULL COMMENT '到期时间（UTC）；空表示不到期',
    `request_id` VARCHAR(64) DEFAULT NULL COMMENT '幂等请求标识（草稿为空）',
    `request_hash` CHAR(64) DEFAULT NULL COMMENT '规范化发布命令 SHA-256',
    `expected_release_id` VARCHAR(64) DEFAULT NULL COMMENT '发布前提：期望的当前版本标识',
    `published_by` VARCHAR(64) DEFAULT NULL COMMENT '发布/调度操作人',
    `published_at` DATETIME(3) DEFAULT NULL COMMENT '发布时间（UTC）',
    `offline_at` DATETIME(3) DEFAULT NULL COMMENT '下线时间（UTC）',
    `lock_version` INT NOT NULL DEFAULT 0 COMMENT '草稿乐观锁版本；发布版本固定 0',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_service_page_id` (`page_id`),
    UNIQUE KEY `uk_service_page_code_version` (`page_code`, `page_version`),
    UNIQUE KEY `uk_service_page_request_id` (`request_id`),
    KEY `idx_service_page_status` (`page_code`, `status`),
    KEY `idx_service_page_schedule` (`status`, `effective_at`),
    KEY `idx_service_page_expire` (`status`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务页页面版本表（草稿/不可变发布版本）';

-- ------------------------------------------------------------
-- 服务页页面组件（受控类型与配置；conditions_json 仅服务端求值）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_service_page_component` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `component_id` VARCHAR(64) NOT NULL COMMENT '组件业务标识',
    `page_id` VARCHAR(64) NOT NULL COMMENT '页面业务标识',
    `component_type` VARCHAR(32) NOT NULL COMMENT '组件类型：SERVICE_GRID / SERVICE_BANNER / SERVICE_NOTICE',
    `sort_no` INT NOT NULL COMMENT '组件显式排序',
    `config_json` JSON DEFAULT NULL COMMENT '组件受控配置（titleKey/style/columns/intervalSeconds/bodyKey/props）',
    `conditions_json` JSON DEFAULT NULL COMMENT '服务端求值条件（不下发手机端）',
    `content_hash` CHAR(64) DEFAULT NULL COMMENT '组件内容 SHA-256',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_service_component_id` (`component_id`),
    UNIQUE KEY `uk_service_component_page_sort` (`page_id`, `sort_no`),
    KEY `idx_service_component_page` (`page_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务页页面组件表';

-- ------------------------------------------------------------
-- 服务页页面条目（发布版本条目不可改删；展示快照固定 Schema）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_service_page_item` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `item_id` VARCHAR(64) NOT NULL COMMENT '条目业务标识',
    `component_id` VARCHAR(64) NOT NULL COMMENT '组件业务标识',
    `entry_key` VARCHAR(64) NOT NULL COMMENT '稳定入口 key（页内稳定，可跨组件复用）',
    `title_key` VARCHAR(64) DEFAULT NULL COMMENT '标题文案 key',
    `subtitle_key` VARCHAR(64) DEFAULT NULL COMMENT '副标题文案 key',
    `icon_kind` VARCHAR(16) DEFAULT NULL COMMENT '图标类型：RESOURCE_KEY / IMAGE_URL',
    `icon_value` VARCHAR(1024) DEFAULT NULL COMMENT '图标资源 key 或 HTTPS CDN URL',
    `target_type` VARCHAR(16) DEFAULT NULL COMMENT '跳转目标类型：NATIVE / H5 / NONE',
    `target_ref` VARCHAR(1024) DEFAULT NULL COMMENT '目标引用：H5 URL 或 NATIVE routeCode',
    `target_params_json` JSON DEFAULT NULL COMMENT 'NATIVE 受控参数（字符串键值）',
    `badge` VARCHAR(64) DEFAULT NULL COMMENT '角标文案',
    `login_required` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否要求登录：0 否 1 是',
    `conditions_json` JSON DEFAULT NULL COMMENT '服务端求值条件（不下发手机端）',
    `sort_no` INT NOT NULL COMMENT '组件内条目顺序',
    `display_snapshot` JSON DEFAULT NULL COMMENT '物化展示快照（固定受控 Schema）',
    `content_hash` CHAR(64) DEFAULT NULL COMMENT '条目内容 SHA-256',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_service_item_id` (`item_id`),
    UNIQUE KEY `uk_service_item_component_sort` (`component_id`, `sort_no`),
    KEY `idx_service_item_cursor` (`component_id`, `sort_no`, `item_id`),
    KEY `idx_service_item_entry_key` (`entry_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务页页面条目表';

-- ------------------------------------------------------------
-- 服务页当前版本指针（单页单一指针）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_service_page_current` (
    `page_code` VARCHAR(32) NOT NULL COMMENT '页面编码（SERVICE）',
    `release_id` VARCHAR(64) DEFAULT NULL COMMENT '当前生效发布版本标识；NULL 表示无当前版本',
    `lock_version` INT NOT NULL DEFAULT 0 COMMENT '指针版本',
    `updated_at` DATETIME(3) NOT NULL COMMENT '更新时间（UTC）',
    PRIMARY KEY (`page_code`),
    KEY `idx_service_current_release` (`release_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务页当前版本指针表';

-- ------------------------------------------------------------
-- 服务页操作留痕（成功操作与业务同事务；不存正文/敏感信息）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_service_page_operation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `operation_id` VARCHAR(64) NOT NULL COMMENT '操作标识',
    `object_type` VARCHAR(32) NOT NULL COMMENT '对象类型：SERVICE_PAGE',
    `object_id` VARCHAR(64) NOT NULL COMMENT '对象业务标识',
    `action` VARCHAR(32) NOT NULL COMMENT '动作',
    `operator` VARCHAR(64) NOT NULL COMMENT '操作人（安全上下文或固定调度身份）',
    `operated_at` DATETIME(3) NOT NULL COMMENT '操作时间（UTC）',
    `result` VARCHAR(16) NOT NULL COMMENT '结果：SUCCESS',
    `request_id` VARCHAR(64) DEFAULT NULL COMMENT '关联幂等请求标识',
    `trace_id` VARCHAR(64) DEFAULT NULL COMMENT '链路追踪 ID',
    `detail` VARCHAR(1024) DEFAULT NULL COMMENT '受控摘要（不得包含正文与敏感个人信息）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_service_operation_id` (`operation_id`),
    KEY `idx_service_operation_object` (`object_type`, `object_id`),
    KEY `idx_service_operation_time` (`operated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务页操作留痕表';
