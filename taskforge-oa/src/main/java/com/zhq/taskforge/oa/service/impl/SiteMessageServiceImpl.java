package com.zhq.taskforge.oa.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.mapper.SiteMessageMapper;
import com.zhq.taskforge.oa.service.ISiteMessageService;

@Service
public class SiteMessageServiceImpl implements ISiteMessageService {

    @Autowired
    private SiteMessageMapper siteMessageMapper;

    @Override
    public List<SiteMessage> listMine() {
        Long uid = SecurityUtils.getUserId();
        return siteMessageMapper.selectList(new LambdaQueryWrapper<SiteMessage>()
                .eq(SiteMessage::getUserId, uid)
                .orderByAsc(SiteMessage::getReadFlag)
                .orderByDesc(SiteMessage::getCreatedTime));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(List<String> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            throw new ServiceException("请选择消息");
        }
        Long uid = SecurityUtils.getUserId();
        siteMessageMapper.update(null, new LambdaUpdateWrapper<SiteMessage>()
                .in(SiteMessage::getId, ids)
                .eq(SiteMessage::getUserId, uid)
                .eq(SiteMessage::getReadFlag, SiteMessage.UNREAD)
                .set(SiteMessage::getReadFlag, SiteMessage.READ));
    }
}
