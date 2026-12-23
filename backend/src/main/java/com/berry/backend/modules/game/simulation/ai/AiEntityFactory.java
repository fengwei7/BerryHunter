package com.berry.backend.modules.game.simulation.ai;

import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.WeaponHolderFactory;
import com.berry.backend.modules.game.simulation.component.AiComponent;
import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.component.ArmorComponent;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.component.PlayerStateComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.component.WeaponHolderComponent;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.PlayerState;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.World;

/**
 * AI 实体生成工厂（构建与玩家共用碰撞/武器/生命组件）。
 */
public final class AiEntityFactory {

    private AiEntityFactory() {
    }

    public static SimEntity spawn(World world, AiRank rank, double x, double y,
                                  AiConfig aiConfig, CombatConfig combatConfig) {
        AiConfig.RankStats rankStats = aiConfig.stats(rank);
        SimEntity entity = world.spawn(EntityType.AI);
        entity.put(AiComponent.class, new AiComponent(rank));
        entity.put(TransformComponent.class, new TransformComponent(x, y));
        entity.put(VelocityComponent.class, new VelocityComponent(0, 0));
        entity.put(ColliderComponent.class, new ColliderComponent(
                PhysicsConstants.PLAYER_WIDTH, PhysicsConstants.PLAYER_HEIGHT));
        entity.put(InputComponent.class, new InputComponent());
        entity.put(HealthComponent.class, new HealthComponent(rankStats.maxHealth(), rankStats.maxHealth()));
        StatComponent stat = StatComponent.defaults();
        stat.setWalkSpeed(rankStats.moveSpeed());
        stat.setSprintSpeed(rankStats.moveSpeed());
        stat.setCrouchSpeed(rankStats.moveSpeed() * 0.5);
        stat.setJumpSpeed(PhysicsConstants.JUMP_SPEED);
        entity.put(StatComponent.class, stat);
        entity.put(ArmorComponent.class, new ArmorComponent(0, 0, false, false));
        entity.put(PlayerStateComponent.class, new PlayerStateComponent(PlayerState.IDLE, true));
        WeaponHolderComponent holder = WeaponHolderFactory.createDefault(combatConfig);
        holder.setActiveSlot(Math.max(0, Math.min(holder.getSlots().size() - 1, rankStats.weaponSlot())));
        entity.put(WeaponHolderComponent.class, holder);
        return entity;
    }
}
