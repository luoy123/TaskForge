package com.zhq.taskforge.oa.service;

/**
 * 发消息统一入口。业务侧只调这个，不直接写 Mapper。
 */
public interface MessageSender {

    /**
     * @param userId  接收人
     * @param title   标题
     * @param content 正文
     * @param bizType SiteMessage.BIZ_*
     * @param bizId   任务 id / 流程实例 id 等
     */
    void send(Long userId, String title, String content, String bizType, String bizId);
}
