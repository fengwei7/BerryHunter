package com.berry.backend.modules.system.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.system.exception.SystemErrorCode;
import com.berry.backend.common.util.CodeGenerator;
import com.berry.backend.modules.system.entity.SysFile;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysFileRepository;
import com.berry.backend.modules.system.repository.SysUserRepository;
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
import java.time.LocalDate;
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
    private final SysUserRepository sysUserRepository;
    private final FileStorage fileStorage;
    private final CodeGenerator codeGenerator;

    @Override
    public FileVO upload(MultipartFile file, Long uploaderId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(SystemErrorCode.FILE_EMPTY);
        }
        if (file.getSize() > IMAGE_MAX_SIZE) {
            throw new BusinessException(SystemErrorCode.FILE_TOO_LARGE, "5MB");
        }
        String ext = ALLOWED_TYPES.get(file.getContentType());
        if (ext == null) {
            throw new BusinessException(SystemErrorCode.FILE_TYPE_NOT_SUPPORTED, "jpg/png/gif/webp");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(SystemErrorCode.FILE_READ_FAILED, e);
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
            throw new BusinessException(SystemErrorCode.FILE_NOT_FOUND);
        }
        if (!file.getUploaderId().equals(userId)) {
            throw new BusinessException(SystemErrorCode.FILE_ACCESS_DENIED);
        }
        return file;
    }

    @Override
    public Page<FileVO> list(String uploaderCode, LocalDate startDate, LocalDate endDate,
                             String fileName, int page, int size) {
        Long uploaderId = null;
        if (uploaderCode != null && !uploaderCode.isEmpty()) {
            SysUser user = sysUserRepository.findByCode(uploaderCode);
            uploaderId = user != null ? user.getId() : -1L; // -1 表示无匹配，查不出数据
        }
        Page<SysFile> entityPage = sysFileRepository.page(uploaderId, startDate, endDate, fileName,
                new Page<>(page, size));
        Page<FileVO> voPage = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        voPage.setRecords(entityPage.getRecords().stream().map(this::toFileVO).collect(java.util.stream.Collectors.toList()));
        return voPage;
    }

    @Override
    public void delete(String fileCode) {
        SysFile file = sysFileRepository.findByCode(fileCode);
        if (file == null) {
            throw new BusinessException(SystemErrorCode.FILE_NOT_FOUND);
        }
        // 先删物理文件（失败只打日志，不影响 DB 事务）
        fileStorage.delete(file);
        // 再删数据库记录
        sysFileRepository.deleteById(file.getId());
        log.info("文件已删除: code={}, storageKey={}", fileCode, file.getStorageKey());
    }

    private FileVO toFileVO(SysFile entity) {
        FileVO vo = new FileVO();
        vo.setFileCode(entity.getCode());
        vo.setUrl(fileStorage.resolveUrl(entity));
        vo.setSize(entity.getSize());
        vo.setOriginalName(entity.getOriginalName());
        vo.setMimeType(entity.getMimeType());
        vo.setUploaderId(entity.getUploaderId());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }
}