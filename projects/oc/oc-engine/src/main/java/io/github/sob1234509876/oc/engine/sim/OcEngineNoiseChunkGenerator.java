package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

// Generates an endless, deterministic landscape from a hash based value noise field. Everything a
// tile needs is derived from its absolute coordinate and the world seed. There is no sequential
// random stream and no state carried between chunks, so a chunk has the same contents no matter
// in which order chunks are visited, how often one was evicted, or which search reached over it
// first.
//
// Two independent fields are sampled. Elevation decides between water, beach, open land, hill and
// rock; moisture decides whether open land becomes forest. Around the origin the elevation is
// blended towards a fixed open height, which pins the starting area to walkable, buildable ground
// instead of leaving it to the luck of the noise field.
@Getter
@RequiredArgsConstructor
public final class OcEngineNoiseChunkGenerator {

    private static final long ELEVATION_SALT = 0x9E3779B97F4A7C15L;
    private static final long MOISTURE_SALT = 0xC2B2AE3D27D4EB4FL;

    // Noise field octaves; more octaves cost more generation time and add small scale detail.
    private static final int OCTAVES = 4;
    // Amplitude decay per octave.
    private static final float GAIN = 0.5f;
    // Frequency growth per octave.
    private static final float LACUNARITY = 2f;
    // Base frequency of the elevation field in cycles per tile.
    private static final float FREQUENCY = 0.05f;
    // Base frequency of the moisture field in cycles per tile.
    private static final float MOISTURE_FREQUENCY = 0.08f;

    // The four elevation lines are calibrated against the field the octaves above actually
    // produce, not against a uniform [0, 1] spread: summing four weighted octaves concentrates
    // the values in a bell roughly over [0.02, 0.34] (median near 0.225, the theoretical span
    // 0.46875 is never reached), so the lines sit on that bell's percentiles. The water line is
    // the ~20th percentile, which keeps the land share around four fifths of the map for every
    // seed; the beach, hill and rock lines follow the same percentile logic. The lines are pure
    // thresholds — moving them rescales the tile bands of the same per-seed map shape and never
    // changes the elevation field itself, so a replay stays deterministic.
    // Elevation below this line is water (about one fifth of the terrain).
    private static final float SEA_THRESHOLD = 0.17f;
    // Elevation below this line but above the sea is beach.
    private static final float SAND_THRESHOLD = 0.19f;
    // Elevation at or above this line is rock (impassable).
    private static final float ROCK_THRESHOLD = 0.34f;
    // Elevation at or above this line but below the rock line is hill.
    private static final float HILL_THRESHOLD = 0.31f;
    // Moisture at or above this line turns open land into forest.
    private static final float FOREST_THRESHOLD = 0.60f;

    // Radius in tiles over which the origin blend pins the opening area open.
    private static final int ORIGIN_RADIUS = 24;
    // Elevation the origin area is pinned to: the middle of the open land band between the beach
    // and the hill line, so the pinned starting ground stays walkable and buildable grass.
    private static final float ORIGIN_ELEVATION = 0.25f;

    private final long seed;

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

    private final OcEngineTile water = new OcEngineTile("water", "Deep water; impassable terrain.",
            0L, WATER_COLOR);
    private final OcEngineTile sand = new OcEngineTile("sand", "Beach strip along the water line.",
            0L, SAND_COLOR);
    private final OcEngineTile grass = new OcEngineTile("grass", "Open buildable grass land.",
            0L, GRASS_COLOR);
    private final OcEngineTile forest = new OcEngineTile("forest", "Moist open land with trees.",
            0L, FOREST_COLOR);
    private final OcEngineTile hill = new OcEngineTile("hill", "Raised walkable ground.",
            0L, HILL_COLOR);
    private final OcEngineTile rock = new OcEngineTile("rock", "Impassable rock high ground.",
            0L, ROCK_COLOR);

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
                chunk.setTile(localX, localY, tileFor(originX + localX, originY + localY));
            }
        }
        return chunk;
    }

    // Terrain tile a world tile receives; exposed for tests and for map preview tools.
    @NonNull
    public OcEngineTile tileFor(int x, int y) {
        float elevation = elevation(x, y);
        if (elevation < SEA_THRESHOLD) {
            return water;
        }
        if (elevation < SAND_THRESHOLD) {
            return sand;
        }
        if (elevation >= ROCK_THRESHOLD) {
            return rock;
        }
        if (elevation >= HILL_THRESHOLD) {
            return hill;
        }
        return moisture(x, y) >= FOREST_THRESHOLD ? forest : grass;
    }

    // Whether a world tile ends up above the sea line.
    public boolean isLand(int x, int y) {
        return elevation(x, y) >= SEA_THRESHOLD;
    }

    // Elevation of a tile, built from four octaves of bilinear value noise and then blended
    // towards the origin height near the origin. The values concentrate in a bell well below the
    // theoretical span (OCTAVES weights sum to 1.875, divided by OCTAVES, so the reachable
    // maximum is 0.46875); the threshold constants above are calibrated to that bell.
    public float elevation(int x, int y) {
        float sum = 0f;
        float amplitude = 1f;
        float frequency = FREQUENCY;
        for (int octave = 0; octave < OCTAVES; octave++) {
            sum += sampleOctave(x, y, frequency, octave, ELEVATION_SALT) * amplitude;
            amplitude *= GAIN;
            frequency *= LACUNARITY;
        }
        float raw = sum / OCTAVES;
        float blend = originBlend(x, y);
        return raw + (ORIGIN_ELEVATION - raw) * blend;
    }

    // Moisture of a tile in [0, 1]; drives the forest boundary.
    public float moisture(int x, int y) {
        return sampleOctave(x, y, MOISTURE_FREQUENCY, 0, MOISTURE_SALT);
    }

    // How strongly a position is pulled to the origin elevation: 1 exactly at the origin and 0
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

    // One octave of value noise in [0, 1].
    private float sampleOctave(int x, int y, float frequency, int octave, long salt) {
        float scaledX = x * frequency;
        float scaledY = y * frequency;
        int cellX = fastFloor(scaledX);
        int cellY = fastFloor(scaledY);
        float fractionX = scaledX - cellX;
        float fractionY = scaledY - cellY;
        float smoothX = smooth(fractionX);
        float smoothY = smooth(fractionY);
        float value00 = unitHash(hash(cellX, cellY, octave, salt));
        float value10 = unitHash(hash(cellX + 1, cellY, octave, salt));
        float value01 = unitHash(hash(cellX, cellY + 1, octave, salt));
        float value11 = unitHash(hash(cellX + 1, cellY + 1, octave, salt));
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

    // Mixes a lattice coordinate, the octave and the seed into one well spread 64 bit hash.
    private long hash(int x, int y, int octave, long salt) {
        long mixed = seed ^ salt;
        mixed ^= x * 0x9E3779B97F4A7C15L;
        mixed = Long.rotateLeft(mixed, 29);
        mixed ^= y * 0xC2B2AE3D27D4EB4FL;
        mixed = Long.rotateLeft(mixed, 31);
        mixed ^= octave * 0x165667B19E3779F9L;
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
