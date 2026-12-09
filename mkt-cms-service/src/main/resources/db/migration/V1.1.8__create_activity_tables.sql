# ============================================================
# MKT-CMS 活动内容子域（MKT-CMS-DSN-CR-008 §21 / D-023）
# Flyway 版本：V1.1.8
# 说明：
#   1) 新增 4 张 cms_activity* 表：根实体、不可变修订、封面图集、操作留痕；
#   2) 活动沿用「根实体 + 草稿/发布修订 + 当前指针 + 乐观锁 + requestId 幂等」模型；
#   3) 展示状态（UPCOMING / ONGOING / ENDED）由服务端时间实时推导，不落库、不引入调度任务；
#   4) 活动互动（评论/点赞/计数）由 mkt-comm 承载，本子域不落任何互动事实；
#   5) 本脚本为纯新增，不改写 V1.0.0～V1.1.7 历史脚本。
# ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 活动根实体（状态只由显式发布/下线改变；不保存正文）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_activity` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id` VARCHAR(64) NOT NULL COMMENT '活动业务标识（服务端生成）',
    `status` VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED' COMMENT '根状态：PUBLISHED 已发布 / OFFLINE 已下线',
    `draft_revision_id` VARCHAR(64) DEFAULT NULL COMMENT '当前可编辑草稿修订标识；空表示无草稿',
    `current_revision_id` VARCHAR(64) DEFAULT NULL COMMENT '当前已发布修订标识；手机只读此指针',
    `lock_version` BIGINT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_activity_id` (`activity_id`),
    KEY `idx_activity_status_time` (`status`, `modify_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动根实体表';

-- ------------------------------------------------------------
-- 活动修订（DRAFT 可改；PUBLISHED 不可改删）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_activity_revision` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `revision_id` VARCHAR(64) NOT NULL COMMENT '修订业务标识（服务端生成）',
    `activity_id` VARCHAR(64) NOT NULL COMMENT '所属活动标识',
    `revision_no` INT NOT NULL COMMENT '单调递增修订序号',
    `title` VARCHAR(64) NOT NULL COMMENT '活动标题',
    `summary` VARCHAR(200) DEFAULT NULL COMMENT '可选摘要（列表副标题，≤200）',
    `region_text` VARCHAR(64) NOT NULL COMMENT '活动所在地区（自由文本）',
    `start_at` DATETIME(3) NOT NULL COMMENT '活动开始时间（UTC）',
    `end_at` DATETIME(3) NOT NULL COMMENT '活动结束时间（UTC）',
    `commentable` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许评论：1 允许 / 0 禁止（互动由 mkt-comm 承载）',
    `likeable` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许点赞：1 允许 / 0 禁止（互动由 mkt-comm 承载）',
    `content_type` VARCHAR(64) NOT NULL COMMENT '正文格式：text/html; charset=utf-8',
    `body` MEDIUMTEXT NOT NULL COMMENT '安全 HTML 正文（服务端清洗后快照）',
    `content_hash` CHAR(64) NOT NULL COMMENT '规范化修订内容 SHA-256',
    `revision_status` VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '修订状态：DRAFT / PUBLISHED',
    `request_id` VARCHAR(64) DEFAULT NULL COMMENT '发布幂等请求标识',
    `request_hash` CHAR(64) DEFAULT NULL COMMENT '规范发布命令 SHA-256',
    `expected_current_revision_id` VARCHAR(64) DEFAULT NULL COMMENT '发布前提：期望的当前修订标识（首次发布为空）',
    `published_by` VARCHAR(64) DEFAULT NULL COMMENT '发布操作人（首次发布写入后不重写）',
    `published_at` DATETIME(3) DEFAULT NULL COMMENT '发布时间（UTC）',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_activity_revision_id` (`revision_id`),
    UNIQUE KEY `uk_activity_revision_no` (`activity_id`, `revision_no`),
    UNIQUE KEY `uk_activity_revision_request_id` (`request_id`),
    KEY `idx_activity_revision_status` (`activity_id`, `revision_status`),
    KEY `idx_activity_revision_time` (`revision_status`, `start_at`, `end_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动不可变修订表';

-- ------------------------------------------------------------
-- 活动封面图集（首图为封面；每修订最多 9 张由应用层校验）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_activity_image` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_revision_id` VARCHAR(64) NOT NULL COMMENT '活动修订标识',
    `sort_no` INT NOT NULL COMMENT '图片顺序（从 10 递增，首张为封面）',
    `url` VARCHAR(1024) NOT NULL COMMENT 'HTTPS 素材 URL',
    `width` INT NOT NULL COMMENT '图片宽（像素）',
    `height` INT NOT NULL COMMENT '图片高（像素）',
    `mime` VARCHAR(64) NOT NULL COMMENT 'MIME：image/jpeg / image/png / image/webp',
    `size` BIGINT NOT NULL COMMENT '文件大小（字节）',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_activity_image_sort` (`activity_revision_id`, `sort_no`),
    KEY `idx_activity_image_revision` (`activity_revision_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动修订封面图集表（最多 9 张）';

-- ------------------------------------------------------------
-- 活动操作留痕（成功操作与业务同事务；不保存正文与敏感个人信息）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_activity_operation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `operation_id` VARCHAR(64) NOT NULL COMMENT '操作业务标识',
    `activity_id` VARCHAR(64) NOT NULL COMMENT '活动业务标识',
    `action` VARCHAR(32) NOT NULL COMMENT '动作：CREATE / UPDATE / PUBLISH / OFFLINE',
    `operator` VARCHAR(64) NOT NULL COMMENT '操作人',
    `operated_at` DATETIME(3) NOT NULL COMMENT '操作时间（UTC）',
    `result` VARCHAR(16) NOT NULL COMMENT '结果：SUCCESS / FAIL',
    `request_id` VARCHAR(64) DEFAULT NULL COMMENT '发布幂等请求标识（可空）',
    `trace_id` VARCHAR(64) DEFAULT NULL COMMENT '链路追踪标识（可空）',
    `detail` VARCHAR(512) DEFAULT NULL COMMENT '受控摘要（不得包含正文）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_activity_operation_id` (`operation_id`),
    KEY `idx_activity_operation` (`activity_id`, `operated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动操作留痕表';
