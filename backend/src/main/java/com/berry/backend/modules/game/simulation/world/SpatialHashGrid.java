package com.berry.backend.modules.game.simulation.world;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 空间哈希网格：用于范围查询/宽相检测（后续附着到 World 的实体更新）。
 */
public final class SpatialHashGrid {

    private record CellKey(int cx, int cy) {
    }

    private final int cellSize;
    private final Map<CellKey, Set<Long>> cells = new ConcurrentHashMap<>();
    private final Map<Long, CellKey> entityPrimaryCell = new ConcurrentHashMap<>();

    public SpatialHashGrid(int cellSize) {
        if (cellSize <= 0) {
            throw new IllegalArgumentException("cellSize must be positive");
        }
        this.cellSize = cellSize;
    }

    public void update(long entityId, double x, double y, double width, double height) {
        remove(entityId);
        int minCellX = Math.floorDiv((int) Math.floor(x), cellSize);
        int maxCellX = Math.floorDiv((int) Math.floor(x + Math.max(0, width)), cellSize);
        int minCellY = Math.floorDiv((int) Math.floor(y), cellSize);
        int maxCellY = Math.floorDiv((int) Math.floor(y + Math.max(0, height)), cellSize);
        entityPrimaryCell.put(entityId, new CellKey(minCellX, minCellY));
        for (int cx = minCellX; cx <= maxCellX; cx++) {
            for (int cy = minCellY; cy <= maxCellY; cy++) {
                cells.computeIfAbsent(new CellKey(cx, cy), k -> new LinkedHashSet<>()).add(entityId);
            }
        }
    }

    public void remove(long entityId) {
        CellKey key = entityPrimaryCell.remove(entityId);
        if (key == null) {
            return;
        }
        for (Set<Long> ids : cells.values()) {
            ids.remove(entityId);
        }
    }

    public List<Long> queryCircle(double x, double y, double radius) {
        int minCellX = Math.floorDiv((int) Math.floor(x - radius), cellSize);
        int maxCellX = Math.floorDiv((int) Math.floor(x + radius), cellSize);
        int minCellY = Math.floorDiv((int) Math.floor(y - radius), cellSize);
        int maxCellY = Math.floorDiv((int) Math.floor(y + radius), cellSize);
        Set<Long> found = new TreeSet<>();
        for (int cx = minCellX; cx <= maxCellX; cx++) {
            for (int cy = minCellY; cy <= maxCellY; cy++) {
                Set<Long> ids = cells.get(new CellKey(cx, cy));
                if (ids != null) {
                    found.addAll(ids);
                }
            }
        }
        return new ArrayList<>(found);
    }
}
