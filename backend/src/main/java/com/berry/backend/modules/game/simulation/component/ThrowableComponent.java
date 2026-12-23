package com.berry.backend.modules.game.simulation.component;

import com.berry.backend.modules.game.simulation.combat.ExplosionConfig;
import lombok.Data;

/**
 * 投掷物运行时数据。
 */
@Data
public class ThrowableComponent {
    private long ownerEntityId;
    private String ownerEntityCode;
    private int fuseTicksRemaining;
    private ExplosionConfig explosion;
    private boolean bounced;
}
