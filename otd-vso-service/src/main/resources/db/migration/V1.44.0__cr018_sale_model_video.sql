-- ============================================================
-- VSO 车辆销售订单系统 - 销售车型展示视频（OTD-VSO-DSN-CR-018）
-- Flyway 版本：V1.44.0
-- 说明：仅增量新增两个可空列，不新增表、不新增索引、不改既有列类型与语义；
--       历史销售车型不回填（video / video_cover 保持 NULL，见 REQ O-116）。
--       互斥规则 INV-068（images 与 video 不可同时非空、视频必带封面）
--       由应用层保存时校验，不写死数据库约束。
--       不提供 down migration；回滚代码时保留新增列与空值数据。
-- ============================================================

SET NAMES utf8mb4;

-- ============================================================
-- 一、vso_sale_model 展示视频与封面
-- ============================================================

ALTER TABLE `vso_sale_model`
    ADD COLUMN `video` VARCHAR(1024) NULL DEFAULT NULL COMMENT '车型展示视频公开访问 URL' AFTER `images`,
    ADD COLUMN `video_cover` VARCHAR(1024) NULL DEFAULT NULL COMMENT '车型展示视频封面公开访问 URL' AFTER `video`;

-- ============================================================
-- 二、迁移后核查（仅 SELECT，不修改数据）
-- ============================================================

SELECT COUNT(*) AS `video_column_count`
FROM `information_schema`.`COLUMNS`
WHERE `TABLE_SCHEMA` = DATABASE()
  AND `TABLE_NAME` = 'vso_sale_model'
  AND `COLUMN_NAME` IN ('video', 'video_cover');
