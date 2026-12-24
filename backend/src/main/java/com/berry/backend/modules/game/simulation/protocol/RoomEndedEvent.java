package com.berry.backend.modules.game.simulation.protocol;

import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidResultSummary;

import java.util.List;
import java.util.Map;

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
        List<String> deployedWeaponCodes,
        Map<String, Double> deployedWeaponDurability,
        Map<String, Integer> deployedAmmoRemaining) {

    public RoomEndedEvent(String roomCode, String raidCode, String userCode, String mapTemplateCode,
                          String mapSeed, String mapMode, String layoutHash, String configVersion,
                          RaidResultSummary result, List<String> deployedWeaponCodes) {
        this(roomCode, raidCode, userCode, mapTemplateCode, mapSeed, mapMode, layoutHash, configVersion,
                result, deployedWeaponCodes, Map.of(), Map.of());
    }

    public RoomEndedEvent(String roomCode, String raidCode, String userCode, String mapTemplateCode,
                          String mapSeed, String mapMode, String layoutHash, String configVersion,
                          RaidResultSummary result, List<String> deployedWeaponCodes,
                          Map<String, Double> deployedWeaponDurability) {
        this(roomCode, raidCode, userCode, mapTemplateCode, mapSeed, mapMode, layoutHash, configVersion,
                result, deployedWeaponCodes, deployedWeaponDurability, Map.of());
    }

    public RoomEndedEvent {
        deployedWeaponCodes = deployedWeaponCodes == null ? List.of() : List.copyOf(deployedWeaponCodes);
        deployedWeaponDurability = deployedWeaponDurability == null
                ? Map.of() : Map.copyOf(deployedWeaponDurability);
        deployedAmmoRemaining = deployedAmmoRemaining == null
                ? Map.of() : Map.copyOf(deployedAmmoRemaining);
    }
}
