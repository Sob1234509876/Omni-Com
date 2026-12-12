package io.github.sob1234509876.oc.engine.sim;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The terrain mix contract of the noise generator: land dominates the map (the water line sits
// on the elevation bell's ~20th percentile), the origin pin keeps the starting area open, and
// the whole mapping is a pure function of the seed. Sampled over a wide absolute coordinate
// window so the statistic is stable across seeds — the same generator class with a different
// seed is what the hell dimension runs on, so every seed must pass the same band.
class OcEngineNoiseChunkGeneratorTest {

    // Half width of the sampled window: 512x512 tiles around the origin, origin pin included.
    private static final int HALF = 256;

    // The land share the browser tests rely on: at least seven of ten tiles walkable.
    private static final double MIN_LAND_SHARE = 0.70;

    private Map<String, Integer> tileCensus(long seed) {
        var generator = new OcEngineNoiseChunkGenerator(seed);
        var census = new HashMap<String, Integer>();
        for (int y = -HALF; y < HALF; y++) {
            for (int x = -HALF; x < HALF; x++) {
                census.merge(generator.tileFor(x, y).getNameKey(), 1, Integer::sum);
            }
        }
        return census;
    }

    private static double share(Map<String, Integer> census, String tile) {
        long total = census.values().stream().mapToLong(Integer::longValue).sum();
        return census.getOrDefault(tile, 0) / (double) total;
    }

    @Test
    @DisplayName("陆地占比 ≥ 70%：水域约两成，草/沙/林/丘/岩覆盖其余")
    void landDominatesTheMap() {
        for (long seed : new long[] {1L, 42L, -7L, 99123L}) {
            var census = tileCensus(seed);
            double water = share(census, "water");
            double land = 1d - water;
            assertTrue(land >= MIN_LAND_SHARE,
                    "seed " + seed + " land share " + land + " below the contract");
            assertTrue(water <= 0.30d, "seed " + seed + " water share " + water + " too high");
            // The open bands must not have collapsed: buildable grass stays the largest share.
            assertTrue(share(census, "grass") >= 0.20d,
                    "seed " + seed + " grass share collapsed");
        }
    }

    @Test
    @DisplayName("同种子同瓦片、阈值缩放不破坏确定性，原点周边仍为可站立陆地")
    void seedDeterministicAndOriginPinned() {
        var a = new OcEngineNoiseChunkGenerator(11L);
        var b = new OcEngineNoiseChunkGenerator(11L);
        assertEquals(a.tileFor(-300, 700).getNameKey(), b.tileFor(-300, 700).getNameKey());
        for (int y = -8; y <= 8; y++) {
            for (int x = -8; x <= 8; x++) {
                assertTrue(a.isLand(x, y),
                        "the origin pin must hold the immediate start area above the sea line");
            }
        }
    }
}
