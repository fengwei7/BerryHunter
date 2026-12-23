package com.berry.backend.modules.game.simulation.component;

import lombok.Data;

/**
 * 局内统计组件（击杀等，用于结算）。
 */
@Data
public class PlayerStatsComponent {
    private int killsAi;
    private int killsPlayer;
}
