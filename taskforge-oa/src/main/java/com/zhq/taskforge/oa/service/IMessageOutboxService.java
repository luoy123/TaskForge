package com.zhq.taskforge.oa.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.domain.dto.SiteMessagePayload;

/**
 * 本地 Outbox 消息表服务
 */
public interface IMessageOutboxService {

    /** 写入一条 PENDING 记录 */
    void enqueue(MessageOutbox row);

    /** 分页查询 Outbox（可选按状态过滤，按创建时间倒序） */
    Page<MessageOutbox> page(long pageNum, long pageSize, Integer status);

    /** 将 FAILED 记录重置为 PENDING（清零重试次数与错误信息） */
    void resetToPending(String id);

    /**
     * 原子幂等消费：同一本地事务内先用 CAS 行锁将 Outbox 推进为 DONE，再写入站内信。
     * 若 CAS 返回 0（已被并发或历史投递消费），返回 null 供调用方直接幂等跳过；
     * 若写库抛异常则整事务回滚，Outbox 维持原状态待 MQ 重试。
     */
    SiteMessage consumeOnce(SiteMessagePayload payload);

    /** 消费成功后标记为 DONE（保留 mq_msg_id） */
    void markDone(String id);

    /** 标记为 FAILED（记录错误与重试次数） */
    void markFailed(String id, String error, int retryCount);

    /** 记录消费中重试失败（仍为 SENT，等待 MQ 有限重试） */
    void recordConsumeRetry(String id, String error, int retryCount);
}
