package com.berry.backend.modules.game.websocket;

/**
 * 游戏战局 WS 协议帧类型常量
 * <p>
 * 业务模块扩展类型，通用基础类型见 {@link com.berry.backend.common.infra.ws.WsTypeConstants}
 */
public final class GameTypeConstants {

    private GameTypeConstants() {
    }

    // 客户端 → 服务端
    public static final String ROOM_JOIN = "room.join";
    public static final String ROOM_READY = "room.ready";
    public static final String ROOM_LEAVE = "room.leave";
    public static final String RAID_INPUT = "raid.input";
    public static final String RAID_FIRE = "raid.fire";
    public static final String RAID_INTERACT = "raid.interact";
    public static final String RAID_RELOAD = "raid.reload";
    public static final String RAID_EXTRACT = "raid.extract";

    // 服务端 → 客户端
    public static final String ROOM_STATE = "room.state";
    public static final String RAID_START = "raid.start";
    public static final String RAID_STATE = "raid.state";
    public static final String RAID_ENTITY = "raid.entity";
    public static final String RAID_HIT = "raid.hit";
    public static final String RAID_LOOT = "raid.loot";
    public static final String RAID_EVENT = "raid.event";
    public static final String RAID_END = "raid.end";

    // WS 帧 JSON 字段名
    public static final String FIELD_MAP_ID = "mapId";
    public static final String FIELD_MAP_SEED = "mapSeed";
    public static final String FIELD_ROOM_ID = "roomId";

    // 默认值
    public static final String DEFAULT_MAP_ID = "factory";
    public static final String DEFAULT_MAP_SEED = "default";

    // 房间ID前缀
    public static final String ROOM_ID_PREFIX_SOLO = "solo-";

    // 战局状态
    public static final String RAID_STATUS_EXTRACTED = "extracted";
}
