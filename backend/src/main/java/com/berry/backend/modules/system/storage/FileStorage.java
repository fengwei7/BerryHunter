package com.berry.backend.modules.system.storage;

import com.berry.backend.modules.system.entity.SysFile;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 通用文件存储抽象：本期 local，OSS 只换实现（file.storage.type 切换），业务代码零改动
 */
public interface FileStorage {

    /**
     * 存储文件
     *
     * @param data     文件字节
     * @param ext      扩展名（不含点，如 png）
     * @param mimeType MIME 类型
     * @return 存储结果（storageType/storageKey/url）
     */
    StoredFile store(byte[] data, String ext, String mimeType);

    /** 按存储记录解析当前访问 URL（存储迁移后 url 可重算） */
    String resolveUrl(SysFile file);

    /** 物理删除文件（本地磁盘或对象存储） */
    void delete(SysFile file);

    @Data
    @AllArgsConstructor
    class StoredFile {
        private String storageType;
        private String storageKey;
        private String url;
    }
}