package com.berry.backend.modules.system.service;

import com.berry.backend.modules.system.entity.SysFile;
import com.berry.backend.modules.system.vo.FileVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 通用文件服务：各业务模块（chat 图片消息等）共用
 */
public interface SysFileService {

    /** 上传图片（jpg/png/gif/webp，≤5MB） */
    FileVO upload(MultipartFile file, Long uploaderId);

    /** 校验业务引用的文件：存在且为操作者本人上传 */
    SysFile requireOwnFile(String fileCode, Long userId);
}