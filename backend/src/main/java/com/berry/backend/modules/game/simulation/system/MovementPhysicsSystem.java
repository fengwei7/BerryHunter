package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.component.PlayerStateComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.InputKeys;
import com.berry.backend.modules.game.simulation.protocol.PlayerState;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;
import com.berry.backend.modules.game.simulation.world.TileMap;

/**
 * 2D 横版移动物理：固定步长积分 + 子步 AABB 碰撞 + 单向平台/梯子。
 */
public final class MovementPhysicsSystem implements System {

    public static final int ORDER = 30;
    private static final double T = PhysicsConstants.TILE_SIZE;
    private static final double EPS = PhysicsConstants.EPSILON;

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        TileMap map = ctx.tileMap();
        for (SimEntity entity : ctx.world().entities()) {
            if (entity.getType() != EntityType.PLAYER && entity.getType() != EntityType.AI) {
                continue;
            }
            TransformComponent position = entity.get(TransformComponent.class);
            VelocityComponent velocity = entity.get(VelocityComponent.class);
            ColliderComponent collider = entity.get(ColliderComponent.class);
            InputComponent input = entity.get(InputComponent.class);
            PlayerStateComponent state = entity.get(PlayerStateComponent.class);
            StatComponent stats = entity.get(StatComponent.class);
            if (position == null || velocity == null || collider == null || input == null
                    || state == null || stats == null) {
                continue;
            }
            if (state.getState() == PlayerState.DEAD) {
                continue;
            }
            simulateEntity(map, position, velocity, collider, input, state, stats, dtSeconds);
        }
    }

    private void simulateEntity(TileMap map, TransformComponent position, VelocityComponent velocity,
                                ColliderComponent collider, InputComponent input,
                                PlayerStateComponent state, StatComponent stats, double dt) {
        int keys = input.getKeys();
        boolean up = (keys & InputKeys.UP) != 0;
        boolean down = (keys & InputKeys.DOWN) != 0;
        boolean crouch = (keys & InputKeys.CROUCH) != 0;
        boolean sprint = (keys & InputKeys.SPRINT) != 0;
        int axis = ((keys & InputKeys.RIGHT) != 0 ? 1 : 0) - ((keys & InputKeys.LEFT) != 0 ? 1 : 0);

        boolean onLadder = map.isLadderAtPixel(
                position.getX() + collider.getWidth() * 0.5,
                position.getY() + collider.getHeight() * 0.5);
        boolean climbing = onLadder && (up || down);

        if (climbing) {
            state.setState(PlayerState.LADDER);
            state.setOnGround(false);
            velocity.setVx(approach(velocity.getVx(), 0, PhysicsConstants.GROUND_FRICTION * dt));
            velocity.setVy((up ? -1 : 1) * PhysicsConstants.LADDER_SPEED);
        } else {
            double maxSpeed = crouch
                    ? stats.getCrouchSpeed()
                    : (sprint && axis != 0 ? stats.getSprintSpeed() : stats.getWalkSpeed());
            double targetVx = axis * maxSpeed;
            double accel = state.isOnGround()
                    ? PhysicsConstants.GROUND_ACCELERATION
                    : PhysicsConstants.AIR_ACCELERATION;
            double friction = state.isOnGround()
                    ? PhysicsConstants.GROUND_FRICTION
                    : PhysicsConstants.AIR_FRICTION;
            if (axis != 0) {
                velocity.setVx(approach(velocity.getVx(), targetVx, accel * dt));
            } else {
                velocity.setVx(approach(velocity.getVx(), 0, friction * dt));
            }
            if (input.isJumpRequested() && state.isOnGround()) {
                velocity.setVy(-stats.getJumpSpeed());
                state.setOnGround(false);
            }
            velocity.setVy(Math.min(velocity.getVy() + PhysicsConstants.GRAVITY * dt,
                    PhysicsConstants.MAX_FALL_SPEED));
        }
        input.setJumpRequested(false);

        double dx = velocity.getVx() * dt;
        double dy = velocity.getVy() * dt;
        double maxDelta = Math.max(Math.abs(dx), Math.abs(dy));
        int steps = Math.max(1, (int) Math.ceil(maxDelta / (T * 0.5)));
        double stepDx = dx / steps;
        double stepDy = dy / steps;
        for (int i = 0; i < steps; i++) {
            moveHorizontal(position, velocity, collider, map, stepDx);
            moveVertical(position, velocity, collider, map, state, stepDy);
        }

        if (climbing) {
            state.setState(PlayerState.LADDER);
        } else if (!state.isOnGround()) {
            state.setState(velocity.getVy() < 0 ? PlayerState.JUMP : PlayerState.FALL);
        } else if (crouch) {
            state.setState(PlayerState.CROUCH);
        } else if (Math.abs(velocity.getVx()) > 1e-3) {
            state.setState(sprint && axis != 0 ? PlayerState.RUN : PlayerState.WALK);
        } else {
            state.setState(PlayerState.IDLE);
        }
    }

    private void moveHorizontal(TransformComponent position, VelocityComponent velocity,
                                ColliderComponent collider, TileMap map, double dx) {
        if (dx == 0) {
            return;
        }
        double x = position.getX();
        double y = position.getY();
        double w = collider.getWidth();
        double h = collider.getHeight();
        double nx = x + dx;
        int minTy = (int) Math.floor(y / T);
        int maxTy = (int) Math.floor((y + h - EPS) / T);
        if (dx > 0) {
            int tx = (int) Math.floor((nx + w - EPS) / T);
            for (int ty = minTy; ty <= maxTy; ty++) {
                if (map.isSolid(tx, ty)) {
                    nx = tx * T - w;
                    velocity.setVx(0);
                    break;
                }
            }
        } else {
            int tx = (int) Math.floor(nx / T);
            for (int ty = minTy; ty <= maxTy; ty++) {
                if (map.isSolid(tx, ty)) {
                    nx = (tx + 1) * T;
                    velocity.setVx(0);
                    break;
                }
            }
        }
        position.setX(nx);
    }

    private void moveVertical(TransformComponent position, VelocityComponent velocity,
                              ColliderComponent collider, TileMap map, PlayerStateComponent state,
                              double dy) {
        if (dy == 0) {
            return;
        }
        double x = position.getX();
        double y = position.getY();
        double w = collider.getWidth();
        double h = collider.getHeight();
        double oldBottom = y + h;
        double ny = y + dy;
        int minTx = (int) Math.floor(x / T);
        int maxTx = (int) Math.floor((x + w - EPS) / T);
        if (dy > 0) {
            int ty = (int) Math.floor((ny + h - EPS) / T);
            boolean landed = false;
            for (int tx = minTx; tx <= maxTx; tx++) {
                if (map.isSolid(tx, ty)) {
                    ny = ty * T - h;
                    velocity.setVy(0);
                    landed = true;
                    break;
                }
                if (map.isOneWay(tx, ty) && oldBottom <= ty * T + EPS) {
                    ny = ty * T - h;
                    velocity.setVy(0);
                    landed = true;
                    break;
                }
            }
            state.setOnGround(landed);
        } else {
            int ty = (int) Math.floor(ny / T);
            for (int tx = minTx; tx <= maxTx; tx++) {
                if (map.isSolid(tx, ty)) {
                    ny = (ty + 1) * T;
                    velocity.setVy(0);
                    break;
                }
            }
            state.setOnGround(false);
        }
        position.setY(ny);
    }

    private static double approach(double current, double target, double maxDelta) {
        if (current < target) {
            return Math.min(current + maxDelta, target);
        }
        if (current > target) {
            return Math.max(current - maxDelta, target);
        }
        return target;
    }
}
