-- Sprint R：物料报废流程关联表（库里原先没有）
CREATE TABLE IF NOT EXISTS `pmhub_materials_scrapped_process` (
  `id` varchar(64) NOT NULL,
  `approved` varchar(10) DEFAULT NULL COMMENT '0审批中 1通过 2驳回 3异常',
  `material_id` varchar(64) DEFAULT NULL,
  `instance_id` varchar(64) DEFAULT NULL,
  `deployment_id` varchar(64) DEFAULT NULL,
  `definition_id` varchar(64) DEFAULT NULL,
  `task_id` varchar(64) DEFAULT NULL,
  `scrap_qty` decimal(15,3) NOT NULL DEFAULT 0 COMMENT '报废数量',
  `reason` varchar(512) DEFAULT NULL,
  `remark` varchar(2048) DEFAULT NULL COMMENT '操作说明流水',
  `type` varchar(32) DEFAULT 'materials_scrap',
  `url` varchar(512) DEFAULT NULL,
  `created_by` varchar(64) DEFAULT NULL,
  `created_time` datetime DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_material_approved` (`material_id`,`approved`),
  KEY `idx_instance` (`instance_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料报废流程关联';
