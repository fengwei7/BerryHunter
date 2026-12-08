package com.berry.backend.common.event;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户会话被回收事件（禁用/删除/改密/登出）
 * <p>
 * system 模块发布，chat 模块监听关闭 WS 连接，避免模块间直接依赖
 */
@Getter
@AllArgsConstructor
public class UserSessionRevokedEvent {

    private final Long userId;

    private final String reason;
}