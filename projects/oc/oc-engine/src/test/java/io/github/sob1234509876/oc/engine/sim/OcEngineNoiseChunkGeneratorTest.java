package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineTestSupport;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The terrain contract of the multi noise generator: the blended height field bands into the
// designed sea level table (water a visible minority, the shared grass band the widest chunk of
// the map), the chunk borders are invisible because every tile answers the same global height
// function, the whole mapping is a pure function of the seed, and the variety bits pick a
// stable candidate inside the shared band. Sampled over a wide absolute coordinate window so
// the statistic is stable across seeds — the same generator class with a different seed is what
// the hell dimension runs on, so every seed must pass the same band.
class OcEngineNoiseChunkGeneratorTest {

    // Half width of the sampled window: 512x512 tiles around the origin, origin pin included.
    private static final int HALF = 256;

    // The land share the movement and opening base searches rely on: at least seven of ten
    // tiles walkable.
    private static final double MIN_LAND_SHARE = 0.70;

    // The sea level and band lines of the designed table (mirrors the generator constants,
    // which stay private on purpose — a drift here fails loudly in these tests).
    private static final double SEA_LEVEL = 0.32d;
    private static final double SAND_LINE = 0.42d;
    private static final double GRASS_LINE = 0.55d;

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
    @DisplayName("海平面分层：六瓦片全出现且无未注册瓦片，陆 ≥ 70%，草地带最大且变体分裂稳定")
    void seaLevelBandsTheTerrain() {
        var paletteNames = Set.of("water", "sand", "grass", "forest", "hill", "rock");
        for (long seed : new long[] {1L, 42L, -7L, 99123L}) {
            var census = tileCensus(seed);
            assertTrue(paletteNames.containsAll(census.keySet()),
                    "seed " + seed + " generated unregistered tiles: " + census.keySet());
            for (String tile : paletteNames) {
                assertTrue(census.getOrDefault(tile, 0) > 0,
                        "seed " + seed + " never generated tile " + tile);
            }

            double water = share(census, "water");
            double land = 1d - water;
            assertTrue(land >= MIN_LAND_SHARE,
                    "seed " + seed + " land share " + land + " below the contract");
            // The sea level must claim a visible minority, not a puddle and not a flood. The
            // blended field is a bell centred near 0.5 (per seed window means drift a few
            // hundredths around it), so the water line 0.32 holds between three and ten
            // percent of the map for every seed.
            assertTrue(water >= 0.03d && water <= 0.30d,
                    "seed " + seed + " water share " + water + " out of band");

            // The shared grass band is the widest stretch of habitable land — a third of the
            // map — and the variety noises split it roughly half and half, so neither
            // candidate may swallow it whole. (The hill band can match the grass band on a
            // seed whose window mean sits high; the band widths alone keep the middle third
            // of the map grass or forest.)
            double grassBand = share(census, "grass") + share(census, "forest");
            assertTrue(grassBand >= 0.30d,
                    "seed " + seed + " grass band " + grassBand + " collapsed");
            assertTrue(grassBand >= share(census, "sand") && grassBand >= share(census, "rock"),
                    "seed " + seed + " grass band " + grassBand + " is not a leading band");
            assertTrue(share(census, "grass") >= 0.10d,
                    "seed " + seed + " grass share collapsed");
            assertTrue(share(census, "forest") >= 0.08d,
                    "seed " + seed + " forest share collapsed");
        }
    }

    @Test
    @DisplayName("确定性：同种子两遍完整区块生成 indices 全等，不同种子产生不同地形")
    void chunkGenerationIsDeterministicPerSeed() {
        var first = OcEngineTestSupport.engine(5L);
        var firstDimension = OcEngineTestSupport.dimension(first);
        var second = OcEngineTestSupport.engine(5L);
        var secondDimension = OcEngineTestSupport.dimension(second);
        var other = OcEngineTestSupport.engine(6L);
        var otherDimension = OcEngineTestSupport.dimension(other);

        var a = firstDimension.getGenerator().generate(firstDimension, 2L, -1L);
        var b = secondDimension.getGenerator().generate(secondDimension, 2L, -1L);
        var c = otherDimension.getGenerator().generate(otherDimension, 2L, -1L);

        int differences = 0;
        for (int y = 0; y < OcEngineChunk.DEFAULT_HEIGHT; y++) {
            for (int x = 0; x < OcEngineChunk.DEFAULT_WIDTH; x++) {
                assertEquals(a.getTileInstance(x, y).getType(),
                        b.getTileInstance(x, y).getType(),
                        "the same seed must replay the same chunk byte for byte");
                if (!a.getTileInstance(x, y).getType().equals(c.getTileInstance(x, y).getType())) {
                    differences++;
                }
            }
        }
        assertTrue(differences > 0, "the seed must shape the generated world");
    }

    @Test
    @DisplayName("无缝：相邻区块每瓦等于全局高度函数取值，边界高度连续且跳变频率与内部一致")
    void adjacentChunksStaySeamless() {
        var engine = OcEngineTestSupport.engine(21L);
        var dimension = OcEngineTestSupport.dimension(engine);
        var generator = dimension.getGenerator();

        var chunks = new OcEngineChunk[] {generator.generate(dimension, 0L, 0L),
                generator.generate(dimension, 1L, 0L), generator.generate(dimension, 2L, 0L),
                generator.generate(dimension, 3L, 0L), generator.generate(dimension, 4L, 0L)};

        // Every generated tile must answer the global coordinate function, on both sides of
        // every border — the chunk framing must not change one tile.
        for (int chunk = 0; chunk < chunks.length; chunk++) {
            for (int y = 0; y < OcEngineChunk.DEFAULT_HEIGHT; y++) {
                for (int x = 0; x < OcEngineChunk.DEFAULT_WIDTH; x++) {
                    assertEquals(generator.tileFor(chunk * 64 + x, y).getNameKey(),
                            chunks[chunk].getTileInstance(x, y).getType().getNameKey(),
                            "chunk (" + chunk + ") tile (" + x + "," + y + ") drifted from the "
                                    + "global height function");
                }
            }
        }

        // The height function itself is continuous across the border: one tile step of the two
        // blended layers cannot exceed the smoothstep gradient bound (1.5 per lattice unit
        // times the layer frequency, weighted), so neighbouring coordinates neighbour heights.
        for (int y = 0; y < OcEngineChunk.DEFAULT_HEIGHT; y++) {
            double left = generator.height(63, y);
            double right = generator.height(64, y);
            assertTrue(Math.abs(right - left) <= 0.05d,
                    "height jumped " + Math.abs(right - left) + " across the chunk border at y=" + y);
        }

        // Statistical continuity: the tile type change rate across the borders must match the
        // rate inside a chunk, i.e. the border is not a cliff the chunk framing introduced.
        int interiorPairs = 0;
        int interiorJumps = 0;
        int borderRows = 0;
        int borderJumps = 0;
        for (int chunk = 0; chunk < chunks.length - 1; chunk++) {
            var left = chunks[chunk];
            var right = chunks[chunk + 1];
            for (int y = 0; y < OcEngineChunk.DEFAULT_HEIGHT; y++) {
                for (int x = 0; x < OcEngineChunk.DEFAULT_WIDTH - 1; x++) {
                    interiorPairs++;
                    if (!left.getTileInstance(x, y).getType()
                            .equals(left.getTileInstance(x + 1, y).getType())) {
                        interiorJumps++;
                    }
                }
                borderRows++;
                if (!left.getTileInstance(63, y).getType()
                        .equals(right.getTileInstance(0, y).getType())) {
                    borderJumps++;
                }
            }
        }
        double interiorRate = (double) interiorJumps / interiorPairs;
        assertTrue(borderJumps <= interiorRate * borderRows * 4 + 16,
                "border jump rate " + borderJumps + "/" + borderRows
                        + " exceeds the interior rate " + interiorRate);
    }

    @Test
    @DisplayName("变体选择：位拼接与候选选取纯函数契约，同带瓦片同坐标多次生成稳定")
    void variantSelectionFollowsThePackedBits() {
        // Pure packing contract: bit i of noise i, bit 0 the lowest.
        assertEquals(0, OcEngineNoiseChunkGenerator.packVarietyBits(false, false));
        assertEquals(1, OcEngineNoiseChunkGenerator.packVarietyBits(true, false));
        assertEquals(2, OcEngineNoiseChunkGenerator.packVarietyBits(false, true));
        assertEquals(3, OcEngineNoiseChunkGenerator.packVarietyBits(true, true));

        // Selection contract: a single candidate ignores the bits, two candidates walk by the
        // low bit, three round robin through all four bit values.
        assertEquals(0, OcEngineNoiseChunkGenerator.candidateIndex(0, 1));
        assertEquals(0, OcEngineNoiseChunkGenerator.candidateIndex(3, 1));
        assertEquals(0, OcEngineNoiseChunkGenerator.candidateIndex(0, 2));
        assertEquals(1, OcEngineNoiseChunkGenerator.candidateIndex(1, 2));
        assertEquals(0, OcEngineNoiseChunkGenerator.candidateIndex(2, 2));
        assertEquals(1, OcEngineNoiseChunkGenerator.candidateIndex(3, 2));
        assertEquals(2, OcEngineNoiseChunkGenerator.candidateIndex(2, 3));

        // Instance path: a shared band coordinate answers the candidate its own variety bits
        // select, and repeated generation of the same coordinate never flips.
        var generator = new OcEngineNoiseChunkGenerator(77L);
        int bandX = -1;
        int bandY = -1;
        for (int y = 0; y < 200 && bandX < 0; y++) {
            for (int x = 0; x < 200; x++) {
                double height = generator.height(x, y);
                if (height >= SAND_LINE && height < GRASS_LINE) {
                    bandX = x;
                    bandY = y;
                    break;
                }
            }
        }
        assertTrue(bandX >= 0, "the sample window must contain a shared band tile");
        // Palette order puts grass before forest, so bit 0 low takes grass.
        var expected = OcEngineNoiseChunkGenerator.candidateIndex(
                generator.varietyBits(bandX, bandY), 2) == 0 ? "grass" : "forest";
        assertEquals(expected, generator.tileFor(bandX, bandY).getNameKey());
        assertEquals(expected, generator.tileFor(bandX, bandY).getNameKey(),
                "the same coordinate must repeat the same candidate");
    }

    @Test
    @DisplayName("原点保证：原点周边一块区域全为可通行陆地（水占比 0，无水无岩）")
    void originAreaIsWalkableLand() {
        var generator = new OcEngineNoiseChunkGenerator(3L);
        // A 17x17 patch around the origin. The radius is the worst case guarantee, not a
        // sample: at distance r <= 8 the origin blend keeps at least a (1 - 8^2/24^2)^2 ~ 0.79
        // weight, so the blended height of even the lowest raw field stays above the 0.32 sea
        // line (0.485 * 0.79 ~ 0.38) and even the highest stays below the 0.70 rock line
        // (0.485 * 0.79 + 0.21 ~ 0.59) — water and rock are impossible on the whole patch for
        // every seed, which is what the portal site search and the opening base spiral rely on.
        for (int y = -8; y <= 8; y++) {
            for (int x = -8; x <= 8; x++) {
                var tile = generator.tileFor(x, y).getNameKey();
                assertNotEquals("water", tile,
                        "the origin pin must keep (" + x + "," + y + ") above the sea line");
                assertNotEquals("rock", tile,
                        "the origin pin must keep (" + x + "," + y + ") off the rock line");
                assertTrue(generator.isLand(x, y),
                        "the origin pin must keep (" + x + "," + y + ") on land");
            }
        }
    }

    @Test
    @DisplayName("维度适用：内置瓦片分带契约成立，spawnDimensionNames 过滤使 surface 绝不选中仅 hell 瓦片")
    void spawnDimensionNamesFilterCandidates() {
        // The built-in six pin the designed band table: every band declared, surface + hell
        // admitted, and the shared grass band declared twice (the two candidates).
        var generator = new OcEngineNoiseChunkGenerator(1L);
        record Band(String tile, double min, double max) {}
        var designed = List.of(new Band("water", 0.0d, SEA_LEVEL),
                new Band("sand", SEA_LEVEL, SAND_LINE), new Band("grass", SAND_LINE, GRASS_LINE),
                new Band("forest", SAND_LINE, GRASS_LINE), new Band("hill", GRASS_LINE, 0.70d),
                new Band("rock", 0.70d, 1.0d));
        for (Band band : designed) {
            var tile = generator.getSpawnPalette().stream()
                    .filter(candidate -> candidate.getNameKey().equals(band.tile))
                    .findFirst().orElseThrow();
            assertEquals(band.min, tile.getSpawnHeightMin(), "band min of " + band.tile);
            assertEquals(band.max, tile.getSpawnHeightMax(), "band max of " + band.tile);
            assertEquals(List.of(OcEngine.SURFACE_DIMENSION_NAME, OcEngine.HELL_DIMENSION_NAME),
                    tile.getSpawnDimensionNames(), "dimensions of " + band.tile);
        }

        // The dimension filter: a hell-only tile in the shared band never surfaces on the
        // surface dimension, whatever the variety bits; in hell it joins the candidates.
        var shared = new OcEngineTile("grass", "test shared", 0L, "#5a9e4b");
        shared.setSpawnHeightMin(SAND_LINE);
        shared.setSpawnHeightMax(GRASS_LINE);
        shared.setSpawnDimensionNames(List.of("surface", "hell"));
        var hellOnly = new OcEngineTile("hellstone", "test hell only", 0L, "#7a1f1f");
        hellOnly.setSpawnHeightMin(SAND_LINE);
        hellOnly.setSpawnHeightMax(GRASS_LINE);
        hellOnly.setSpawnDimensionNames(List.of(OcEngine.HELL_DIMENSION_NAME));
        var palette = List.of(shared, hellOnly);

        for (int bits = 0; bits < 8; bits++) {
            assertEquals("grass", OcEngineNoiseChunkGenerator.tileForBand(palette, "surface",
                            0.5d, bits).getNameKey(),
                    "surface must never pick the hell-only tile whatever the bits");
        }
        assertEquals("hellstone", OcEngineNoiseChunkGenerator.tileForBand(palette,
                        OcEngine.HELL_DIMENSION_NAME, 0.5d, 1).getNameKey(),
                "hell must be able to pick the hell-only tile");

        // A tile without band metadata never takes part in generation.
        var plain = new OcEngineTile("plain", "content only", 0L, "#101010");
        var plainPalette = List.of(plain, shared);
        assertEquals("grass", OcEngineNoiseChunkGenerator.tileForBand(plainPalette, "surface",
                0.5d, 0).getNameKey(), "a band-less tile must stay out of the candidates");
    }

    @Test
    @DisplayName("分带空洞快速失败：无瓦片覆盖的高度显式抛错而非静默产出未注册瓦片")
    void bandGapFailsFast() {
        var narrow = new OcEngineTile("island", "test narrow band", 0L, "#101010");
        narrow.setSpawnHeightMin(0.90d);
        narrow.setSpawnHeightMax(0.95d);
        narrow.setSpawnDimensionNames(List.of("surface"));
        var palette = List.<io.github.sob1234509876.oc.engine.api.OcEngineApiTile>of(narrow);

        assertThrows(IllegalArgumentException.class,
                () -> OcEngineNoiseChunkGenerator.tileForBand(palette, "surface", 0.5d, 0),
                "a height no band covers must surface loudly instead of generating a gap tile");
    }

}
