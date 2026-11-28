package com.zhq.taskforge.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.zhq.taskforge.common.core.redis.RedisCache;
import com.zhq.taskforge.common.exception.ServiceException;

class OAuth2ServiceImplTest {

    private RedisCache redisCache;
    private OAuth2ServiceImpl service;

    @BeforeEach
    void setUp() {
        redisCache = mock(RedisCache.class);
        service = new OAuth2ServiceImpl();
        ReflectionTestUtils.setField(service, "redisCache", redisCache);
    }

    @Test
    void createAndConsumeCode_succeedsWhenClientIdMatches() {
        String code = service.createCode(42L, "client-a");
        assertNotNull(code);

        ArgumentCaptor<String> valueCaptor = ArgumentCaptor.forClass(String.class);
        verify(redisCache).setCacheObject(eq("oauth2:code:" + code), valueCaptor.capture(), eq(5), eq(TimeUnit.MINUTES));
        assertEquals("client-a:42", valueCaptor.getValue());

        when(redisCache.getCacheObject("oauth2:code:" + code)).thenReturn(valueCaptor.getValue());
        Long userId = service.consumeCode(code, "client-a");

        assertEquals(42L, userId);
        verify(redisCache).deleteCacheObject("oauth2:code:" + code);
    }

    @Test
    void consumeCode_rejectsMismatchedClientIdAndInvalidatesCode() {
        when(redisCache.getCacheObject("oauth2:code:abc")).thenReturn("client-a:42");

        Long userId = service.consumeCode("abc", "client-b");

        assertNull(userId);
        verify(redisCache).deleteCacheObject("oauth2:code:abc");
    }

    @Test
    void createCode_rejectsBlankClientId() {
        assertThrows(ServiceException.class, () -> service.createCode(42L, " "));
        verify(redisCache, org.mockito.Mockito.never()).setCacheObject(anyString(), org.mockito.Mockito.any(), anyInt(), org.mockito.Mockito.any());
    }
}
