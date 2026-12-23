package com.berry.backend.modules.game.simulation.random;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class RngStreamsTest {

    @Test
    void sameSeedAndLabel_produceSameSequence() {
        long seed = RngStreams.seedFromString("raid-seed-1");
        RngStream a = new RngStreams(seed).stream("loot");
        RngStream b = new RngStreams(seed).stream("loot");
        for (int i = 0; i < 100; i++) {
            assertEquals(a.nextLong(), b.nextLong());
        }
    }

    @Test
    void differentLabels_areIndependent() {
        long seed = RngStreams.seedFromString("raid-seed-1");
        RngStreams streams = new RngStreams(seed);
        RngStream loot = streams.stream("loot");
        RngStream layout = streams.stream("map.layout");
        assertNotEquals(loot.nextLong(), layout.nextLong());
    }

    @Test
    void boundedIntAndDoubleStayInRange() {
        RngStream stream = new RngStreams(42L).stream("test");
        for (int i = 0; i < 200; i++) {
            int value = stream.nextInt(10);
            assert(value >= 0 && value < 10);
            double d = stream.nextDouble();
            assert(d >= 0.0 && d < 1.0);
        }
    }
}
