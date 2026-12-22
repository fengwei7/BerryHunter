package com.berry.backend.modules.game.dto;

import lombok.Data;

/**
 * 藏身处增量同步入参
 */
@Data
public class SyncHideoutDTO {

    /** 变更内容 JSON */
    private String changes;

    /** 客户端基于的版本号 */
    private Integer baseVersion;
}
