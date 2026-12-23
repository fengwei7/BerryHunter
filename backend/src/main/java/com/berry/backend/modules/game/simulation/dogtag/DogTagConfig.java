package com.berry.backend.modules.game.simulation.dogtag;

/**
 * 狗牌抽卡配置（默认示例；叠加上限/数值平衡后续统一调）。
 */
public record DogTagConfig(
        double scavDrawChance,
        int scavAffixCount,
        int bossMinDraw,
        int bossExtraDraw,
        int bossAffixMin,
        int bossAffixExtra,
        int itemLevel) {

    public static DogTagConfig defaults() {
        return new DogTagConfig(1.0, 1, 2, 1, 2, 1, 1);
    }
}
