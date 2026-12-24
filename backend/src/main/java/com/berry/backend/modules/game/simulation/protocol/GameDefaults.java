package com.berry.backend.modules.game.simulation.protocol;

/**
 * 游戏模拟协议默认值常量。
 */
public final class GameDefaults {

    private GameDefaults() {
    }

    public static final int PROTOCOL_VERSION = 1;
    public static final String DEFAULT_MAP_TEMPLATE_CODE = "factory";
    public static final String DEFAULT_MAP_SEED = "default";
    public static final String DEFAULT_ROOM_MODE = "solo";
    public static final String MULTIPLAYER_ROOM_MODE = "multiplayer";
    public static final int DEFAULT_MULTIPLAYER_MAX_PLAYERS = 4;
    public static final String DEFAULT_EXTRACT_POINT_CODE = "extract-default";
    public static final int DEFAULT_RAID_DURATION_SECONDS = 1800;
    public static final int THROWABLE_SLOT = 4;
    public static final int MEDICAL_SLOT = 3;
}
