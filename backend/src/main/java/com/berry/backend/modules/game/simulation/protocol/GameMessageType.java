package com.berry.backend.modules.game.simulation.protocol;

import java.util.Arrays;
import java.util.Optional;

/**
 * 游戏帧类型枚举，wire value 与客户端契约保持一致。
 */
public enum GameMessageType {

    // 客户端 -> 服务端
    ROOM_JOIN("room.join"),
    ROOM_MATCH("room.match"),
    ROOM_START("room.start"),
    ROOM_READY("room.ready"),
    ROOM_LEAVE("room.leave"),
    RAID_INPUT("raid.input"),
    RAID_FIRE("raid.fire"),
    RAID_RELOAD("raid.reload"),
    RAID_INTERACT("raid.interact"),
    RAID_EXTRACT("raid.extract"),
    RAID_ACK("raid.ack"),
    RAID_SWITCH("raid.switch"),
    RAID_SELECT_AMMO("raid.selectAmmo"),
    RAID_USE_ITEM("raid.useItem"),

    // 服务端 -> 客户端
    ROOM_STATE("room.state"),
    RAID_START("raid.start"),
    RAID_SNAPSHOT("raid.snapshot"),
    RAID_CHUNK("raid.chunk"),
    RAID_EVENT("raid.event"),
    RAID_CORRECTION("raid.correction"),
    RAID_END("raid.end");

    private final String wire;

    GameMessageType(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }

    public static Optional<GameMessageType> fromWire(String wire) {
        if (wire == null) {
            return Optional.empty();
        }
        return Arrays.stream(values()).filter(v -> v.wire.equals(wire)).findFirst();
    }
}
