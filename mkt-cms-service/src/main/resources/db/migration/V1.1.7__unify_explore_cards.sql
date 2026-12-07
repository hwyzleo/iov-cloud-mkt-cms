# ============================================================
# MKT-CMS 探索页卡片统一内容模型（MKT-CMS-DSN-CR-006 §19 / D-021）
# Flyway 版本：V1.1.7
# 说明：
#   1) 新建统一卡片根实体、不可变修订、文章条目与图集四张表；
#   2) 按用户决策（2026-12-07）不迁移 banner/topic 存量内容，直接废弃并删除旧表，
#      卡片内容由运营重新维护，因此不存在 ID 沿用或旧数据防重回填；
#   3) 页面草稿与发布版本中的组件类型统一收敛为 CARD_GRID：
#      BANNER_CAROUSEL → style=CAROUSEL（保留轮播间隔，默认 5 秒），其余 → style 保留/默认 ADAPTIVE_GRID；
#      旧 BANNER/TOPIC 条目已无对应内容，迁移时删除，避免悬空引用；
#   4) 不修改 V1.1.0～V1.1.6 历史脚本。
# ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 卡片根实体
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_explore_card` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `card_id` VARCHAR(64) NOT NULL COMMENT '卡片业务标识',
    `status` VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED' COMMENT '根实体状态：PUBLISHED / OFFLINE',
    `current_revision_id` VARCHAR(64) DEFAULT NULL COMMENT '当前已发布修订标识',
    `lock_version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_card_id` (`card_id`),
    KEY `idx_card_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='探索页卡片根实体表';

-- ------------------------------------------------------------
-- 卡片修订（不可变快照；字段与原专题修订一致）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_explore_card_revision` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `revision_id` VARCHAR(64) NOT NULL COMMENT '修订标识',
    `card_id` VARCHAR(64) NOT NULL COMMENT '卡片业务标识',
    `revision_no` INT NOT NULL COMMENT '修订序号',
    `status` VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '修订状态：DRAFT / PUBLISHED',
    `name` VARCHAR(128) NOT NULL COMMENT '卡片名称',
    `summary` VARCHAR(1024) DEFAULT NULL COMMENT '卡片摘要',
    `cover_url` VARCHAR(1024) DEFAULT NULL COMMENT '封面 HTTPS URL（兼容字段，取图集首张）',
    `cover_width` INT DEFAULT NULL COMMENT '封面宽',
    `cover_height` INT DEFAULT NULL COMMENT '封面高',
    `cover_mime` VARCHAR(64) DEFAULT NULL COMMENT '封面 MIME',
    `cover_size` BIGINT DEFAULT NULL COMMENT '封面大小（字节）',
    `target_type` VARCHAR(16) DEFAULT NULL COMMENT '跳转类型：ARTICLE / CARD / H5 / NATIVE；NULL 表示详情模式',
    `target_ref_id` VARCHAR(64) DEFAULT NULL COMMENT '目标业务标识（ARTICLE/CARD）',
    `target_revision_id` VARCHAR(64) DEFAULT NULL COMMENT '目标修订标识（ARTICLE/CARD）',
    `target_url` VARCHAR(1024) DEFAULT NULL COMMENT 'H5 目标 HTTPS URL',
    `target_route_code` VARCHAR(128) DEFAULT NULL COMMENT 'NATIVE 路由编码',
    `target_params` VARCHAR(2048) DEFAULT NULL COMMENT 'NATIVE 受控参数 JSON',
    `content_hash` CHAR(64) NOT NULL COMMENT '修订内容 SHA-256',
    `published_at` DATETIME(3) DEFAULT NULL COMMENT '发布时间（UTC）',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_card_revision_id` (`revision_id`),
    UNIQUE KEY `uk_card_revision_no` (`card_id`, `revision_no`),
    KEY `idx_card_revision_published` (`card_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='探索页卡片修订表（发布后不可改删）';

-- ------------------------------------------------------------
-- 卡片文章条目（人工顺序 + 展示快照）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_explore_card_item` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `card_revision_id` VARCHAR(64) NOT NULL COMMENT '卡片修订标识',
    `article_revision_id` VARCHAR(64) NOT NULL COMMENT '引用文章修订标识（必须已发布）',
    `sort_no` INT NOT NULL COMMENT '人工顺序',
    `display_snapshot` JSON DEFAULT NULL COMMENT '卡片展示快照（固定 Schema）',
    `create_by` VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME(3) NOT NULL COMMENT '创建时间（UTC）',
    `modify_by` VARCHAR(64) DEFAULT NULL COMMENT '修改者',
    `modify_time` DATETIME(3) NOT NULL COMMENT '修改时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_card_item_sort` (`card_revision_id`, `sort_no`),
    KEY `idx_card_item_article_revision` (`article_revision_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='探索页卡片文章条目表';

-- ------------------------------------------------------------
-- 卡片图集（最多 9 张；首张为封面，show_in_detail 控制详情子集）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cms_explore_card_image` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `card_revision_id` VARCHAR(64) NOT NULL COMMENT '卡片修订标识',
    `sort_no` INT NOT NULL COMMENT '图片顺序（从 10 递增）',
    `url` VARCHAR(1024) NOT NULL COMMENT 'HTTPS 素材 URL',
    `width` INT NOT NULL COMMENT '图片宽（像素）',
    `height` INT NOT NULL COMMENT '图片高（像素）',
    `mime` VARCHAR(64) NOT NULL COMMENT 'MIME：image/jpeg / image/png / image/webp',
    `size` BIGINT NOT NULL COMMENT '文件大小（字节）',
    `show_in_detail` BOOLEAN NOT NULL DEFAULT TRUE COMMENT '是否进入详情图集；FALSE 表示仅作卡片封面候选',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_card_image_sort` (`card_revision_id`, `sort_no`),
    KEY `idx_card_image_revision` (`card_revision_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='探索页卡片修订图片表（最多 9 张）';

-- ------------------------------------------------------------
-- 页面组件类型收敛：BANNER_CAROUSEL / TOPIC_GRID → CARD_GRID
-- 先写 config_json（基于旧类型计算），再改 component_type，避免赋值顺序歧义。
-- ------------------------------------------------------------
UPDATE `cms_explore_page_component`
SET `config_json` = CASE
        WHEN `component_type` = 'BANNER_CAROUSEL' THEN JSON_SET(
                COALESCE(`config_json`, JSON_OBJECT()),
                '$.style', 'CAROUSEL',
                '$.intervalSeconds', COALESCE(
                    CAST(JSON_UNQUOTE(JSON_EXTRACT(`config_json`, '$.intervalSeconds')) AS UNSIGNED), 5))
        ELSE JSON_SET(
                COALESCE(`config_json`, JSON_OBJECT()),
                '$.style', COALESCE(
                    JSON_UNQUOTE(JSON_EXTRACT(`config_json`, '$.style')), 'ADAPTIVE_GRID'))
    END,
    `component_type` = 'CARD_GRID'
WHERE `component_type` IN ('BANNER_CAROUSEL', 'TOPIC_GRID');

-- 旧 Banner / 专题条目已无对应内容（用户决策不迁移存量内容），删除悬空条目；
-- 页面结构保留，运营重新添加卡片条目并重新发布后生效。
DELETE FROM `cms_explore_page_item` WHERE `item_type` IN ('BANNER', 'TOPIC');

-- ------------------------------------------------------------
-- 废弃并删除旧内容表（数据按用户决策不迁移）
-- ------------------------------------------------------------
DROP TABLE IF EXISTS `cms_explore_banner_revision`;
DROP TABLE IF EXISTS `cms_explore_banner`;
DROP TABLE IF EXISTS `cms_explore_topic_item`;
DROP TABLE IF EXISTS `cms_explore_topic_image`;
DROP TABLE IF EXISTS `cms_explore_topic_revision`;
DROP TABLE IF EXISTS `cms_explore_topic`;
