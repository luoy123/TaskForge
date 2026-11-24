-- Sprint S：文档表补齐项目/正文/附件/软删（原表无这些列）
-- 若列已存在会报错，可忽略该条继续执行后续。
ALTER TABLE `pmhub_document_data` ADD COLUMN `project_id` varchar(64) DEFAULT NULL COMMENT '项目id' AFTER `document_type_id`;
ALTER TABLE `pmhub_document_data` ADD COLUMN `content` text COMMENT '正文' AFTER `project_id`;
ALTER TABLE `pmhub_document_data` ADD COLUMN `file_id` varchar(64) DEFAULT NULL COMMENT '关联项目附件id' AFTER `content`;
ALTER TABLE `pmhub_document_data` ADD COLUMN `deleted` int NOT NULL DEFAULT 0 COMMENT '0未删 1已删' AFTER `file_id`;

ALTER TABLE `pmhub_document_data` ADD INDEX `idx_doc_data_project` (`project_id`);
ALTER TABLE `pmhub_document_data` ADD INDEX `idx_doc_data_type` (`document_type_id`);
