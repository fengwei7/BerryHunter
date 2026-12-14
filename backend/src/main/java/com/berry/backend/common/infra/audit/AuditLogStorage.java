package com.berry.backend.common.infra.audit;

/**
 * 审计日志存储接口：默认提供日志打印实现，可替换为数据库存储。
 */
public interface AuditLogStorage {

    void save(AuditLogRecord record);
}
