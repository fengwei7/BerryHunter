package com.berry.backend.modules.game.simulation.protocol;

import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidResultSummary;

import java.util.List;

/**
 * 房间结束事件（交给控制面做结算持久化；模拟核心不依赖 DB）。
 */
public record RoomEndedEvent(
        String roomCode,
        String raidCode,
        String userCode,
        String mapTemplateCode,
        String mapSeed,
        String mapMode,
        String layoutHash,
        String configVersion,
        RaidResultSummary result,
        List<String> deployedWeaponCodes) {

    public RoomEndedEvent {
        deployedWeaponCodes = deployedWeaponCodes == null ? List.of() : List.copyOf(deployedWeaponCodes);
    }
}
