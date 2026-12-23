package com.berry.backend.modules.game.simulation.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TileMapTest {

    @Test
    void testArena_hasDeterministicLayoutAndSolidBounds() {
        TileMap a = TileMap.testArena();
        TileMap b = TileMap.testArena();
        assertEquals(a.layoutHash(), b.layoutHash());
        assertTrue(a.isSolid(0, TileMap.GROUND_ROW));
        assertFalse(a.isSolid(10, 0));
        assertTrue(a.isOneWay(5, 15));
        assertTrue(a.isLadder(4, 13));
        assertTrue(a.isSolid(-1, 5));
        assertTrue(a.isSolid(100, 5));
        assertTrue(a.isSolid(5, 100));
    }
}
