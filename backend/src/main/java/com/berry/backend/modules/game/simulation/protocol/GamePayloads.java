package com.berry.backend.modules.game.simulation.protocol;

import com.berry.backend.modules.game.simulation.affix.AffixInstance;
import com.berry.backend.modules.game.simulation.item.ItemInstance;

import java.util.List;

/**
 * 游戏模拟层协议载荷记录（客户端只出现 *Code，不暴露数据库主键）。
 */
public final class GamePayloads {

    private GamePayloads() {
    }

    public record RoomPlayerInfo(String userCode, String entityCode, boolean ready) {
    }

    public record RoomStatePayload(String roomCode, String status, int maxPlayers,
                                   List<RoomPlayerInfo> players) {
    }

    public record ChunkPlacement(String chunkCode, int x, int y) {
    }

    public record ExtractPointInfo(String code, int x, int y, String type) {
    }

    public record MapGeometryPayload(int widthTiles, int heightTiles, int tileSize, List<String> rows) {
    }

    public record RaidStartPayload(
            int protocolVersion,
            String roomCode,
            String raidCode,
            String mapTemplateCode,
            String mapMode,
            String mapSeed,
            String layoutHash,
            List<ChunkPlacement> chunks,
            List<ExtractPointInfo> extractPoints,
            MapGeometryPayload mapGeometry,
            String configVersion,
            long startTick,
            int tickRate,
            int snapshotEveryTicks,
            int durationSeconds,
            long serverTime) {
    }

    public record WeaponSnapshot(String weaponCode, String name, int ammoInMag, int reserveAmmo,
                                 int durability, int maxDurability,
                                 String caliber, String loadedAmmoId, String loadedAmmoName,
                                 String selectedAmmoId, String selectedAmmoName) {
    }

    public record PlayerSnapshot(
            String entityCode,
            String userCode,
            double x,
            double y,
            double vx,
            double vy,
            String state,
            boolean onGround,
            long lastProcessedSeq,
            int health,
            List<ItemInstance> inventory,
            int activeWeaponSlot,
            List<WeaponSnapshot> weapons,
            double walkSpeed,
            double sprintSpeed,
            double crouchSpeed,
            double jumpSpeed) {
    }

    public record EntitySnapshot(
            String entityCode,
            String entityType,
            double x,
            double y,
            double vx,
            double vy,
            String state,
            boolean onGround,
            int health) {
    }

    public record ContainerSnapshot(
            String containerCode,
            String containerType,
            double x,
            double y,
            String state,
            int searchTicksRemaining,
            List<ItemInstance> items) {
    }

    public record RaidSnapshotPayload(long tick, long serverTime, List<PlayerSnapshot> players,
                                      List<EntitySnapshot> ai, List<ContainerSnapshot> containers) {
    }

    public record RaidChunkPayload(
            int chunkIndex,
            String chunkCode,
            int originTileX,
            int widthTiles,
            int heightTiles,
            int tileSize,
            List<String> rows,
            List<ExtractPointInfo> extractPoints) {
    }

    public record RaidResultSummary(String raidCode, String status, int durationSeconds,
                                    int killsAi, List<ItemInstance> extractedItems,
                                    List<ItemInstance> lostItems, List<ItemInstance> dogTags) {
    }

    public record RaidEndPayload(String roomCode, String raidCode, String status, RaidResultSummary result) {
    }

    public record ErrorPayload(int code, String message) {
    }

    public record PongPayload(long serverTime) {
    }

    public record RaidEventEntry(String type, Object data) {
    }

    public record RaidEventPayload(long eventCode, long tick, List<RaidEventEntry> events) {
    }

    public record ProjectileFiredEvent(String entityCode, String weaponId,
                                       double originX, double originY, double angle) {
    }

    public record ReloadEvent(String entityCode, String weaponId, int reloadTicks) {
    }

    public record HitEvent(String attackerCode, String targetCode, String limb, int damage,
                           int armorDamage, String weaponId, double x, double y) {
    }

    public record DamageEvent(String targetCode, int damage, int healthAfter, boolean killed) {
    }

    public record EntityDiedEvent(String entityCode, String killerCode, String cause) {
    }

    public record ThrowableThrownEvent(String ownerCode, String throwableCode, int fuseTicks) {
    }

    public record ExplosionEvent(String entityCode, double x, double y, double radius) {
    }

    public record ContainerSearchedEvent(String containerCode, List<ItemInstance> items) {
    }

    public record ItemPickedUpEvent(String userCode, String containerCode, String itemInstanceCode, String itemId) {
    }

    public record DogTagDrawnEvent(String userCode, String itemInstanceCode, String itemId,
                                   List<AffixInstance> affixes) {
    }

    public record ItemUsedEvent(String userCode, String itemInstanceCode, String itemId,
                                int healAmount, int healthAfter) {
    }
}
