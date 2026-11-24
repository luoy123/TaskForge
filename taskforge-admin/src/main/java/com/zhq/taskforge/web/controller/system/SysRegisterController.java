package com.zhq.taskforge.web.controller.system;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.core.domain.model.RegisterBody;
import com.zhq.taskforge.framework.web.service.SysRegisterService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 匿名注册。Security 已 permitAll /register。
 */
@RestController
@Tag(name = "注册")
public class SysRegisterController {

    @Autowired
    private SysRegisterService registerService;

    @PostMapping("/register")
    @Operation(summary = "自助注册")
    public R<Void> register(@RequestBody RegisterBody body) {
        registerService.register(body);
        return R.ok();
    }
}
