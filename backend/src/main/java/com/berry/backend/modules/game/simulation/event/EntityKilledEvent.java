package com.berry.backend.modules.game.simulation.event;

import com.berry.backend.modules.game.simulation.world.SimEntity;

/**
 * 内部击杀事件（用于狗牌抽卡等房间内订阅）。
 */
public record EntityKilledEvent(SimEntity killer, SimEntity victim, String source) {
}
