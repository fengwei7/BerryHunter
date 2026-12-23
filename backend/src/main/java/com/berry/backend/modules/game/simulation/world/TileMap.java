package com.berry.backend.modules.game.simulation.world;

import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;

/**
 * 静态测试地图：碰撞层 / 单向平台 / 梯子，后续替换为区块配置生成的 ChunkMap。
 */
public final class TileMap {

    public static final String TEST_ARENA_CHUNK_CODE = "test_arena";
    public static final int TEST_ARENA_WIDTH = 50;
    public static final int TEST_ARENA_HEIGHT = 24;
    public static final int GROUND_ROW = 18;

    private int width;
    private final int height;
    private TileType[][] tiles;
    private MaterialType[][] materials;
    private double spawnX;
    private double spawnY;
    private int extractPointX;
    private int extractPointY;

    public TileMap(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("TileMap dimensions must be positive");
        }
        this.width = width;
        this.height = height;
        this.tiles = new TileType[height][width];
        this.materials = new MaterialType[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                tiles[y][x] = TileType.EMPTY;
                materials[y][x] = MaterialType.CONCRETE;
            }
        }
    }

    public static TileMap testArena() {
        TileMap map = new TileMap(TEST_ARENA_WIDTH, TEST_ARENA_HEIGHT);
        for (int y = GROUND_ROW; y < TEST_ARENA_HEIGHT; y++) {
            for (int x = 0; x < TEST_ARENA_WIDTH; x++) {
                map.setTile(x, y, TileType.SOLID);
            }
        }
        // 实心平台
        for (int x = 8; x <= 14; x++) {
            map.setTile(x, 14, TileType.SOLID);
        }
        for (int x = 18; x <= 24; x++) {
            map.setTile(x, 11, TileType.SOLID);
        }
        // 单向平台
        for (int x = 4; x <= 8; x++) {
            map.setTile(x, 15, TileType.ONE_WAY);
        }
        // 右侧墙体
        for (int y = 8; y < GROUND_ROW; y++) {
            map.setTile(35, y, TileType.SOLID);
        }
        // 梯子（覆盖单向平台格子，便于测试攀爬）
        for (int y = 12; y < GROUND_ROW; y++) {
            map.setTile(4, y, TileType.LADDER);
        }
        map.setSpawnPoint(2 * PhysicsConstants.TILE_SIZE,
                GROUND_ROW * PhysicsConstants.TILE_SIZE - PhysicsConstants.PLAYER_HEIGHT);
        map.setExtractPoint(45 * PhysicsConstants.TILE_SIZE,
                GROUND_ROW * PhysicsConstants.TILE_SIZE - (int) PhysicsConstants.PLAYER_HEIGHT);
        return map;
    }

    public int width() {
        return width;
    }

    /**
     * 向右扩展地图宽度（无尽模式流式区块），保留已有地块与材质。
     */
    public void extendWidth(int deltaTiles) {
        if (deltaTiles <= 0) {
            return;
        }
        int newWidth = width + deltaTiles;
        TileType[][] newTiles = new TileType[height][newWidth];
        MaterialType[][] newMaterials = new MaterialType[height][newWidth];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < newWidth; x++) {
                if (x < width) {
                    newTiles[y][x] = tiles[y][x];
                    newMaterials[y][x] = materials[y][x];
                } else {
                    newTiles[y][x] = TileType.EMPTY;
                    newMaterials[y][x] = MaterialType.CONCRETE;
                }
            }
        }
        this.width = newWidth;
        this.tiles = newTiles;
        this.materials = newMaterials;
    }

    public int height() {
        return height;
    }

    public void setTile(int tileX, int tileY, TileType type) {
        if (tileX >= 0 && tileX < width && tileY >= 0 && tileY < height) {
            tiles[tileY][tileX] = type;
        }
    }

    public void setMaterial(int tileX, int tileY, MaterialType material) {
        if (tileX >= 0 && tileX < width && tileY >= 0 && tileY < height && material != null) {
            materials[tileY][tileX] = material;
        }
    }

    public MaterialType materialAt(int tileX, int tileY) {
        if (tileX < 0 || tileX >= width || tileY < 0 || tileY >= height) {
            return MaterialType.CONCRETE;
        }
        return materials[tileY][tileX];
    }

    public TileType tileAt(int tileX, int tileY) {
        if (tileX < 0 || tileX >= width || tileY < 0 || tileY >= height) {
            return TileType.EMPTY;
        }
        return tiles[tileY][tileX];
    }

    public boolean isSolid(int tileX, int tileY) {
        if (tileX < 0 || tileX >= width) {
            return true;
        }
        if (tileY < 0) {
            return false;
        }
        if (tileY >= height) {
            return true;
        }
        return tiles[tileY][tileX] == TileType.SOLID;
    }

    public boolean isOneWay(int tileX, int tileY) {
        if (tileX < 0 || tileX >= width || tileY < 0 || tileY >= height) {
            return false;
        }
        return tiles[tileY][tileX] == TileType.ONE_WAY;
    }

    public boolean isLadder(int tileX, int tileY) {
        if (tileX < 0 || tileX >= width || tileY < 0 || tileY >= height) {
            return false;
        }
        return tiles[tileY][tileX] == TileType.LADDER;
    }

    public TileType tileAtPixel(double pixelX, double pixelY) {
        int tx = (int) Math.floor(pixelX / PhysicsConstants.TILE_SIZE);
        int ty = (int) Math.floor(pixelY / PhysicsConstants.TILE_SIZE);
        return tileAt(tx, ty);
    }

    public boolean isLadderAtPixel(double pixelX, double pixelY) {
        int tx = (int) Math.floor(pixelX / PhysicsConstants.TILE_SIZE);
        int ty = (int) Math.floor(pixelY / PhysicsConstants.TILE_SIZE);
        return isLadder(tx, ty);
    }

    public void setSpawnPoint(double spawnX, double spawnY) {
        this.spawnX = spawnX;
        this.spawnY = spawnY;
    }

    public void setExtractPoint(int extractPointX, int extractPointY) {
        this.extractPointX = extractPointX;
        this.extractPointY = extractPointY;
    }

    public double spawnX() {
        return spawnX;
    }

    public double spawnY() {
        return spawnY;
    }

    public int extractPointX() {
        return extractPointX;
    }

    public int extractPointY() {
        return extractPointY;
    }

    public java.util.List<String> encodedRows() {
        java.util.List<String> rows = new java.util.ArrayList<>(height);
        for (int y = 0; y < height; y++) {
            StringBuilder row = new StringBuilder(width);
            for (int x = 0; x < width; x++) {
                row.append(tiles[y][x].code());
            }
            rows.add(row.toString());
        }
        return java.util.List.copyOf(rows);
    }

    /**
     * 地图布局稳定哈希（仅用于协议/layoutHash 校验与测试）。
     */
    public String layoutHash() {
        long hash = 0xcbf29ce484222325L;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                hash ^= tiles[y][x].ordinal();
                hash *= 0x100000001b3L;
            }
        }
        return Long.toHexString(hash);
    }
}
