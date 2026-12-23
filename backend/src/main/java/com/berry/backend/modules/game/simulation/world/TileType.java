package com.berry.backend.modules.game.simulation.world;

/**
 * Tilemap 格子类型。
 */
public enum TileType {
    EMPTY('.'),
    SOLID('#'),
    ONE_WAY('='),
    LADDER('L');

    private final char code;

    TileType(char code) {
        this.code = code;
    }

    public char code() {
        return code;
    }
}
