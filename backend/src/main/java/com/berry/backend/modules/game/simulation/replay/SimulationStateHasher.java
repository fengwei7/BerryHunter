package com.berry.backend.modules.game.simulation.replay;

import com.berry.backend.modules.game.simulation.component.PlayerStateComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.engine.PlayerSlot;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.world.SimEntity;

/**
 * 模拟状态哈希：用于确定性回放测试与漂移排查。
 */
public final class SimulationStateHasher {

    private static final long FNV_OFFSET = 0xcbf29ce484222325L;
    private static final long FNV_PRIME = 0x100000001b3L;

    private SimulationStateHasher() {
    }

    public static String hash(RoomContext ctx) {
        long hash = FNV_OFFSET;
        hash = mixLong(hash, ctx.currentTick());
        hash = mixLong(hash, ctx.state().ordinal());
        for (PlayerSlot slot : ctx.players()) {
            SimEntity entity = ctx.world().getById(slot.getEntityId());
            if (entity == null) {
                continue;
            }
            hash = mixLong(hash, entity.getId());
            hash = mixString(hash, slot.getUserCode());
            hash = mixString(hash, entity.getCode());
            TransformComponent transform = entity.get(TransformComponent.class);
            VelocityComponent velocity = entity.get(VelocityComponent.class);
            PlayerStateComponent state = entity.get(PlayerStateComponent.class);
            if (transform != null) {
                hash = mixLong(hash, Double.doubleToLongBits(transform.getX()));
                hash = mixLong(hash, Double.doubleToLongBits(transform.getY()));
            }
            if (velocity != null) {
                hash = mixLong(hash, Double.doubleToLongBits(velocity.getVx()));
                hash = mixLong(hash, Double.doubleToLongBits(velocity.getVy()));
            }
            if (state != null) {
                hash = mixLong(hash, state.getState().ordinal());
                hash = mixLong(hash, state.isOnGround() ? 1 : 0);
            }
            hash = mixLong(hash, slot.getLastProcessedSeq());
        }
        return Long.toHexString(hash);
    }

    private static long mixLong(long hash, long value) {
        for (int i = 0; i < 8; i++) {
            hash ^= (value >>> (i * 8)) & 0xffL;
            hash *= FNV_PRIME;
        }
        return hash;
    }

    private static long mixString(long hash, String value) {
        if (value == null) {
            return mixLong(hash, 0L);
        }
        for (int i = 0; i < value.length(); i++) {
            hash ^= value.charAt(i);
            hash *= FNV_PRIME;
        }
        hash ^= value.length();
        hash *= FNV_PRIME;
        return hash;
    }
}
