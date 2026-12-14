package com.berry.backend.common.infra.audit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 审计日志默认存储：输出到 SLF4J，开箱即用，无需数据库表。
 * <p>
 * 如需持久化，实现 {@link AuditLogStorage} 并注册为 Bean 即可覆盖。
 */
@Slf4j
@Component
public class Slf4jAuditLogStorage implements AuditLogStorage {

    @Override
    public void save(AuditLogRecord record) {
        log.info("[AUDIT] module={} | operation={} | bizKey={} | user={} | ip={} | status={} | duration={}ms | error={}",
                record.getModule(),
                record.getOperation(),
                record.getBizKey(),
                record.getUsername(),
                record.getIp(),
                record.getStatus(),
                record.getDurationMs(),
                record.getErrorMsg());
    }
}
