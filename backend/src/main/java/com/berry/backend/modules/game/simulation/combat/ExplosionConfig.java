package com.berry.backend.modules.game.simulation.combat;

/**
 * 爆炸与投掷物配置。
 */
public record ExplosionConfig(
        double radius,
        int damage,
        int fragmentCount,
        int fragmentDamage,
        double fragmentSpeed,
        double fragmentPenetration,
        int fuseTicks,
        double throwSpeed,
        double gravity,
        double bounceDamping,
        double knockback,
        double occludedDamageFactor,
        double fragmentSpreadDegrees) {
}
