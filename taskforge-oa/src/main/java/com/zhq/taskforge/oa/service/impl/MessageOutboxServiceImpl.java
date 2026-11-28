package com.zhq.taskforge.oa.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.domain.dto.SiteMessagePayload;
import com.zhq.taskforge.oa.mapper.MessageOutboxMapper;
import com.zhq.taskforge.oa.service.IMessageOutboxService;

/**
 * 本地 Outbox 消息表服务实现
 */
@Service
public class MessageOutboxServiceImpl implements IMessageOutboxService {

    private static final int MAX_ERROR_LEN = 1000;

    @Autowired
    private MessageOutboxMapper outboxMapper;

    @Autowired
    private DbMessageSender dbMessageSender;

    @Override
    public void enqueue(MessageOutbox row) {
        outboxMapper.insert(row);
    }

    @Override
    public Page<MessageOutbox> page(long pageNum, long pageSize, Integer status) {
        LambdaQueryWrapper<MessageOutbox> wrapper = new LambdaQueryWrapper<MessageOutbox>()
                .eq(status != null, MessageOutbox::getStatus, status)
                .orderByDesc(MessageOutbox::getCreatedTime);
        return outboxMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetToPending(String id) {
        MessageOutbox existing = outboxMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("异步消息记录不存在");
        }
        if (!Integer.valueOf(MessageOutbox.FAILED).equals(existing.getStatus())) {
            throw new ServiceException("仅 FAILED 状态的记录允许重放");
        }
        int updated = outboxMapper.resetToPending(id);
        if (updated == 0) {
            throw new ServiceException("记录状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SiteMessage consumeOnce(SiteMessagePayload payload) {
        if (payload == null || payload.getOutboxId() == null) {
            return null;
        }
        // 数据库行锁 CAS 抢占：只有唯一一次能从 PENDING(0)/SENT(1) 推进到 DONE(2)
        int claimed = outboxMapper.markDone(payload.getOutboxId());
        if (claimed == 0) {
            return null;
        }
        return dbMessageSender.saveOnly(
                payload.getUserId(),
                payload.getTitle(),
                payload.getContent(),
                payload.getBizType(),
                payload.getBizId());
    }

    @Override
    public void markDone(String id) {
        outboxMapper.markDone(id);
    }

    @Override
    public void markFailed(String id, String error, int retryCount) {
        outboxMapper.markConsumeStatus(id, MessageOutbox.FAILED, truncate(error), retryCount);
    }

    @Override
    public void recordConsumeRetry(String id, String error, int retryCount) {
        outboxMapper.markConsumeStatus(id, MessageOutbox.SENT, truncate(error), retryCount);
    }

    private String truncate(String text) {
        if (text == null || text.length() <= MAX_ERROR_LEN) {
            return text;
        }
        return text.substring(0, MAX_ERROR_LEN);
    }
}
