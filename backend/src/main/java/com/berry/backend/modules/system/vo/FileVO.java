package com.berry.backend.modules.system.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通用文件上传返回（以 fileCode 对外，不暴露内部 id）
 */
@Data
public class FileVO {

    private String fileCode;

    private String url;

    private Integer width;

    private Integer height;

    private Long size;

    // ----- 管理列表扩展字段 -----

    private String originalName;

    private String mimeType;

    private Long uploaderId;

    private LocalDateTime createTime;
}