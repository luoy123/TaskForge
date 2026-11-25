-- Sprint U：站内信收件箱（在 pmhub_task_message_deal 上补列）
-- 列已存在时请跳过对应 ALTER

ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `user_id` bigint DEFAULT NULL COMMENT '接收人用户id' AFTER `assignee`;

ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `title` varchar(200) DEFAULT NULL COMMENT '标题' AFTER `user_id`;

ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `content` varchar(1000) DEFAULT NULL COMMENT '正文' AFTER `title`;

ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `read_flag` tinyint NOT NULL DEFAULT 0 COMMENT '0未读 1已读' AFTER `content`;

ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `biz_type` varchar(32) DEFAULT NULL COMMENT 'task_assign/task_overdue/approve_pass/approve_reject' AFTER `read_flag`;

ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `biz_id` varchar(64) DEFAULT NULL COMMENT '业务id' AFTER `biz_type`;

ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `created_time` datetime DEFAULT NULL COMMENT '创建时间' AFTER `biz_id`;

CREATE INDEX `idx_site_msg_user_read` ON `pmhub_task_message_deal` (`user_id`, `read_flag`, `created_time`);
