package com.zhq.taskforge.oa.service;

import java.util.List;

import com.zhq.taskforge.oa.domain.SiteMessage;

public interface ISiteMessageService {

    /** 当前用户收件箱：未读在前 */
    List<SiteMessage> listMine();

    /** 标已读；只能改自己的 id */
    void markRead(List<String> ids);
}
