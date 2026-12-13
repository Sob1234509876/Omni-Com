package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import lombok.Getter;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

// Generates an endless, deterministic landscape the Minecraft way: independent noise fields
// blend into one height map per absolute world coordinate, a fixed sea level and a band table
// turn height into terrain, and a pair of variety noises breaks ties inside a band that carries
// more than one tile (grass vs forest). Everything a tile needs is derived from its absolute
// coordinate and the world seed. There is no sequential random stream and no state carried
// between chunks, so a chunk has the same contents no matter in which order chunks are visited,
// how often one was evicted, or which search reached over it first.
//
// The height field blends three independent layers, each its own seed derived stream: a low
// frequency base layer that shapes continents, a middle layer that sculpts regions inside them
// and a high frequency detail layer that adds coastlines and inner texture. Around the origin
// the height is blended towards a fixed land height, which pins the starting area to walkable,
// buildable ground instead of leaving it to the luck of the noise field. The band table is data
// on the tiles themselves (OcEngineApiTile#getSpawnHeightMin/getSpawnHeightMax/
// getSpawnDimensionNames): the generator only evaluates it, so content can join terrain
// generation by declaring bands on its own tiles.
@Getter
public final class OcEngineNoiseChunkGenerator {

    // Weighted height blend, three layers low to high frequency: the base layer lays out the
    // landmasses, the middle layer shapes their coastlines, the detail layer adds the inner
    // texture. Three independent fields blended pull the bell towards the 0.5 centre (the
    // band table below is calibrated on that bell), which is why the base carries the most
    // weight and the detail the least. The weights sum to one, so the blend of three [0, 1]
    // fields stays in [0, 1] and the band lines can be read as fractions of the height range.
    private static final float HEIGHT_BASE_WEIGHT = 0.55f;
    private static final float HEIGHT_MID_WEIGHT = 0.30f;
    private static final float HEIGHT_DETAIL_WEIGHT = 0.15f;

    // Layer frequencies in cycles per tile: the base layer makes landmasses tens of tiles wide,
    // the mid layer sculpts regions inside them, the detail layer adds coastlines and inner
    // texture; the variety fields change candidate every handful of tiles so forest and grass
    // clump instead of dithering per tile.
    private static final float HEIGHT_BASE_FREQUENCY = 0.012f;
    private static final float HEIGHT_MID_FREQUENCY = 0.03f;
    private static final float HEIGHT_DETAIL_FREQUENCY = 0.08f;
    private static final float VARIETY_FREQUENCY = 0.08f;

    // The band lines are calibrated against the blended field the two layers actually produce
    // (a bell centred near 0.5 over roughly [0.1, 0.9], not a uniform [0, 1] spread), so water
    // stays a visible minority and the shared grass band the widest chunk of the map. They are
    // pure thresholds — moving them rescales the tile bands of the same per-seed map shape and
    // never changes the height field itself, so a replay stays deterministic.
    // Height below this line is water (in hell the same tiles render and count as lava).
    private static final double SEA_LEVEL = 0.32d;
    // Height at or above the sea line but below this line is beach sand.
    private static final double SAND_LINE = 0.42d;
    // Height at or above the sand line but below this line is the grass/forest band, the one
    // band with two candidates (the variety bits decide which one a tile takes).
    private static final double GRASS_LINE = 0.55d;
    // Height at or above this line is rock (impassable); between it and the grass line is hill.
    private static final double HILL_LINE = 0.70d;

    // Radius in tiles over which the origin blend pins the opening area open.
    private static final int ORIGIN_RADIUS = 24;
    // Height the origin area is pinned to: the middle of the grass/forest band, so the pinned
    // starting ground stays walkable and buildable grass.
    private static final double ORIGIN_HEIGHT = 0.485d;

    // The dimensions the built-in noise tiles spawn in. Surface and hell share tile names (hell
    // recolors them through the render palette), so both dimensions admit the whole set; the
    // spawnDimensionNames mechanism itself is for future dimension-exclusive terrain.
    @NonNull
    private static final List<@NonNull String> BUILT_IN_SPAWN_DIMENSIONS =
            List.of(OcEngine.SURFACE_DIMENSION_NAME, OcEngine.HELL_DIMENSION_NAME);

    // The fixed render colors of the noise palette, "#RRGGBB" for the single color render
    // pipeline. Public because the server's codec tile table must pin the exact same set — a
    // drift would make an FTP-restored chunk render in different colors than the noise preview
    // that produced it.
    @NonNull
    public static final String WATER_COLOR = "#3b6ea5";
    @NonNull
    public static final String SAND_COLOR = "#d8c690";
    @NonNull
    public static final String GRASS_COLOR = "#5a9e4b";
    @NonNull
    public static final String FOREST_COLOR = "#2e7d32";
    @NonNull
    public static final String HILL_COLOR = "#8a8f98";
    @NonNull
    public static final String ROCK_COLOR = "#6b6f76";

    private final long seed;

    // The per field hash salts, each derived from the world seed through its own named stream
    // (the OcEngineDeterministicRandom.forStream convention), so the layers never correlate and
    // every field stays a pure function of the seed.
    private final long heightBaseSalt;
    private final long heightMidSalt;
    private final long heightDetailSalt;
    private final long variety0Salt;
    private final long variety1Salt;

    // Hand-written: deriving the noise salts from the seed is construction logic a generated
    // constructor cannot express (field initializers would read a not yet assigned seed).
    public OcEngineNoiseChunkGenerator(long seed) {
        this.seed = seed;
        this.heightBaseSalt =
                OcEngineDeterministicRandom.forStream(seed, "terrain-height-base").nextLong();
        this.heightMidSalt =
                OcEngineDeterministicRandom.forStream(seed, "terrain-height-mid").nextLong();
        this.heightDetailSalt =
                OcEngineDeterministicRandom.forStream(seed, "terrain-height-detail").nextLong();
        this.variety0Salt = OcEngineDeterministicRandom.forStream(seed, "terrain-variety-0").nextLong();
        this.variety1Salt = OcEngineDeterministicRandom.forStream(seed, "terrain-variety-1").nextLong();
    }

    // The six noise tiles with their generation bands filled in from the line constants above,
    // which stay the single source of truth. water/sand/grass/forest/hill/rock in field order —
    // the order the server's codec tile table mirrors.
    private final OcEngineTile water = spawnTile("water", "Deep water; impassable terrain.",
            WATER_COLOR, 0.0d, SEA_LEVEL);
    private final OcEngineTile sand = spawnTile("sand", "Beach strip along the water line.",
            SAND_COLOR, SEA_LEVEL, SAND_LINE);
    private final OcEngineTile grass = spawnTile("grass", "Open buildable grass land.",
            GRASS_COLOR, SAND_LINE, GRASS_LINE);
    private final OcEngineTile forest = spawnTile("forest", "Moist open land with trees.",
            FOREST_COLOR, SAND_LINE, GRASS_LINE);
    private final OcEngineTile hill = spawnTile("hill", "Raised walkable ground.",
            HILL_COLOR, GRASS_LINE, HILL_LINE);
    private final OcEngineTile rock = spawnTile("rock", "Impassable rock high ground.",
            ROCK_COLOR, HILL_LINE, 1.0d);

    // The generation palette in registration order: the band walk scans it front to back, so
    // this list order is which tile wins a candidate position and what the variety bits count
    // through.
    @NonNull
    private final List<@NonNull OcEngineTile> spawnPalette = List.of(water, sand, grass, forest,
            hill, rock);

    // One palette tile with its band and dimensions filled in from the constants.
    @NonNull
    private static OcEngineTile spawnTile(@NonNull String name, @NonNull String description,
            @NonNull String color, double spawnHeightMin, double spawnHeightMax) {
        var tile = new OcEngineTile(name, description, 0L, color);
        tile.setSpawnHeightMin(spawnHeightMin);
        tile.setSpawnHeightMax(spawnHeightMax);
        tile.setSpawnDimensionNames(BUILT_IN_SPAWN_DIMENSIONS);
        return tile;
    }

    // Generates the chunk at the packed chunk coordinate and fills it with tiles; the generated
    // chunk is not registered anywhere — the dimension's loadChunk decides where it lives.
    @NonNull
    public OcEngineChunk generate(@NonNull OcEngineDimension dimension, long chunkX, long chunkY) {
        long creationDate = dimension.getTime();
        OcEngineChunk chunk = new OcEngineChunk(chunkX, chunkY, creationDate, grass);
        int originX = (int) chunkX * OcEngineChunk.DEFAULT_WIDTH;
        int originY = (int) chunkY * OcEngineChunk.DEFAULT_HEIGHT;
        for (int localY = 0; localY < OcEngineChunk.DEFAULT_HEIGHT; localY++) {
            for (int localX = 0; localX < OcEngineChunk.DEFAULT_WIDTH; localX++) {
                chunk.setTile(localX, localY,
                        tileFor(dimension.getNameKey(), originX + localX, originY + localY));
            }
        }
        return chunk;
    }

    // Terrain tile a surface world tile receives; exposed for tests and for map preview tools.
    @NonNull
    public OcEngineTile tileFor(int x, int y) {
        return tileFor(OcEngine.SURFACE_DIMENSION_NAME, x, y);
    }

    // Terrain tile a world tile receives in the named dimension; exposed for tests and for map
    // preview tools.
    @NonNull
    public OcEngineTile tileFor(@NonNull String dimensionName, int x, int y) {
        return tileForBand(spawnPalette, dimensionName, height(x, y), varietyBits(x, y));
    }

    // Whether a world tile ends up above the sea line (in hell the same line decides lava).
    public boolean isLand(int x, int y) {
        return height(x, y) >= SEA_LEVEL;
    }

    // Height of a world tile in [0, 1]: the weighted blend of the three layers, then pulled
    // towards the origin height near the origin. A pure function of the absolute coordinates,
    // so seamlessness across a chunk border can be tested by sampling both sides.
    public double height(int x, int y) {
        float raw = HEIGHT_BASE_WEIGHT * sampleField(x, y, HEIGHT_BASE_FREQUENCY, heightBaseSalt)
                + HEIGHT_MID_WEIGHT * sampleField(x, y, HEIGHT_MID_FREQUENCY, heightMidSalt)
                + HEIGHT_DETAIL_WEIGHT * sampleField(x, y, HEIGHT_DETAIL_FREQUENCY, heightDetailSalt);
        float blend = originBlend(x, y);
        return raw + (ORIGIN_HEIGHT - raw) * blend;
    }

    // The packed variety bits of a world tile: bit i set when variety noise i reads above its
    // half range at the absolute coordinate. Package-private so tests cross check the packing
    // against the pure helpers below.
    int varietyBits(int x, int y) {
        return packVarietyBits(
                sampleField(x, y, VARIETY_FREQUENCY, variety0Salt) > 0.5f,
                sampleField(x, y, VARIETY_FREQUENCY, variety1Salt) > 0.5f);
    }

    // The pure band walk every tile lookup funnels through: collect the palette entries whose
    // band contains the height (left closed, right open) and whose dimension list admits the
    // dimension (empty admits all), then let the variety bits pick among the candidates. A band
    // whose dimension filter empties falls back to the unfiltered band so a missing dimension
    // entry can never blank a chunk. Package-private and stateless so tests can pin the
    // contract on palettes of their own.
    static <T extends OcEngineApiTile> T tileForBand(@NonNull List<T> palette,
            @NonNull String dimensionName, double height, int bits) {
        var candidates = new ArrayList<T>();
        var unfiltered = new ArrayList<T>();
        for (T tile : palette) {
            Double min = tile.getSpawnHeightMin();
            Double max = tile.getSpawnHeightMax();
            if (min == null || max == null || height < min || height >= max) {
                continue;
            }
            unfiltered.add(tile);
            var dimensions = tile.getSpawnDimensionNames();
            if (dimensions.isEmpty() || dimensions.contains(dimensionName)) {
                candidates.add(tile);
            }
        }
        if (candidates.isEmpty()) {
            if (unfiltered.isEmpty()) {
                throw new IllegalArgumentException("no tile band covers height " + height
                        + " for dimension " + dimensionName);
            }
            candidates = unfiltered;
        }
        return candidates.get(candidateIndex(bits, candidates.size()));
    }

    // Packs one bit per variety noise into an int, bit i from noise i, bit 0 the lowest.
    // Package-private and stateless so tests pin the packing contract directly.
    static int packVarietyBits(boolean... bits) {
        int packed = 0;
        for (int i = 0; i < bits.length; i++) {
            if (bits[i]) {
                packed |= 1 << i;
            }
        }
        return packed;
    }

    // The candidate position packed variety bits take inside a band: identity for a single
    // candidate (the bits are ignored), bits modulo the candidate count otherwise — so a band
    // that later grows a third or fourth tile starts using the higher bits without any
    // regeneration of the fields. Package-private and stateless so tests pin the contract.
    static int candidateIndex(int bits, int candidateCount) {
        return candidateCount <= 1 ? 0 : Math.floorMod(bits, candidateCount);
    }

    // How strongly a position is pulled to the origin height: 1 exactly at the origin and 0
    // from ORIGIN_RADIUS tiles outwards.
    private static float originBlend(int x, int y) {
        float distanceSquared = (float) x * x + (float) y * y;
        float radiusSquared = (float) ORIGIN_RADIUS * ORIGIN_RADIUS;
        if (distanceSquared >= radiusSquared) {
            return 0f;
        }
        float t = distanceSquared / radiusSquared;
        float fade = 1f - t;
        return fade * fade;
    }

    // One octave of bilinear value noise in [0, 1] at the given frequency; the salt picks the
    // field, so independent layers sampled at the same coordinate never correlate.
    private float sampleField(int x, int y, float frequency, long salt) {
        float scaledX = x * frequency;
        float scaledY = y * frequency;
        int cellX = fastFloor(scaledX);
        int cellY = fastFloor(scaledY);
        float fractionX = scaledX - cellX;
        float fractionY = scaledY - cellY;
        float smoothX = smooth(fractionX);
        float smoothY = smooth(fractionY);
        float value00 = unitHash(hash(cellX, cellY, salt));
        float value10 = unitHash(hash(cellX + 1, cellY, salt));
        float value01 = unitHash(hash(cellX, cellY + 1, salt));
        float value11 = unitHash(hash(cellX + 1, cellY + 1, salt));
        float lower = value00 + (value10 - value00) * smoothX;
        float upper = value01 + (value11 - value01) * smoothX;
        return lower + (upper - lower) * smoothY;
    }

    // The cheap and exact floor for the coordinate range a map can reach.
    private static int fastFloor(float value) {
        int truncated = (int) value;
        return value < truncated ? truncated - 1 : truncated;
    }

    // Smoothstep, which gives the interpolated noise a continuous first derivative.
    private static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }

    // Mixes a lattice coordinate and the field salt into one well spread 64 bit hash.
    private long hash(int x, int y, long salt) {
        long mixed = seed ^ salt;
        mixed ^= x * 0x9E3779B97F4A7C15L;
        mixed = Long.rotateLeft(mixed, 29);
        mixed ^= y * 0xC2B2AE3D27D4EB4FL;
        mixed = Long.rotateLeft(mixed, 31);
        mixed ^= mixed >>> 33;
        mixed *= 0xFF51AFD7ED558CCDL;
        mixed ^= mixed >>> 33;
        mixed *= 0xC4CEB9FE1A85EC53L;
        return mixed ^ (mixed >>> 33);
    }

    private static float unitHash(long hash) {
        return (hash >>> 40) * 0x1.0p-24f;
    }
}
