package com.berry.backend.modules.game.simulation.ai;

import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.CombatConstants;
import com.berry.backend.modules.game.simulation.component.AiComponent;
import com.berry.backend.modules.game.simulation.component.AiState;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.event.NoiseEvent;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.InputKeys;
import com.berry.backend.modules.game.simulation.random.RngStream;
import com.berry.backend.modules.game.simulation.system.WeaponSystem;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;
import com.berry.backend.modules.game.simulation.world.TileMap;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 系统：感知（视觉/听觉/记忆） -> 状态机（IDLE/ALERTED/COMBAT/FLEE） -> 移动输入 + 统一武器系统开火。
 */
public final class AiSystem implements System {

    public static final int ORDER = 25;
    private static final int ALERT_TICKS = 120;
    private static final int FLEE_TICKS = 120;
    private static final double PREFERRED_RANGE_TOLERANCE = 30.0;
    private static final double MELEE_RANGE = 20.0;
    private static final double FLEE_HEALTH_RATIO = 0.2;

    private final AiConfig aiConfig;
    private final CombatConfig combatConfig;
    private final WeaponSystem weaponSystem;

    public AiSystem(AiConfig aiConfig, CombatConfig combatConfig, WeaponSystem weaponSystem) {
        this.aiConfig = aiConfig;
        this.combatConfig = combatConfig;
        this.weaponSystem = weaponSystem;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void onAttach(RoomContext ctx) {
        ctx.events().subscribe(NoiseEvent.class, noise -> handleNoise(ctx, noise));
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        if (ctx.state() != RoomState.RUNNING) {
            return;
        }
        List<SimEntity> ais = new ArrayList<>();
        for (SimEntity entity : ctx.world().entities()) {
            if (entity.getType() == EntityType.AI) {
                ais.add(entity);
            }
        }
        for (SimEntity entity : ais) {
            updateAi(ctx, entity, tick);
        }
    }

    private void updateAi(RoomContext ctx, SimEntity entity, long tick) {
        AiComponent ai = entity.get(AiComponent.class);
        TransformComponent transform = entity.get(TransformComponent.class);
        ColliderComponent collider = entity.get(ColliderComponent.class);
        InputComponent input = entity.get(InputComponent.class);
        HealthComponent health = entity.get(HealthComponent.class);
        if (ai == null || transform == null || collider == null || input == null || health == null) {
            return;
        }
        if (health.getCurrent() <= 0) {
            input.setKeys(0);
            return;
        }
        AiConfig.RankStats stats = aiConfig.stats(ai.getRank());
        double centerX = transform.getX() + collider.getWidth() * 0.5;
        double centerY = transform.getY() + collider.getHeight() * 0.5;
        TileMap map = ctx.tileMap();

        if (ai.getState() != AiState.FLEE && health.getCurrent() <= health.getMax() * FLEE_HEALTH_RATIO) {
            ai.setState(AiState.FLEE);
            ai.setFleeTicksRemaining(FLEE_TICKS);
        }

        SimEntity target = null;
        if (ai.getTargetEntityId() != null) {
            SimEntity candidate = ctx.world().getById(ai.getTargetEntityId());
            if (isTargetValid(candidate)) {
                target = candidate;
            } else {
                ai.setTargetEntityId(null);
            }
        }
        if (target == null) {
            target = findVisibleTarget(ctx, entity, stats, centerX, centerY, map);
            if (target != null) {
                ai.setTargetEntityId(target.getId());
                ai.setState(AiState.COMBAT);
            }
        }

        if (target != null) {
            TransformComponent targetTransform = target.require(TransformComponent.class);
            ColliderComponent targetCollider = target.require(ColliderComponent.class);
            HealthComponent targetHealth = target.get(HealthComponent.class);
            if (targetHealth != null && targetHealth.getCurrent() <= 0) {
                ai.setTargetEntityId(null);
                target = null;
            } else {
                ai.setLastKnownX(targetTransform.getX() + targetCollider.getWidth() * 0.5);
                ai.setLastKnownY(targetTransform.getY() + targetCollider.getHeight() * 0.5);
            }
        }

        if (ai.getState() == AiState.FLEE) {
            ai.setFleeTicksRemaining(ai.getFleeTicksRemaining() - 1);
            double fleeX = ai.getLastKnownX();
            int keys = fleeX >= centerX ? InputKeys.LEFT : InputKeys.RIGHT;
            input.setKeys(keys);
            if (ai.getFleeTicksRemaining() <= 0) {
                ai.setState(target == null ? AiState.IDLE : AiState.COMBAT);
            }
            return;
        }

        if (target != null) {
            ai.setState(AiState.COMBAT);
            ai.setAlertTicksRemaining(0);
            updateCombat(ctx, entity, target, ai, stats, transform, collider, input, tick, map, centerX, centerY);
            return;
        }

        if (ai.getState() == AiState.COMBAT) {
            ai.setState(AiState.ALERTED);
            ai.setAlertTicksRemaining(ALERT_TICKS);
        }
        if (ai.getState() == AiState.ALERTED) {
            ai.setAlertTicksRemaining(ai.getAlertTicksRemaining() - 1);
            double dx = ai.getLastKnownX() - centerX;
            if (Math.abs(dx) <= 16.0 || ai.getAlertTicksRemaining() <= 0) {
                ai.setState(AiState.IDLE);
                input.setKeys(0);
            } else {
                input.setKeys(dx > 0 ? InputKeys.RIGHT : InputKeys.LEFT);
            }
            return;
        }
        input.setKeys(0);
        ai.setState(AiState.IDLE);
    }

    private void updateCombat(RoomContext ctx, SimEntity entity, SimEntity target, AiComponent ai,
                              AiConfig.RankStats stats, TransformComponent transform, ColliderComponent collider,
                              InputComponent input, long tick, TileMap map, double centerX, double centerY) {
        TransformComponent targetTransform = target.require(TransformComponent.class);
        ColliderComponent targetCollider = target.require(ColliderComponent.class);
        double targetX = targetTransform.getX() + targetCollider.getWidth() * 0.5;
        double targetY = targetTransform.getY() + targetCollider.getHeight() * 0.5;
        double dx = targetX - centerX;
        double dy = targetY - centerY;
        double distance = Math.hypot(dx, dy);
        double horizontalDistance = Math.abs(dx);
        if (horizontalDistance > stats.preferredRange() + PREFERRED_RANGE_TOLERANCE) {
            input.setKeys(dx > 0 ? InputKeys.RIGHT : InputKeys.LEFT);
        } else if (horizontalDistance < stats.preferredRange() - PREFERRED_RANGE_TOLERANCE) {
            input.setKeys(dx > 0 ? InputKeys.LEFT : InputKeys.RIGHT);
        } else {
            input.setKeys(0);
        }
        if (distance <= stats.attackRange() && hasLineOfSight(map, centerX, centerY, targetX, targetY)) {
            double angle = Math.atan2(dy, dx);
            RngStream jitterRng = ctx.rng().stream("ai." + entity.getCode() + ".shot." + tick);
            double jitter = (jitterRng.nextDouble() * 2.0 - 1.0) * Math.toRadians(stats.aimJitterDegrees());
            weaponSystem.fireEntity(ctx, entity, stats.weaponSlot(), angle + jitter);
        }
    }

    private void handleNoise(RoomContext ctx, NoiseEvent noise) {
        for (SimEntity entity : ctx.world().entities()) {
            if (entity.getType() != EntityType.AI) {
                continue;
            }
            AiComponent ai = entity.get(AiComponent.class);
            TransformComponent transform = entity.get(TransformComponent.class);
            ColliderComponent collider = entity.get(ColliderComponent.class);
            if (ai == null || transform == null || collider == null || ai.getState() == AiState.COMBAT
                    || ai.getState() == AiState.FLEE) {
                continue;
            }
            double cx = transform.getX() + collider.getWidth() * 0.5;
            double cy = transform.getY() + collider.getHeight() * 0.5;
            if (Math.hypot(noise.x() - cx, noise.y() - cy) <= noise.radius()) {
                ai.setLastKnownX(noise.x());
                ai.setLastKnownY(noise.y());
                ai.setState(AiState.ALERTED);
                ai.setAlertTicksRemaining(ALERT_TICKS);
            }
        }
    }

    private SimEntity findVisibleTarget(RoomContext ctx, SimEntity entity, AiConfig.RankStats stats,
                                        double centerX, double centerY, TileMap map) {
        SimEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (SimEntity candidate : ctx.world().entities()) {
            if (candidate.getId() == entity.getId() || !isTargetValid(candidate)) {
                continue;
            }
            TransformComponent transform = candidate.get(TransformComponent.class);
            ColliderComponent collider = candidate.get(ColliderComponent.class);
            if (transform == null || collider == null) {
                continue;
            }
            double tx = transform.getX() + collider.getWidth() * 0.5;
            double ty = transform.getY() + collider.getHeight() * 0.5;
            double distance = Math.hypot(tx - centerX, ty - centerY);
            if (distance > stats.visionRange() || distance >= nearestDistance) {
                continue;
            }
            if (hasLineOfSight(map, centerX, centerY, tx, ty)) {
                nearest = candidate;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private boolean isTargetValid(SimEntity candidate) {
        if (candidate == null || candidate.getType() == EntityType.PROJECTILE
                || candidate.getType() == EntityType.THROWABLE) {
            return false;
        }
        HealthComponent health = candidate.get(HealthComponent.class);
        return health != null && health.getCurrent() > 0
                && (candidate.getType() == EntityType.PLAYER || candidate.getType() == EntityType.AI
                || candidate.getType() == EntityType.DESTRUCTIBLE);
    }

    private boolean hasLineOfSight(TileMap map, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double distance = Math.hypot(dx, dy);
        if (distance < MELEE_RANGE) {
            return true;
        }
        int steps = Math.max(1, (int) Math.ceil(distance / CombatConstants.LINE_OF_SIGHT_STEP));
        for (int i = 1; i < steps; i++) {
            double t = i / (double) steps;
            int tx = (int) Math.floor((x1 + dx * t) / PhysicsConstants.TILE_SIZE);
            int ty = (int) Math.floor((y1 + dy * t) / PhysicsConstants.TILE_SIZE);
            if (map.isSolid(tx, ty)) {
                return false;
            }
        }
        return true;
    }
}
