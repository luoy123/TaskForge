-- Sprint W：站内消息本地 Outbox 表
CREATE TABLE IF NOT EXISTS tf_message_outbox (
  id            varchar(64)   NOT NULL COMMENT 'UUID',
  topic         varchar(128)  NOT NULL COMMENT 'RocketMQ Topic',
  tag           varchar(64)   DEFAULT NULL COMMENT 'RocketMQ Tag',
  body          text          NOT NULL COMMENT 'JSON payload (SiteMessagePayload)',
  status        tinyint       NOT NULL DEFAULT 0 COMMENT '0PENDING 1SENT 2DONE 3FAILED',
  retry_count   int           NOT NULL DEFAULT 0 COMMENT '已重试次数',
  error_msg     varchar(1024) DEFAULT NULL COMMENT '最近一次错误信息',
  mq_msg_id     varchar(128)  DEFAULT NULL COMMENT 'RocketMQ Broker 返回的 msgId',
  created_time  datetime      NOT NULL COMMENT '创建时间',
  updated_time  datetime      NOT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_status_updated (status, updated_time),
  KEY idx_status_created (status, created_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息 Outbox';
