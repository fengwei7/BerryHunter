package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.CombatConstants;
import com.berry.backend.modules.game.simulation.combat.DamagePipeline;
import com.berry.backend.modules.game.simulation.combat.DamagePipeline.DamageResult;
import com.berry.backend.modules.game.simulation.combat.ExplosionConfig;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.component.ProjectileComponent;
import com.berry.backend.modules.game.simulation.component.ThrowableComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.engine.PlayerSlot;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.event.EntityKilledEvent;
import com.berry.backend.modules.game.simulation.event.NoiseEvent;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.GameDefaults;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.DamageEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.EntityDiedEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ExplosionEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.HitEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ThrowableThrownEvent;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.random.RngStream;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;
import com.berry.backend.modules.game.simulation.world.TileMap;

import java.util.ArrayList;
import java.util.List;

/**
 * 爆炸系统：投掷物引信/反弹、范围伤害、遮挡检测、破片。
 */
public final class ExplosionSystem implements System {

    public static final int ORDER = 60;
    private static final double T = PhysicsConstants.TILE_SIZE;
    private static final String EXPLOSION_SOURCE = "explosion";

    private final CombatConfig config;

    public ExplosionSystem(CombatConfig config) {
        this.config = config;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void handleCommand(RoomContext ctx, GameCommand command) {
        if (!(command instanceof GameCommand.UseItem useItem)) {
            return;
        }
        if (ctx.state() != RoomState.RUNNING || useItem.slot() != GameDefaults.THROWABLE_SLOT) {
            return;
        }
        PlayerSlot slot = ctx.findPlayer(useItem.userCode());
        if (slot == null || !slot.acceptSeq(useItem.seq())) {
            return;
        }
        SimEntity owner = ctx.world().getById(slot.getEntityId());
        if (owner == null) {
            return;
        }
        TransformComponent transform = owner.require(TransformComponent.class);
        ColliderComponent collider = owner.require(ColliderComponent.class);
        InputComponent input = owner.get(InputComponent.class);
        double angle = input == null ? 0.0 : input.getMouseAngle();
        ExplosionConfig spec = config.explosion();
        SimEntity throwable = ctx.world().spawn(EntityType.THROWABLE);
        double startX = transform.getX() + collider.getWidth() * 0.5;
        double startY = transform.getY() + collider.getHeight() * 0.5;
        throwable.put(TransformComponent.class, new TransformComponent(startX, startY));
        throwable.put(VelocityComponent.class, new VelocityComponent(
                Math.cos(angle) * spec.throwSpeed(), Math.sin(angle) * spec.throwSpeed()));
        ThrowableComponent component = new ThrowableComponent();
        component.setOwnerEntityId(owner.getId());
        component.setOwnerEntityCode(owner.getCode());
        component.setFuseTicksRemaining(spec.fuseTicks());
        component.setExplosion(spec);
        throwable.put(ThrowableComponent.class, component);
        ctx.emitEvent(RaidEventType.THROWABLE_THROWN,
                new ThrowableThrownEvent(owner.getCode(), throwable.getCode(), spec.fuseTicks()));
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        if (ctx.state() != RoomState.RUNNING) {
            return;
        }
        List<SimEntity> throwables = new ArrayList<>();
        for (SimEntity entity : ctx.world().entities()) {
            if (entity.getType() == EntityType.THROWABLE) {
                throwables.add(entity);
            }
        }
        for (SimEntity entity : throwables) {
            simulateThrowable(ctx, entity, dtSeconds);
        }
    }

    private void simulateThrowable(RoomContext ctx, SimEntity entity, double dt) {
        TransformComponent transform = entity.get(TransformComponent.class);
        VelocityComponent velocity = entity.get(VelocityComponent.class);
        ThrowableComponent comp = entity.get(ThrowableComponent.class);
        if (transform == null || velocity == null || comp == null) {
            ctx.world().remove(entity);
            return;
        }
        ExplosionConfig spec = comp.getExplosion();
        velocity.setVy(velocity.getVy() + spec.gravity() * dt);
        double nx = transform.getX() + velocity.getVx() * dt;
        double ny = transform.getY() + velocity.getVy() * dt;
        TileMap map = ctx.tileMap();
        int tx = (int) Math.floor(nx / T);
        int ty = (int) Math.floor(transform.getY() / T);
        if (map.isSolid(tx, ty)) {
            velocity.setVx(-velocity.getVx() * spec.bounceDamping());
            nx = transform.getX();
            comp.setBounced(true);
        }
        tx = (int) Math.floor(nx / T);
        ty = (int) Math.floor(ny / T);
        if (map.isSolid(tx, ty)) {
            velocity.setVy(-velocity.getVy() * spec.bounceDamping());
            ny = transform.getY();
            comp.setBounced(true);
        }
        transform.setX(nx);
        transform.setY(ny);
        comp.setFuseTicksRemaining(comp.getFuseTicksRemaining() - 1);
        if (comp.getFuseTicksRemaining() <= 0) {
            explode(ctx, entity, comp, spec);
        }
    }

    private void explode(RoomContext ctx, SimEntity entity, ThrowableComponent comp, ExplosionConfig spec) {
        TransformComponent center = entity.require(TransformComponent.class);
        double cx = center.getX();
        double cy = center.getY();
        ctx.emitEvent(RaidEventType.EXPLOSION,
                new ExplosionEvent(entity.getCode(), cx, cy, spec.radius()));
        ctx.events().publish(new NoiseEvent(cx, cy, spec.radius() * 2.0, entity.getCode()));

        List<SimEntity> targets = new ArrayList<>(ctx.world().entities());
        for (SimEntity target : targets) {
            if (target.getId() == entity.getId()) {
                continue;
            }
            if (target.getType() == EntityType.PROJECTILE || target.getType() == EntityType.THROWABLE) {
                continue;
            }
            HealthComponent health = target.get(HealthComponent.class);
            TransformComponent transform = target.get(TransformComponent.class);
            ColliderComponent collider = target.get(ColliderComponent.class);
            if (health == null || health.getCurrent() <= 0 || transform == null || collider == null) {
                continue;
            }
            double targetX = transform.getX() + collider.getWidth() * 0.5;
            double targetY = transform.getY() + collider.getHeight() * 0.5;
            double distance = Math.hypot(targetX - cx, targetY - cy);
            if (distance > spec.radius()) {
                continue;
            }
            double falloff = Math.max(0.0, 1.0 - distance / spec.radius());
            boolean visible = hasLineOfSight(ctx.tileMap(), cx, cy, targetX, targetY)
                    || hasLineOfSight(ctx.tileMap(), cx, cy,
                    transform.getX() + collider.getWidth() * 0.5,
                    transform.getY() + collider.getHeight() * (1.0 - CombatConstants.EXPLOSION_LIMB_SAMPLE_OFFSET))
                    || hasLineOfSight(ctx.tileMap(), cx, cy,
                    transform.getX() + collider.getWidth() * 0.5,
                    transform.getY() + collider.getHeight() * CombatConstants.EXPLOSION_LIMB_SAMPLE_OFFSET);
            double rawDamage = spec.damage() * falloff * (visible ? 1.0 : spec.occludedDamageFactor());
            DamageResult result = DamagePipeline.apply(config, rawDamage, 0.0, target,
                    transform.getX() + collider.getWidth() * 0.5,
                    transform.getY() + collider.getHeight() * 0.5);
            ctx.emitEvent(RaidEventType.HIT, new HitEvent(comp.getOwnerEntityCode(), target.getCode(),
                    result.limb().wire(), result.damage(), result.armorDamage(), EXPLOSION_SOURCE, targetX, targetY));
            ctx.emitEvent(RaidEventType.DAMAGE, new DamageEvent(target.getCode(), result.damage(),
                    result.healthAfter(), result.killed()));
            if (result.killed()) {
                ctx.emitEvent(RaidEventType.ENTITY_DIED,
                        new EntityDiedEvent(target.getCode(), comp.getOwnerEntityCode(), EXPLOSION_SOURCE));
                SimEntity killer = ctx.world().getById(comp.getOwnerEntityId());
                ctx.events().publish(new EntityKilledEvent(killer, target, EXPLOSION_SOURCE));
            }
            VelocityComponent targetVelocity = target.get(VelocityComponent.class);
            if (targetVelocity != null && distance > 1e-6) {
                double strength = spec.knockback() * falloff * CombatConstants.EXPLOSION_KNOCKBACK_FACTOR;
                targetVelocity.setVx(targetVelocity.getVx() + (targetX - cx) / distance * strength);
                targetVelocity.setVy(targetVelocity.getVy() + (targetY - cy) / distance * strength);
            }
        }

        RngStream rng = ctx.rng().stream("explosion." + entity.getCode());
        for (int i = 0; i < spec.fragmentCount(); i++) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            SimEntity fragment = ctx.world().spawn(EntityType.PROJECTILE);
            fragment.put(TransformComponent.class, new TransformComponent(cx, cy));
            fragment.put(VelocityComponent.class, new VelocityComponent(
                    Math.cos(angle) * spec.fragmentSpeed(), Math.sin(angle) * spec.fragmentSpeed()));
            ProjectileComponent projectile = new ProjectileComponent();
            projectile.setOwnerEntityId(comp.getOwnerEntityId());
            projectile.setOwnerEntityCode(comp.getOwnerEntityCode());
            projectile.setWeaponId(EXPLOSION_SOURCE);
            projectile.setAmmoId(EXPLOSION_SOURCE);
            projectile.setArmorDamageMultiplier(1.0);
            projectile.setFragmentationChance(0.0);
            projectile.setFragmentationDamageMultiplier(1.0);
            projectile.setDamage(spec.fragmentDamage());
            projectile.setPenetrationRemaining(spec.fragmentPenetration());
            projectile.setDamageDecayPerPenetration(0.0);
            projectile.setFalloffStart(Double.MAX_VALUE);
            projectile.setFalloffPerUnit(0.0);
            projectile.setGravity(0.0);
            projectile.setMaxAgeTicks(120);
            fragment.put(ProjectileComponent.class, projectile);
        }
        ctx.world().remove(entity);
    }

    private boolean hasLineOfSight(TileMap map, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double distance = Math.hypot(dx, dy);
        if (distance < 1e-6) {
            return true;
        }
        int steps = Math.max(1, (int) Math.ceil(distance / CombatConstants.LINE_OF_SIGHT_STEP));
        for (int i = 1; i < steps; i++) {
            double t = i / (double) steps;
            int tx = (int) Math.floor((x1 + dx * t) / T);
            int ty = (int) Math.floor((y1 + dy * t) / T);
            if (map.isSolid(tx, ty)) {
                return false;
            }
        }
        return true;
    }
}
