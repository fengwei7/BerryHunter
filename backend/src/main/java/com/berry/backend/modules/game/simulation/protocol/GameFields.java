package com.berry.backend.modules.game.simulation.protocol;

/**
 * 游戏协议 JSON 字段名常量，禁止在业务代码散落裸字符串。
 */
public final class GameFields {

    private GameFields() {
    }

    public static final String SEQ = "seq";
    public static final String KEYS = "keys";
    public static final String MOUSE_ANGLE = "mouseAngle";
    public static final String MOUSE_BUTTONS = "mouseButtons";
    public static final String CLIENT_TICK = "clientTick";
    public static final String WEAPON_SLOT = "weaponSlot";
    public static final String AMMO_ID = "ammoId";
    public static final String AIM_ANGLE = "aimAngle";
    public static final String SLOT = "slot";
    public static final String TARGET_CODE = "targetCode";
    public static final String ACTION = "action";
    public static final String EXTRACT_POINT_CODE = "extractPointCode";
    public static final String MAP_TEMPLATE_CODE = "mapTemplateCode";
    public static final String MAP_MODE = "mapMode";
    public static final String MODE = "mode";
    public static final String MAP_SEED = "mapSeed";
    public static final String PRESET_LOADOUT_CODE = "presetLoadoutCode";
    public static final String LAST_EVENT_CODE = "lastEventCode";
    public static final String ROOM_CODE = "roomCode";
    public static final String MAX_PLAYERS = "maxPlayers";
    public static final String RAID_CODE = "raidCode";
    public static final String READY = "ready";
    public static final String PLAYERS = "players";
    public static final String STATUS = "status";
    public static final String RESULT = "result";
    public static final String SERVER_TIME = "serverTime";
    public static final String CODE = "code";
    public static final String MESSAGE = "message";
    public static final String PROTOCOL_VERSION = "protocolVersion";
    public static final String TICK = "tick";
    public static final String ENTITY_CODE = "entityCode";
    public static final String USER_CODE = "userCode";
    public static final String LAST_PROCESSED_SEQ = "lastProcessedSeq";
    public static final String DURATION_SECONDS = "durationSeconds";
    public static final String MAP_TEMPLATE = "mapTemplate";
    public static final String MAP_SEED_FIELD = MAP_SEED;
}
