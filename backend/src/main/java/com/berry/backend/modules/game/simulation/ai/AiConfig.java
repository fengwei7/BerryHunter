package com.berry.backend.modules.game.simulation.ai;

import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.component.AiRank;

import java.util.Map;

/**
 * AI 等级配置（视野/射程/移速/生命/武器等，后续接配置表）。
 */
public final class AiConfig {

    public record RankStats(
            int maxHealth,
            double moveSpeed,
            double visionRange,
            double attackRange,
            double preferredRange,
            int weaponSlot,
            double aimJitterDegrees) {
    }

    private final Map<AiRank, RankStats> stats;

    public AiConfig(Map<AiRank, RankStats> stats) {
        this.stats = Map.copyOf(stats);
    }

    public RankStats stats(AiRank rank) {
        RankStats result = stats.get(rank);
        if (result == null) {
            throw new IllegalArgumentException("Missing AI rank stats: " + rank);
        }
        return result;
    }

    public static AiConfig defaults() {
        return new AiConfig(Map.of(
                AiRank.SCAV, new RankStats(50, 120.0, 420.0, 360.0, 220.0, 1, 5.0),
                AiRank.RAIDER, new RankStats(80, 160.0, 520.0, 420.0, 260.0, 0, 3.0),
                AiRank.BOSS, new RankStats(150, 140.0, 600.0, 480.0, 280.0, 0, 2.0)));
    }

    public String weaponId(AiRank rank, CombatConfig combatConfig) {
        RankStats rankStats = stats(rank);
        if (rankStats.weaponSlot() < 0 || rankStats.weaponSlot() >= combatConfig.defaultLoadout().size()) {
            return combatConfig.defaultLoadout().get(0);
        }
        return combatConfig.defaultLoadout().get(rankStats.weaponSlot());
    }
}
