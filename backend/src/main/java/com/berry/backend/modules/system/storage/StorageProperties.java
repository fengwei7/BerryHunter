package com.berry.backend.modules.system.storage;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 通用文件存储配置：file.storage.type 切换实现（local / 将来 oss）
 */
@Data
@Component
@ConfigurationProperties(prefix = "file.storage")
public class StorageProperties {

    /** 存储实现标识 */
    private String type = "local";

    private Local local = new Local();

    @Data
    public static class Local {
        /** 本地存储根目录（相对工作目录或绝对路径） */
        private String baseDir = "uploads";
    }
}