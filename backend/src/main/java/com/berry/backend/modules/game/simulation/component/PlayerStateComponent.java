package com.berry.backend.modules.game.simulation.component;

import com.berry.backend.modules.game.simulation.protocol.PlayerState;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlayerStateComponent {
    private PlayerState state = PlayerState.IDLE;
    private boolean onGround = true;
}
