package com.berry.backend.modules.game.service;

import com.berry.backend.modules.game.simulation.protocol.RoomEndedEvent;

/**
 * 战局结算持久化服务（控制面事务；模拟层通过回调调用）。
 */
public interface GameSettlementService {

    void settle(RoomEndedEvent event);
}
