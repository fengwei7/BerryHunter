package com.berry.backend.modules.game.service;

import com.berry.backend.modules.game.websocket.GameFrame;

/**
 * 游戏战局编排服务：帧入口、房间生命周期、出站投递。
 */
public interface GameRaidService {

    void handleFrame(Long userId, String userCode, String sessionId, GameFrame frame);

    void handleDisconnect(Long userId, String userCode, String sessionId);

    /** 新 WS 会话建立：取消该用户待执行的断线清理，保留原房间等待重连 */
    void handleSessionConnected(Long userId, String userCode, String sessionId);
}
