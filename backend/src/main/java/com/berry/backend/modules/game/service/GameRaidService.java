package com.berry.backend.modules.game.service;

import com.berry.backend.modules.game.websocket.GameFrame;

/**
 * 游戏战局编排服务：帧入口、房间生命周期、出站投递。
 */
public interface GameRaidService {

    void handleFrame(Long userId, String userCode, String sessionId, GameFrame frame);

    void handleDisconnect(Long userId, String userCode, String sessionId);
}
