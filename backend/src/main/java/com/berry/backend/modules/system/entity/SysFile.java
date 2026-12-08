package com.berry.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 通用文件实体：storage_type + storage_key 与访问 url 解耦，存储迁移时 url 可重算
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_sys_file")
public class SysFile extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 对外唯一编码（UUID），不暴露自增 id */
    private String code;

    private Long uploaderId;

    private String originalName;

    /** 存储实现标识：local（将来 oss/s3） */
    private String storageType;

    /** 存储内相对键 {yyyyMM}/{uuid}.{ext} */
    private String storageKey;

    /** 当前访问地址（派生值，可由 storageType+key 重算） */
    private String url;

    private Long size;

    private String mimeType;
}