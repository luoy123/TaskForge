-- Sprint T：公共网盘补列（列已存在则跳过对应语句）
ALTER TABLE `pmhub_public_file` ADD COLUMN `parent_id` varchar(64) DEFAULT NULL COMMENT '父文件夹id，空=根' AFTER `id`;
ALTER TABLE `pmhub_public_file` ADD COLUMN `file_type` tinyint NOT NULL DEFAULT 0 COMMENT '0文件 1文件夹' AFTER `parent_id`;
ALTER TABLE `pmhub_public_file` ADD INDEX `idx_public_file_parent` (`parent_id`, `create_by`, `deleted`);

ALTER TABLE `pmhub_public_file_link` ADD COLUMN `token` varchar(64) DEFAULT NULL COMMENT '分享token' AFTER `file_id`;
ALTER TABLE `pmhub_public_file_link` ADD COLUMN `expire_time` datetime DEFAULT NULL COMMENT '过期时间' AFTER `token`;
ALTER TABLE `pmhub_public_file_link` ADD COLUMN `status` tinyint NOT NULL DEFAULT 0 COMMENT '0正常 1停用' AFTER `expire_time`;
ALTER TABLE `pmhub_public_file_link` ADD UNIQUE INDEX `uk_public_link_token` (`token`);

ALTER TABLE `pmhub_public_file_cache` ADD COLUMN `file_id` varchar(64) DEFAULT NULL COMMENT '对应 public_file.id' AFTER `id`;
ALTER TABLE `pmhub_public_file_cache` ADD COLUMN `hit_count` bigint NOT NULL DEFAULT 0 COMMENT '打开次数' AFTER `file_id`;
ALTER TABLE `pmhub_public_file_cache` ADD UNIQUE INDEX `uk_public_cache_file` (`file_id`);
