package com.berry.backend.modules.system.storage;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.system.entity.SysFile;
import com.berry.backend.modules.system.exception.SystemErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 本地磁盘存储：随机 UUID 文件名（不可猜测的 capability URL），
 * 经 /files/** 静态映射直出，不走 token
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "file.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    private static final DateTimeFormatter MONTH_DIR = DateTimeFormatter.ofPattern("yyyyMM");

    private final StorageProperties properties;

    @Override
    public StoredFile store(byte[] data, String ext, String mimeType) {
        String key = LocalDate.now().format(MONTH_DIR) + "/" + UUID.randomUUID() + "." + ext;
        Path target = Paths.get(properties.getLocal().getBaseDir()).resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, data);
        } catch (IOException e) {
            log.error("文件写入失败: {}", target, e);
            throw new BusinessException(SystemErrorCode.FILE_STORAGE_FAILED);
        }
        return new StoredFile("local", key, "/files/" + key);
    }

    @Override
    public String resolveUrl(SysFile file) {
        return "/files/" + file.getStorageKey();
    }

    @Override
    public void delete(SysFile file) {
        if (file == null || file.getStorageKey() == null) {
            return;
        }
        Path target = Paths.get(properties.getLocal().getBaseDir()).resolve(file.getStorageKey());
        try {
            boolean deleted = Files.deleteIfExists(target);
            if (deleted) {
                log.info("本地文件已删除: {}", target);
            }
        } catch (IOException e) {
            log.warn("本地文件删除失败: {}, err={}", target, e.getMessage());
        }
    }
}