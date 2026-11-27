package com.zhq.taskforge.framework.web.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import cn.hutool.jwt.signers.JWTSigner;
import cn.hutool.jwt.signers.JWTSignerUtil;
import eu.bitwalker.useragentutils.UserAgent;

import com.zhq.taskforge.common.constants.CacheConstants;
import com.zhq.taskforge.common.constants.Constants;
import com.zhq.taskforge.common.core.domain.model.LoginUser;
import com.zhq.taskforge.common.core.redis.RedisCache;
import com.zhq.taskforge.common.utils.ServletUtils;
import com.zhq.taskforge.common.utils.StringUtils;
import com.zhq.taskforge.common.utils.ip.AddressUtils;
import com.zhq.taskforge.common.utils.ip.IpUtils;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
public class TokenService {
    protected static final long MILLIS_SECOND = 1000;
    protected static final long MILLIS_MINUTE = 60 * MILLIS_SECOND;
    private static final Long MILLIS_MINUTE_TEN = 20 * 60 * 1000L;
    private static final Long MILLIS_DAY = 24 * 60 * MILLIS_MINUTE;

    @Value("${token.header:Authorization}")
    private String header;

    @Value("${token.secret:my-very-long-and-random-secret-key-2026}")
    private String secret;

    @Value("${token.expireTime:30}")
    private int expireTime;

    @Autowired
    private RedisCache redisCache;

    /**
     * 每次新建 signer：底层 HMAC {@link javax.crypto.Mac} 非线程安全。
     * 若用 static 单例，首页并发请求（消息未读 + 统计）会偶发 verify 失败 → 401 跳登录。
     */
    private JWTSigner getSigner() {
        return JWTSignerUtil.hs256(secret.getBytes());
    }

    public LoginUser getLoginUser(HttpServletRequest request) {
        return getLoginUserByJwt(getToken(request));
    }

    /**
     * WebSocket 握手等场景：从 JWT 字符串还原 LoginUser（走 Redis）。
     * @return 无效或过期返回 null
     */
    public LoginUser getLoginUserByJwt(String jwtToken) {
        if (StringUtils.isEmpty(jwtToken)) {
            return null;
        }
        if (jwtToken.startsWith(Constants.TOKEN_PREFIX)) {
            jwtToken = jwtToken.substring(Constants.TOKEN_PREFIX.length()).trim();
        }
        try {
            JWT jwt = JWTUtil.parseToken(jwtToken).setSigner(getSigner());
            if (!jwt.verify()) {
                return null;
            }
            Object uuidObj = jwt.getPayload("uuid");
            String uuid = uuidObj == null ? null : String.valueOf(uuidObj);
            if (StringUtils.isEmpty(uuid)) {
                return null;
            }
            return redisCache.getCacheObject(getTokenKey(uuid));
        } catch (Exception ignored) {
            return null;
        }
    }

    public void setLoginUser(LoginUser loginUser) {
        if (StringUtils.isNotNull(loginUser) && StringUtils.isNotEmpty(loginUser.getToken())) {
            refreshToken(loginUser);
        }
    }

    public void delLoginUser(String token) {
        if (StringUtils.isNotEmpty(token)) {
            String userKey = getTokenKey(token);
            redisCache.deleteCacheObject(userKey);
        }
    }

    public String createToken(LoginUser loginUser) {
        String token = IdUtil.fastUUID();
        loginUser.setToken(token);
        setUserAgent(loginUser);
        refreshToken(loginUser);
        Map<String, Object> claims = new HashMap<>();
        claims.put("uuid", token);
        return JWTUtil.createToken(claims, getSigner());
    }

    public String createLongTimeToken(LoginUser loginUser) {
        String token = IdUtil.fastUUID();
        loginUser.setToken(token);
        loginUser.setLoginTime(System.currentTimeMillis());
        loginUser.setExpireTime(loginUser.getLoginTime() + 7 * MILLIS_DAY);
        String userKey = getTokenKey(loginUser.getToken());
        redisCache.setCacheObject(userKey, loginUser, 7 * 24 * 60, TimeUnit.MINUTES);
        Map<String, Object> claims = new HashMap<>();
        claims.put("uuid", token);
        return JWTUtil.createToken(claims, getSigner());
    }

    public void verifyToken(LoginUser loginUser) {
        long expireTime = loginUser.getExpireTime();
        long currentTime = System.currentTimeMillis();
        if (expireTime - currentTime <= MILLIS_MINUTE_TEN) {
            refreshToken(loginUser);
        }
    }

    public void refreshToken(LoginUser loginUser) {
        loginUser.setLoginTime(System.currentTimeMillis());
        loginUser.setExpireTime(loginUser.getLoginTime() + expireTime * MILLIS_MINUTE);
        String userKey = getTokenKey(loginUser.getToken());
        redisCache.setCacheObject(userKey, loginUser, expireTime, TimeUnit.MINUTES);
    }

    private String getToken(HttpServletRequest request) {
        String token = request.getHeader(header);
        if (StringUtils.isNotEmpty(token) && token.startsWith(Constants.TOKEN_PREFIX)) {
            token = token.replace(Constants.TOKEN_PREFIX, "");
        }
        return token;
    }

    private String getTokenKey(String uuid) {
        return CacheConstants.LOGIN_TOKEN_KEY + uuid;
    }

    /**
     * 把当前请求的 IP、归属地、浏览器、OS 写入 LoginUser，
     * 随后 refreshToken 会一并存进 Redis，在线用户列表才能展示。
     */
    private void setUserAgent(LoginUser user) {
        UserAgent userAgent = UserAgent.parseUserAgentString(
                ServletUtils.getRequest().getHeader("User-Agent"));

        String ip = IpUtils.getIpAddr(ServletUtils.getRequest());
        user.setIpaddr(ip);
        user.setLoginLocation(AddressUtils.getRealAddressByIP(ip));
        user.setBrowser(userAgent.getBrowser().getName());
        user.setOs(userAgent.getOperatingSystem().getName());
    }

}
