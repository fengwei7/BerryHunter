package com.berry.backend.modules.game.simulation.protocol;

import java.util.List;

/**
 * 游戏模拟层协议载荷记录（客户端只出现 *Code，不暴露数据库主键）。
 */
public final class GamePayloads {

    private GamePayloads() {
    }

    public record RoomPlayerInfo(String userCode, String entityCode, boolean ready) {
    }

    public record RoomStatePayload(String roomCode, String status, List<RoomPlayerInfo> players) {
    }

    public record ChunkPlacement(String chunkCode, int x, int y) {
    }

    public record ExtractPointInfo(String code, int x, int y, String type) {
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
            String configVersion,
            long startTick,
            int tickRate,
            int snapshotEveryTicks,
            int durationSeconds,
            long serverTime) {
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
            long lastProcessedSeq) {
    }

    public record RaidSnapshotPayload(long tick, long serverTime, List<PlayerSnapshot> players) {
    }

    public record RaidResultSummary(String raidCode, String status, int durationSeconds) {
    }

    public record RaidEndPayload(String roomCode, String raidCode, String status, RaidResultSummary result) {
    }

    public record ErrorPayload(int code, String message) {
    }

    public record PongPayload(long serverTime) {
    }
}
