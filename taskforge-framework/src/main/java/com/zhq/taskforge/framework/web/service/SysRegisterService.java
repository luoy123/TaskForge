package com.zhq.taskforge.framework.web.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.zhq.taskforge.common.core.domain.entity.SysUser;
import com.zhq.taskforge.common.core.domain.model.RegisterBody;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.system.service.ISysConfigService;
import com.zhq.taskforge.system.service.ISysUserService;

/**
 * 自助注册。开关：sys.account.registerUser = true
 */
@Component
public class SysRegisterService {

    @Autowired
    private ISysConfigService configService;

    @Autowired
    private ISysUserService userService;

    public void register(RegisterBody body) {
        String enabled = configService.selectSysConfigByKey("sys.account.registerUser");
        if (!"true".equalsIgnoreCase(enabled)) {
            throw new ServiceException("未开放注册");
        }
        if (body == null || !StringUtils.hasText(body.getUsername())
                || !StringUtils.hasText(body.getPassword())) {
            throw new ServiceException("用户名或密码不能为空");
        }
        String username = body.getUsername().trim();
        String password = body.getPassword();
        if (username.length() < 2 || username.length() > 20) {
            throw new ServiceException("用户名长度必须在 2～20");
        }
        if (password.length() < 5 || password.length() > 20) {
            throw new ServiceException("密码长度必须在 5～20");
        }

        SysUser check = new SysUser();
        check.setUserName(username);
        if (!userService.checkUserNameUnique(check)) {
            throw new ServiceException("注册账号已存在");
        }

        SysUser user = new SysUser();
        user.setUserName(username);
        user.setNickName(username);
        user.setPassword(password);
        user.setCreateBy(username);
        userService.registerUser(user);
    }
}
