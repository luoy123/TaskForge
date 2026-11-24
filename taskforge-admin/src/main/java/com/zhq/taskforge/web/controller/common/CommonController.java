package com.zhq.taskforge.web.controller.common;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.config.TaskForgeConfig;
import com.zhq.taskforge.common.exception.ServiceException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 通用下载：只允许 profile 目录内的相对路径，拒绝 .. 逃逸。
 */
@RestController
@RequestMapping("/common")
@Tag(name = "通用")
public class CommonController {

    /**
     * @param path 相对 TaskForgeConfig.profile，如 avatar/2026/11/24/xxx.png
     */
    @GetMapping("/download")
    @Operation(summary = "按相对路径下载（限 profile 内）")
    public void download(@RequestParam String path, HttpServletResponse response) throws Exception {
        if (!StringUtils.hasText(path)) {
            throw new ServiceException("path 不能为空");
        }
        if (path.contains("..") || path.startsWith("/") || path.startsWith("\\") || path.contains(":")) {
            throw new ServiceException("非法路径");
        }

        Path profile = Path.of(TaskForgeConfig.getProfile()).toAbsolutePath().normalize();
        Path target = profile.resolve(path).normalize();
        if (!target.startsWith(profile)) {
            throw new ServiceException("非法路径");
        }
        File file = target.toFile();
        if (!file.exists() || !file.isFile()) {
            throw new ServiceException("文件不存在");
        }

        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition",
                "attachment; filename=" + URLEncoder.encode(file.getName(), StandardCharsets.UTF_8));
        Files.copy(target, response.getOutputStream());
    }
}