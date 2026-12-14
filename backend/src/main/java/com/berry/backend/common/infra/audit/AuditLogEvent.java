package com.berry.backend.common.infra.audit;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

/**
 * 审计日志事件：由切面发布，监听器异步消费落库。
 */
@Getter
public class AuditLogEvent extends ApplicationEvent {

    private final AuditLogRecord record;

    public AuditLogEvent(Object source, AuditLogRecord record) {
        super(source);
        this.record = record;
    }
}
