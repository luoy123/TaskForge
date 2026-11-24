package com.zhq.taskforge.framework.config;

import java.io.File;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.zhq.taskforge.common.config.TaskForgeConfig;

/**
 * 把 /profile/** 映射到本地上传根目录，供头像等直链访问。
 */
@Configuration
public class ResourcesConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String profile = TaskForgeConfig.getProfile();
        if (profile == null || profile.isBlank()) {
            return;
        }
        File dir = new File(profile);
        String absolute = dir.isAbsolute() ? dir.getPath() : dir.getAbsolutePath();
        String location = "file:" + absolute.replace("\\", "/");
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/profile/**").addResourceLocations(location);
    }
}
