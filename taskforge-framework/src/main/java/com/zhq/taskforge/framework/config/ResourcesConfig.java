package com.zhq.taskforge.framework.config;

import java.io.File;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.zhq.taskforge.common.config.TaskForgeConfig;

/**
 * 仅把 /profile/avatar/** 映射到本地上传目录的 avatar 子目录，供用户头像直链访问；
 * 项目附件、公共文件、模板等统一走带鉴权的下载接口，避免绕权直访。
 */
@Configuration
public class ResourcesConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String profile = TaskForgeConfig.getProfile();
        if (profile == null || profile.isBlank()) {
            return;
        }
        File dir = new File(profile, "avatar");
        String absolute = dir.isAbsolute() ? dir.getPath() : dir.getAbsolutePath();
        String location = "file:" + absolute.replace("\\", "/");
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/profile/avatar/**").addResourceLocations(location);
    }
}
