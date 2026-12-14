package com.berry.backend.common.infra.audit;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审计日志记录实体。
 */
@Data
public class AuditLogRecord {

    private Long id;
    private String module;
    private String operation;
    private String bizKey;
    private Long userId;
    private String username;
    private String ip;
    private String userAgent;
    private String params;
    private String result;
    private Long durationMs;
    private Integer status;
    private String errorMsg;
    private LocalDateTime createTime;
}
