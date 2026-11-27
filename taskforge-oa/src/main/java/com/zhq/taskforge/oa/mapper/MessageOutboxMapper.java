package com.zhq.taskforge.oa.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.oa.domain.MessageOutbox;

/**
 * 站内消息本地 Outbox 表 Mapper
 */
public interface MessageOutboxMapper extends BaseMapper<MessageOutbox> {

    /**
     * 兜底专用：只捞「超过 staleSeconds 秒仍处于 PENDING」的漏网行。
     * 使用 updated_time 判断超时，既能避开刚入队的快路径行，也能为失败重试和手工重放留出缓冲间隔。
     */
    @Select("""
            SELECT * FROM tf_message_outbox
            WHERE status = 0
              AND updated_time <= DATE_SUB(NOW(), INTERVAL #{staleSeconds} SECOND)
            ORDER BY created_time ASC
            LIMIT #{limit}
            """)
    List<MessageOutbox> selectStalePending(@Param("staleSeconds") int staleSeconds,
                                           @Param("limit") int limit);

    /**
     * 乐观抢占更新（发送成功 PENDING→SENT，或发送失败记录重试/FAILED）
     */
    @Update("""
            UPDATE tf_message_outbox
            SET status = #{newStatus},
                mq_msg_id = #{mqMsgId},
                error_msg = #{errorMsg},
                retry_count = #{retryCount},
                updated_time = NOW()
            WHERE id = #{id} AND status = #{expectStatus}
            """)
    int casUpdate(@Param("id") String id,
                  @Param("expectStatus") int expectStatus,
                  @Param("newStatus") int newStatus,
                  @Param("mqMsgId") String mqMsgId,
                  @Param("errorMsg") String errorMsg,
                  @Param("retryCount") int retryCount);

    /**
     * 消费成功标记 DONE：保留 mq_msg_id，并兼容 PENDING/SENT 两种状态（防止极速消费与 Relay 更新 SENT 竞态）
     */
    @Update("""
            UPDATE tf_message_outbox
            SET status = 2,
                error_msg = NULL,
                updated_time = NOW()
            WHERE id = #{id} AND status IN (0, 1)
            """)
    int markDone(@Param("id") String id);

    /**
     * 消费异常更新（保留 mq_msg_id）：超限可落 FAILED(3)，未超限保持 SENT(1) 记错与重试次数
     */
    @Update("""
            UPDATE tf_message_outbox
            SET status = #{newStatus},
                error_msg = #{errorMsg},
                retry_count = #{retryCount},
                updated_time = NOW()
            WHERE id = #{id} AND status IN (0, 1)
            """)
    int markConsumeStatus(@Param("id") String id,
                          @Param("newStatus") int newStatus,
                          @Param("errorMsg") String errorMsg,
                          @Param("retryCount") int retryCount);

    /**
     * 仅允许 FAILED(3) 重置为 PENDING(0)，清零重试计数与错误并刷新 updated_time
     */
    @Update("""
            UPDATE tf_message_outbox
            SET status = 0,
                retry_count = 0,
                error_msg = NULL,
                mq_msg_id = NULL,
                updated_time = NOW()
            WHERE id = #{id} AND status = 3
            """)
    int resetToPending(@Param("id") String id);
}
