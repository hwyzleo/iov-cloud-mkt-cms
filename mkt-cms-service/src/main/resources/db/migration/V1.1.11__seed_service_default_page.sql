# ============================================================
# MKT-CMS 服务页默认编排初始化（MKT-CMS-DSN-CR-013 §26.8 / §27.2）
# Flyway 版本：V1.1.11
# 说明：
#   1) 全新部署后手机端 GET /api/mobile/service/v1/pages/current 即可返回默认服务页；
#   2) 默认编排与 iOS ServiceDefaultConfig 一致：3 个 SERVICE_GRID（各 4 列）、共 13 个入口项
#      （12 个唯一 entryKey，roadside_assistance 在便捷服务/用车服务复用），全部 target=NONE；
#   3) content_hash 与 ServiceContentHash 规范化规则一致（SHA-256 小写十六进制）；
#   4) 幂等：所有 INSERT 使用 ON DUPLICATE KEY UPDATE 保持原值，重复执行不新增、不覆盖运营调整；
#   5) 不含「能源服务」「售后服务」等假数据。
# ============================================================

SET NAMES utf8mb4;

INSERT INTO `cms_service_page` (`page_id`, `page_code`, `page_version`, `status`, `targeting_json`,
    `content_hash`, `effective_at`, `expire_at`, `request_id`, `request_hash`, `expected_release_id`,
    `published_by`, `published_at`, `offline_at`, `lock_version`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('sr_default_service_v1', 'SERVICE', 1, 'PUBLISHED', NULL,
    '9d36ac76d61bd5e37e2ada8e71550a83182ee6788f6ff9e39ae189ad234d8381', NULL, NULL, 'seed-service-default-v1', '9d36ac76d61bd5e37e2ada8e71550a83182ee6788f6ff9e39ae189ad234d8381', NULL,
    'system', UTC_TIMESTAMP(3), NULL, 0,
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `page_id` = `page_id`;

INSERT INTO `cms_service_page_component` (`component_id`, `page_id`, `component_type`, `sort_no`,
    `config_json`, `conditions_json`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('sc_default_grid_convenient', 'sr_default_service_v1', 'SERVICE_GRID', 10,
    '{"columns":4,"titleKey":"convenient_service"}', NULL, '9610fc17bd29f24fc77a5e06954ff7e00016c552d5db961b13b15810f1f43baf',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `component_id` = `component_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_convenient_pickup_delivery', 'sc_default_grid_convenient', 'pickup_delivery', 'pickup_delivery', NULL,
    'RESOURCE_KEY', 'pickup_delivery', 'NONE', NULL, NULL,
    NULL, 0, NULL, 10, '{"badge":null,"entryKey":"pickup_delivery","icon":{"kind":"RESOURCE_KEY","value":"pickup_delivery"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"pickup_delivery"}', '1105cf92e3988f538eaa0634ce6d48a2d013348afd2fb7647dd8f5621b268283',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_convenient_data_service', 'sc_default_grid_convenient', 'data_service', 'data_service', NULL,
    'RESOURCE_KEY', 'data_service', 'NONE', NULL, NULL,
    NULL, 0, NULL, 20, '{"badge":null,"entryKey":"data_service","icon":{"kind":"RESOURCE_KEY","value":"data_service"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"data_service"}', '083586faffb3cc5beb2183a2547451579e8380fa36455ca1787eec804b54a16d',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_convenient_roadside_assistance', 'sc_default_grid_convenient', 'roadside_assistance', 'roadside_assistance', NULL,
    'RESOURCE_KEY', 'roadside_assistance', 'NONE', NULL, NULL,
    NULL, 0, NULL, 30, '{"badge":null,"entryKey":"roadside_assistance","icon":{"kind":"RESOURCE_KEY","value":"roadside_assistance"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"roadside_assistance"}', 'f981c83eac02db75707f6423f5dfd24ae068f361440eb363b3ec85994dbe7491',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_convenient_edit', 'sc_default_grid_convenient', 'edit', 'edit', NULL,
    'RESOURCE_KEY', 'edit', 'NONE', NULL, NULL,
    NULL, 0, NULL, 40, '{"badge":null,"entryKey":"edit","icon":{"kind":"RESOURCE_KEY","value":"edit"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"edit"}', 'ec9f7ae5258fdb189d693a890dfe95e5446a0d659f6ff99a43aaf59d5351bc27',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_component` (`component_id`, `page_id`, `component_type`, `sort_no`,
    `config_json`, `conditions_json`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('sc_default_grid_vehicle', 'sr_default_service_v1', 'SERVICE_GRID', 20,
    '{"columns":4,"titleKey":"vehicle_service"}', NULL, 'd2bd163d990030860e4965599cecec8aa4a03a784c7ea89003c2cab836edfd37',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `component_id` = `component_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_vehicle_service_booking', 'sc_default_grid_vehicle', 'service_booking', 'service_booking', NULL,
    'RESOURCE_KEY', 'service_booking', 'NONE', NULL, NULL,
    NULL, 0, NULL, 10, '{"badge":null,"entryKey":"service_booking","icon":{"kind":"RESOURCE_KEY","value":"service_booking"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"service_booking"}', '378f1037483b8a1ee49953b2a66803b821cbf22168d309fca6269a15c5adeb2c',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_vehicle_roadside_assistance', 'sc_default_grid_vehicle', 'roadside_assistance', 'roadside_assistance', NULL,
    'RESOURCE_KEY', 'roadside_assistance', 'NONE', NULL, NULL,
    NULL, 0, NULL, 20, '{"badge":null,"entryKey":"roadside_assistance","icon":{"kind":"RESOURCE_KEY","value":"roadside_assistance"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"roadside_assistance"}', 'b94dafcf1070a52d7b149f3b04facd816662a0b64fe14e3d6bf51b24e80ec161',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_vehicle_pickup_service', 'sc_default_grid_vehicle', 'pickup_service', 'pickup_service', NULL,
    'RESOURCE_KEY', 'pickup_service', 'NONE', NULL, NULL,
    NULL, 0, NULL, 30, '{"badge":null,"entryKey":"pickup_service","icon":{"kind":"RESOURCE_KEY","value":"pickup_service"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"pickup_service"}', '0a6b87cc0c0bbea87dd0c76f830b3f168646d65e11153600db06af0884d1b2cd',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_vehicle_vehicle_damage_report', 'sc_default_grid_vehicle', 'vehicle_damage_report', 'vehicle_damage_report', NULL,
    'RESOURCE_KEY', 'vehicle_damage_report', 'NONE', NULL, NULL,
    NULL, 0, NULL, 40, '{"badge":null,"entryKey":"vehicle_damage_report","icon":{"kind":"RESOURCE_KEY","value":"vehicle_damage_report"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"vehicle_damage_report"}', 'da4445278d444855649c7a548077b904e0613a7aec6259d7cc13ec2a2d99fc8f',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_vehicle_maintenance_report', 'sc_default_grid_vehicle', 'maintenance_report', 'maintenance_report', NULL,
    'RESOURCE_KEY', 'maintenance_report', 'NONE', NULL, NULL,
    NULL, 0, NULL, 50, '{"badge":null,"entryKey":"maintenance_report","icon":{"kind":"RESOURCE_KEY","value":"maintenance_report"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"maintenance_report"}', '84ea60630d3f9f3475abbcc3be97cae272d455983b6dc2e4dc8929d4f56f16aa',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_component` (`component_id`, `page_id`, `component_type`, `sort_no`,
    `config_json`, `conditions_json`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('sc_default_grid_tools', 'sr_default_service_v1', 'SERVICE_GRID', 30,
    '{"columns":4,"titleKey":"vehicle_tools"}', NULL, '763bd9df9b5831b9d429122d74a2ee1aa8e375b2c843f1a48cd068ca91388fd7',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `component_id` = `component_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_tools_user_manual', 'sc_default_grid_tools', 'user_manual', 'user_manual', NULL,
    'RESOURCE_KEY', 'user_manual', 'NONE', NULL, NULL,
    NULL, 0, NULL, 10, '{"badge":null,"entryKey":"user_manual","icon":{"kind":"RESOURCE_KEY","value":"user_manual"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"user_manual"}', '3a9bacc15fa7ef48297ee7635d02a81291591894ab061b626e866c16bf6e2a88',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_tools_warranty_policy', 'sc_default_grid_tools', 'warranty_policy', 'warranty_policy', NULL,
    'RESOURCE_KEY', 'warranty_policy', 'NONE', NULL, NULL,
    NULL, 0, NULL, 20, '{"badge":null,"entryKey":"warranty_policy","icon":{"kind":"RESOURCE_KEY","value":"warranty_policy"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"warranty_policy"}', '5c105d018cf8d01a2709194379f95b1077c417465d1b06094362a2fdf5de11ff',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_tools_indicator_lights_explanation', 'sc_default_grid_tools', 'indicator_lights_explanation', 'indicator_lights_explanation', NULL,
    'RESOURCE_KEY', 'indicator_lights_explanation', 'NONE', NULL, NULL,
    NULL, 0, NULL, 30, '{"badge":null,"entryKey":"indicator_lights_explanation","icon":{"kind":"RESOURCE_KEY","value":"indicator_lights_explanation"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"indicator_lights_explanation"}', '01223d71d42e790a7d39798f5883a15b32f31413a67bc1f2aef6a12c4095ad8d',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_item` (`item_id`, `component_id`, `entry_key`, `title_key`, `subtitle_key`,
    `icon_kind`, `icon_value`, `target_type`, `target_ref`, `target_params_json`,
    `badge`, `login_required`, `conditions_json`, `sort_no`, `display_snapshot`, `content_hash`,
    `create_by`, `create_time`, `modify_by`, `modify_time`)
VALUES ('si_default_tools_about_vehicle', 'sc_default_grid_tools', 'about_vehicle', 'about_vehicle', NULL,
    'RESOURCE_KEY', 'about_vehicle', 'NONE', NULL, NULL,
    NULL, 0, NULL, 40, '{"badge":null,"entryKey":"about_vehicle","icon":{"kind":"RESOURCE_KEY","value":"about_vehicle"},"loginRequired":false,"subtitleKey":null,"target":{"type":"NONE"},"titleKey":"about_vehicle"}', 'ed459c2abcfc0c7fb5e8e278f6cce18b4430bee0dd25a162e343b3e3035eb66c',
    'system', UTC_TIMESTAMP(3), 'system', UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `item_id` = `item_id`;

INSERT INTO `cms_service_page_current` (`page_code`, `release_id`, `lock_version`, `updated_at`)
VALUES ('SERVICE', 'sr_default_service_v1', 0, UTC_TIMESTAMP(3))
ON DUPLICATE KEY UPDATE `page_code` = `page_code`;
