package com.zhq.taskforge.web.controller.system;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.core.domain.entity.SysUser;
import com.zhq.taskforge.common.core.domain.model.LoginUser;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.framework.web.service.TokenService;
import com.zhq.taskforge.system.domain.OAuth2Agree;
import com.zhq.taskforge.system.domain.OAuth2Client;
import com.zhq.taskforge.system.domain.bo.OAuth2TokenBo;
import com.zhq.taskforge.system.service.IOAuth2Service;
import com.zhq.taskforge.system.service.ISysUserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/oauth2")
@Tag(name = "OAuth2 授权服务器")
public class OAuth2Controller {

    @Autowired
    private IOAuth2Service oauth2Service;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private TokenService tokenService;

    /**
     * 授权端点（需登录）。
     * 未同意：needAgree=true；已同意：返回 redirectUrl（含 code）。
     */
    @GetMapping("/authorize")
    @Operation(summary = "OAuth2 授权码")
    public R<Map<String, Object>> authorize(
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "response_type", required = false, defaultValue = "code") String responseType) {

        if (!"code".equals(responseType)) {
            throw new ServiceException("仅支持 response_type=code");
        }
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }

        OAuth2Client client = oauth2Service.getClient(clientId);
        if (client == null) {
            throw new ServiceException("客户端不存在");
        }
        if (!StringUtils.hasText(client.getRedirectUri())
                || !client.getRedirectUri().equals(redirectUri)) {
            throw new ServiceException("redirect_uri 不匹配");
        }

        Map<String, Object> data = new HashMap<>();
        data.put("clientId", client.getClientId());
        data.put("clientName", client.getClientName());

        if (!oauth2Service.isAgree(userId, clientId)) {
            data.put("needAgree", true);
            return R.ok(data);
        }

        String code = oauth2Service.createCode(userId, clientId);
        StringBuilder redirect = new StringBuilder(client.getRedirectUri())
                .append(client.getRedirectUri().contains("?") ? "&" : "?")
                .append("code=").append(code);
        if (StringUtils.hasText(state)) {
            redirect.append("&state=").append(state);
        }
        data.put("needAgree", false);
        data.put("code", code);
        data.put("redirectUrl", redirect.toString());
        return R.ok(data);
    }

    @PostMapping("/agree")
    @Operation(summary = "同意 OAuth2 客户端")
    public R<Void> agree(@RequestBody OAuth2Agree body) {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }
        if (body == null || !StringUtils.hasText(body.getClientId())) {
            throw new ServiceException("clientId 不能为空");
        }
        oauth2Service.agree(userId, body.getClientId());
        return R.ok();
    }

    @PostMapping("/token")
    @Operation(summary = "授权码换 access_token")
    public R<Map<String, Object>> token(@RequestBody OAuth2TokenBo body) {
        if (body == null
                || !StringUtils.hasText(body.getClientId())
                || !StringUtils.hasText(body.getClientSecret())
                || !StringUtils.hasText(body.getCode())) {
            throw new ServiceException("client_id / client_secret / code 不能为空");
        }
        if (StringUtils.hasText(body.getGrantType())
                && !"authorization_code".equals(body.getGrantType())) {
            throw new ServiceException("仅支持 grant_type=authorization_code");
        }
        if (!oauth2Service.checkClientSecret(body.getClientId(), body.getClientSecret())) {
            throw new ServiceException("客户端密钥错误");
        }

        Long userId = oauth2Service.consumeCode(body.getCode(), body.getClientId());
        if (userId == null) {
            throw new ServiceException("授权码无效或已过期");
        }

        SysUser user = userService.selectUserById(userId);
        if (user == null || !StringUtils.hasText(user.getUserName())) {
            throw new ServiceException("用户不存在");
        }
        LoginUser loginUser = (LoginUser) userDetailsService.loadUserByUsername(user.getUserName());
        String accessToken = tokenService.createToken(loginUser);

        Map<String, Object> data = new HashMap<>();
        data.put("access_token", accessToken);
        data.put("token_type", "bearer");
        return R.ok(data);
    }

    @GetMapping("/client")
    @Operation(summary = "客户端信息")
    public R<OAuth2Client> client(@RequestParam("client_id") String clientId) {
        OAuth2Client client = oauth2Service.getClient(clientId);
        if (client == null) {
            throw new ServiceException("客户端不存在");
        }
        client.setClientSecret(null);
        return R.ok(client);
    }
}
