package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.CombatConstants;
import com.berry.backend.modules.game.simulation.combat.DamagePipeline;
import com.berry.backend.modules.game.simulation.combat.DamagePipeline.DamageResult;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.ProjectileComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.event.EntityKilledEvent;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.DamageEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.EntityDiedEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.HitEvent;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.random.RngStream;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.MaterialType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;
import com.berry.backend.modules.game.simulation.world.TileMap;

import java.util.ArrayList;
import java.util.List;

/**
 * 弹道系统：子步移动、地形/实体命中、穿透衰减、伤害管线、事件产出。
 */
public final class ProjectileSystem implements System {

    public static final int ORDER = 50;
    private static final double T = PhysicsConstants.TILE_SIZE;

    private final CombatConfig config;

    public ProjectileSystem(CombatConfig config) {
        this.config = config;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        if (ctx.state() != RoomState.RUNNING) {
            return;
        }
        List<SimEntity> projectiles = new ArrayList<>();
        for (SimEntity entity : ctx.world().entities()) {
            if (entity.getType() == EntityType.PROJECTILE) {
                projectiles.add(entity);
            }
        }
        for (SimEntity projectile : projectiles) {
            simulateProjectile(ctx, projectile, dtSeconds);
        }
    }

    private void simulateProjectile(RoomContext ctx, SimEntity projectile, double dt) {
        TransformComponent transform = projectile.get(TransformComponent.class);
        VelocityComponent velocity = projectile.get(VelocityComponent.class);
        ProjectileComponent proj = projectile.get(ProjectileComponent.class);
        if (transform == null || velocity == null || proj == null) {
            ctx.world().remove(projectile);
            return;
        }
        if (proj.getAgeTicks() >= proj.getMaxAgeTicks()) {
            ctx.world().remove(projectile);
            return;
        }
        proj.setAgeTicks(proj.getAgeTicks() + 1);
        velocity.setVy(velocity.getVy() + proj.getGravity() * dt);

        double dx = velocity.getVx() * dt;
        double dy = velocity.getVy() * dt;
        double distance = Math.hypot(dx, dy);
        int steps = Math.max(1, (int) Math.ceil(distance / CombatConstants.HIT_SAMPLE_STEP));
        double stepDx = dx / steps;
        double stepDy = dy / steps;
        TileMap map = ctx.tileMap();

        for (int i = 0; i < steps; i++) {
            double nextX = transform.getX() + stepDx;
            double nextY = transform.getY() + stepDy;
            int tileX = (int) Math.floor(nextX / T);
            int tileY = (int) Math.floor(nextY / T);
            if (map.isSolid(tileX, tileY)) {
                long tileKey = tileKey(tileX, tileY);
                if (!proj.getPenetratedTileKeys().contains(tileKey)) {
                    MaterialType material = map.materialAt(tileX, tileY);
                    if (proj.getPenetrationRemaining() >= material.penetrationCost()) {
                        proj.getPenetratedTileKeys().add(tileKey);
                        proj.setPenetrationRemaining(proj.getPenetrationRemaining() - material.penetrationCost());
                        proj.setDamage(proj.getDamage() * CombatConstants.TILE_PENETRATION_DAMAGE_MULTIPLIER);
                    } else {
                        projectileStopped(ctx, projectile);
                        return;
                    }
                }
            }

            SimEntity target = findHitTarget(ctx, projectile, proj, nextX, nextY);
            if (target != null) {
                if (!applyHit(ctx, projectile, proj, target, nextX, nextY)) {
                    projectileStopped(ctx, projectile);
                    return;
                }
            }

            transform.setX(nextX);
            transform.setY(nextY);
            proj.setDistanceTravelled(proj.getDistanceTravelled() + Math.hypot(stepDx, stepDy));
        }
    }

    private boolean applyHit(RoomContext ctx, SimEntity projectile, ProjectileComponent proj,
                             SimEntity target, double hitX, double hitY) {
        double falloff = 1.0;
        if (proj.getDistanceTravelled() > proj.getFalloffStart()) {
            falloff = Math.max(0.0, 1.0 - (proj.getDistanceTravelled() - proj.getFalloffStart())
                    * proj.getFalloffPerUnit());
        }
        double rawDamage = proj.getDamage() * falloff;
        if (proj.getFragmentationChance() > 0.0) {
            RngStream fragRng = ctx.rng().stream("combat.frag." + projectile.getCode());
            if (fragRng.nextDouble() < proj.getFragmentationChance()) {
                rawDamage *= Math.max(1.0, proj.getFragmentationDamageMultiplier());
            }
        }
        DamageResult result = DamagePipeline.apply(config, rawDamage, proj.getPenetrationRemaining(),
                proj.getArmorDamageMultiplier(), target, hitX, hitY);
        proj.getHitEntityIds().add(target.getId());
        ctx.emitEvent(RaidEventType.HIT, new HitEvent(proj.getOwnerEntityCode(), target.getCode(),
                result.limb().wire(), result.damage(), result.armorDamage(), proj.getWeaponId(), hitX, hitY));
        ctx.emitEvent(RaidEventType.DAMAGE, new DamageEvent(target.getCode(), result.damage(),
                result.healthAfter(), result.killed()));
        if (result.killed()) {
            ctx.emitEvent(RaidEventType.ENTITY_DIED,
                    new EntityDiedEvent(target.getCode(), proj.getOwnerEntityCode(), proj.getWeaponId()));
            SimEntity killer = ctx.world().getById(proj.getOwnerEntityId());
            ctx.events().publish(new EntityKilledEvent(killer, target, proj.getWeaponId()));
        }
        double penetrationCost = Math.max(1.0, config.armorPenetrationPerRating() * 2.0);
        proj.setPenetrationRemaining(proj.getPenetrationRemaining() - penetrationCost);
        if (proj.getPenetrationRemaining() <= 0 || result.killed()) {
            return false;
        }
        proj.setDamage(proj.getDamage() * CombatConstants.ENTITY_PENETRATION_DAMAGE_MULTIPLIER);
        return true;
    }

    private SimEntity findHitTarget(RoomContext ctx, SimEntity projectile, ProjectileComponent proj,
                                    double x, double y) {
        for (SimEntity entity : ctx.world().entities()) {
            if (entity.getId() == projectile.getId() || entity.getId() == proj.getOwnerEntityId()) {
                continue;
            }
            if (entity.getType() == EntityType.PROJECTILE || entity.getType() == EntityType.THROWABLE) {
                continue;
            }
            if (proj.getHitEntityIds().contains(entity.getId())) {
                continue;
            }
            HealthComponent health = entity.get(HealthComponent.class);
            TransformComponent transform = entity.get(TransformComponent.class);
            ColliderComponent collider = entity.get(ColliderComponent.class);
            if (health == null || health.getCurrent() <= 0 || transform == null || collider == null) {
                continue;
            }
            if (x >= transform.getX() && x <= transform.getX() + collider.getWidth()
                    && y >= transform.getY() && y <= transform.getY() + collider.getHeight()) {
                return entity;
            }
        }
        return null;
    }

    private void projectileStopped(RoomContext ctx, SimEntity projectile) {
        if (projectile != null) {
            ctx.world().remove(projectile);
        }
    }

    private long tileKey(int tileX, int tileY) {
        return (((long) tileX) << 32) ^ (tileY & 0xffffffffL);
    }
}
