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
    private double damageMultiplier = 1.0;
    private double lootSpeed = 1.0;

    public static StatComponent defaults() {
        StatComponent component = new StatComponent();
        component.setWalkSpeed(PhysicsConstants.WALK_SPEED);
        component.setSprintSpeed(PhysicsConstants.SPRINT_SPEED);
        component.setCrouchSpeed(PhysicsConstants.CROUCH_SPEED);
        component.setJumpSpeed(PhysicsConstants.JUMP_SPEED);
        component.setDamageMultiplier(1.0);
        component.setLootSpeed(1.0);
        return component;
    }
}
