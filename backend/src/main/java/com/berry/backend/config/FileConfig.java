package com.berry.backend.config;

import com.berry.backend.modules.system.storage.StorageProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * 通用文件静态资源映射：/files/** → 本地存储根目录
 * <p>
 * 仅 local 存储实现需要；OSS 实现下前端直接用外链。
 * 访问安全依赖随机 UUID 文件名（capability URL），SaTokenConfig 已放行 /files/**。
 */
@Configuration
@RequiredArgsConstructor
public class FileConfig implements WebMvcConfigurer {

    private final StorageProperties storageProperties;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String baseDir = Paths.get(storageProperties.getLocal().getBaseDir()).toAbsolutePath().normalize().toString();
        registry.addResourceHandler("/files/**")
                .addResourceLocations("file:" + baseDir + "/");
    }
}