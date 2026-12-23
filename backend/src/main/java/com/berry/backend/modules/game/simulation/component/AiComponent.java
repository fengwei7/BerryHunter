package com.berry.backend.modules.game.simulation.component;

import lombok.Data;

/**
 * AI 运行时状态。
 */
@Data
public class AiComponent {
    private AiRank rank = AiRank.SCAV;
    private AiState state = AiState.IDLE;
    private Long targetEntityId;
    private double lastKnownX;
    private double lastKnownY;
    private int alertTicksRemaining;
    private int attackCooldownTicks;
    private int perceptionCooldownTicks;
    private int fleeTicksRemaining;

    public AiComponent() {
    }

    public AiComponent(AiRank rank) {
        this.rank = rank;
    }
}
