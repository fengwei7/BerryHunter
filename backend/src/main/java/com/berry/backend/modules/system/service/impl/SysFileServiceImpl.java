package com.berry.backend.modules.system.service.impl;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.util.CodeGenerator;
import com.berry.backend.modules.system.entity.SysFile;
import com.berry.backend.modules.system.repository.SysFileRepository;
import com.berry.backend.modules.system.service.SysFileService;
import com.berry.backend.modules.system.storage.FileStorage;
import com.berry.backend.modules.system.vo.FileVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysFileServiceImpl implements SysFileService {

    /** 图片最大字节数（5MB） */
    private static final long IMAGE_MAX_SIZE = 5L * 1024 * 1024;

    /** 允许的 MIME → 扩展名（白名单防 html/svg 等可执行内容经静态映射 XSS） */
    private static final Map<String, String> ALLOWED_TYPES = new HashMap<>();

    static {
        ALLOWED_TYPES.put("image/jpeg", "jpg");
        ALLOWED_TYPES.put("image/png", "png");
        ALLOWED_TYPES.put("image/gif", "gif");
        ALLOWED_TYPES.put("image/webp", "webp");
    }

    private final SysFileRepository sysFileRepository;
    private final FileStorage fileStorage;
    private final CodeGenerator codeGenerator;

    @Override
    public FileVO upload(MultipartFile file, Long uploaderId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "文件为空");
        }
        if (file.getSize() > IMAGE_MAX_SIZE) {
            throw new BusinessException(400, "图片不能超过 5MB");
        }
        String ext = ALLOWED_TYPES.get(file.getContentType());
        if (ext == null) {
            throw new BusinessException(400, "仅支持 jpg/png/gif/webp 图片");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("文件读取失败", e);
        }

        // 宽高读取（webp 无 ImageIO 解码器时返回 0，前端以 naturalWidth 兜底）
        int width = 0;
        int height = 0;
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image != null) {
                width = image.getWidth();
                height = image.getHeight();
            }
        } catch (IOException e) {
            log.warn("图片宽高读取失败: {}", file.getOriginalFilename());
        }

        FileStorage.StoredFile stored = fileStorage.store(bytes, ext, file.getContentType());
        SysFile entity = new SysFile();
        entity.setCode(codeGenerator.get());
        entity.setUploaderId(uploaderId);
        entity.setOriginalName(file.getOriginalFilename());
        entity.setStorageType(stored.getStorageType());
        entity.setStorageKey(stored.getStorageKey());
        entity.setUrl(stored.getUrl());
        entity.setSize(file.getSize());
        entity.setMimeType(file.getContentType());
        sysFileRepository.save(entity);

        FileVO vo = new FileVO();
        vo.setFileCode(entity.getCode());
        vo.setUrl(stored.getUrl());
        vo.setWidth(width);
        vo.setHeight(height);
        vo.setSize(file.getSize());
        return vo;
    }

    @Override
    public SysFile requireOwnFile(String fileCode, Long userId) {
        SysFile file = sysFileRepository.findByCode(fileCode);
        if (file == null) {
            throw new BusinessException(400, "文件不存在");
        }
        if (!file.getUploaderId().equals(userId)) {
            throw new BusinessException(403, "不能引用他人上传的文件");
        }
        return file;
    }
}