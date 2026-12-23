package com.berry.backend.modules.game.simulation.component;

import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StatComponent {
    private double walkSpeed;
    private double sprintSpeed;
    private double crouchSpeed;
    private double jumpSpeed;

    public static StatComponent defaults() {
        return new StatComponent(
                PhysicsConstants.WALK_SPEED,
                PhysicsConstants.SPRINT_SPEED,
                PhysicsConstants.CROUCH_SPEED,
                PhysicsConstants.JUMP_SPEED);
    }
}
