# ============================================================
# MKT-CMS 活动根状态口径修正（MKT-CMS-DSN-CR-008 缺陷修复）
# Flyway 版本：V1.1.9
# 说明：
#   1) V1.1.8 为沿用卡片表惯例给 cms_activity.status 设了 DEFAULT 'PUBLISHED'，
#      导致从未发布的活动根状态也显示 PUBLISHED，管理端误判为「已发布」；
#   2) 本脚本将 status 改为可空（NULL = 尚未发布），并把历史上
#      “无当前发布修订但 status=PUBLISHED”的行回填为 NULL；
#   3) 不改写 V1.1.8 历史脚本；已发布/已下线活动的状态与当前指针不变。
# ============================================================

SET NAMES utf8mb4;

ALTER TABLE `cms_activity`
    MODIFY COLUMN `status` VARCHAR(16) NULL DEFAULT NULL
        COMMENT '根状态：PUBLISHED 已发布 / OFFLINE 已下线；NULL 表示尚未发布';

-- 回填：无当前发布修订的历史行一律视为未发布（防重、可重入）
UPDATE `cms_activity`
SET `status` = NULL,
    `modify_time` = `modify_time`
WHERE `current_revision_id` IS NULL
  AND `status` = 'PUBLISHED';
