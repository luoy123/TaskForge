package com.zhq.taskforge.system.service.impl;

import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.core.redis.RedisCache;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.system.domain.OAuth2Agree;
import com.zhq.taskforge.system.domain.OAuth2Client;
import com.zhq.taskforge.system.mapper.OAuth2AgreeMapper;
import com.zhq.taskforge.system.mapper.OAuth2ClientMapper;
import com.zhq.taskforge.system.service.IOAuth2Service;

import cn.hutool.core.util.IdUtil;

@Service
public class OAuth2ServiceImpl implements IOAuth2Service {

    private static final String CODE_KEY = "oauth2:code:";
    private static final int CODE_TTL_MINUTES = 5;

    @Autowired
    private OAuth2AgreeMapper oauth2AgreeMapper;

    @Autowired
    private OAuth2ClientMapper oauth2ClientMapper;

    @Autowired
    private RedisCache redisCache;

    @Override
    public boolean isAgree(Long userId, String clientId) {
        if (userId == null || !StringUtils.hasText(clientId)) {
            return false;
        }
        Long count = oauth2AgreeMapper.selectCount(new LambdaQueryWrapper<OAuth2Agree>()
                .eq(OAuth2Agree::getUserId, userId)
                .eq(OAuth2Agree::getClientId, clientId));
        return count != null && count > 0;
    }

    @Override
    public void agree(Long userId, String clientId) {
        if (userId == null || !StringUtils.hasText(clientId)) {
            throw new ServiceException("clientId 不能为空");
        }
        if (getClient(clientId) == null) {
            throw new ServiceException("客户端不存在");
        }
        if (isAgree(userId, clientId)) {
            return;
        }
        OAuth2Agree row = new OAuth2Agree();
        row.setId(IdUtil.fastSimpleUUID());
        row.setUserId(userId);
        row.setClientId(clientId);
        oauth2AgreeMapper.insert(row);
    }

    @Override
    public OAuth2Client getClient(String clientId) {
        if (!StringUtils.hasText(clientId)) {
            return null;
        }
        return oauth2ClientMapper.selectOne(new LambdaQueryWrapper<OAuth2Client>()
                .eq(OAuth2Client::getClientId, clientId)
                .last("limit 1"));
    }

    @Override
    public boolean checkClientSecret(String clientId, String clientSecret) {
        OAuth2Client client = getClient(clientId);
        if (client == null || !StringUtils.hasText(clientSecret)) {
            return false;
        }
        return clientSecret.equals(client.getClientSecret());
    }

    @Override
    public String createCode(Long userId, String clientId) {
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }
        if (!StringUtils.hasText(clientId)) {
            throw new ServiceException("clientId 不能为空");
        }
        String code = IdUtil.fastSimpleUUID();
        String payload = clientId + ":" + userId;
        redisCache.setCacheObject(CODE_KEY + code, payload, CODE_TTL_MINUTES, TimeUnit.MINUTES);
        return code;
    }

    @Override
    public Long consumeCode(String code, String clientId) {
        if (!StringUtils.hasText(code) || !StringUtils.hasText(clientId)) {
            return null;
        }
        String key = CODE_KEY + code;
        Object raw = redisCache.getCacheObject(key);
        // 无论 clientId 是否匹配，授权码均立即失效，防止重放或跨客户端试探
        redisCache.deleteCacheObject(key);
        if (raw == null) {
            return null;
        }
        String value = String.valueOf(raw);
        int sep = value.lastIndexOf(':');
        if (sep <= 0 || sep >= value.length() - 1) {
            return null;
        }
        String boundClientId = value.substring(0, sep);
        if (!clientId.equals(boundClientId)) {
            return null;
        }
        try {
            return Long.parseLong(value.substring(sep + 1));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
