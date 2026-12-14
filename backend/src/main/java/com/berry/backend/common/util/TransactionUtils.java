package com.berry.backend.common.util;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 事务工具：提供 afterCommit 能力，避免业务代码中重复定义。
 */
@Component
public class TransactionUtils {

    /**
     * 在事务提交后执行动作。无事务上下文时立即执行。
     * <p>
     * 典型场景：Service 落库后通过 WS 推送，必须保证 DB 提交后再广播，
     * 否则消费者可能读不到新数据。
     */
    public void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
