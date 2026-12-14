package com.berry.backend.common.infra.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 审计日志事件监听器：异步消费，避免阻塞主业务线程。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditLogEventListener {

    private final AuditLogStorage auditLogStorage;

    @EventListener
    @Async
    public void onAuditLogEvent(AuditLogEvent event) {
        try {
            auditLogStorage.save(event.getRecord());
        } catch (Exception e) {
            log.error("Audit log save failed: {}", event.getRecord(), e);
        }
    }
}
