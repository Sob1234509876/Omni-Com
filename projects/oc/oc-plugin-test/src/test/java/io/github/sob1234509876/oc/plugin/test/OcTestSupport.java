package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineMap;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipe;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiWeather;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Shared harness for the content plugin suite: one engine with the plugin content
// registered, typed lookups of the registered content and the small world helpers the
// engine's own test suite duplicates (a second dimension, road stamped ground, bullet
// counts). Every test runs a fresh plugin against a fresh engine, so no state leaks
// between tests.
@UtilityClass
public class OcTestSupport {

    // A fresh engine with the full test content registered through a fresh plugin instance.
    @NonNull
    public OcEngine engine(long seed) {
        return engine(new OcTestContentPlugin(), seed);
    }

    // The same, but the caller keeps the plugin instance (the recycle counter accessor).
    @NonNull
    public OcEngine engine(@NonNull OcTestContentPlugin plugin, long seed) {
        OcEngine engine = new OcEngine(seed);
        engine.init();
        plugin.onRegister(engine);
        return engine;
    }

    // The default surface dimension of the engine.
    @NonNull
    public OcEngineDimension dimension(@NonNull OcEngine engine) {
        return engine.dimensions().get(0);
    }

    // A second dimension on the same map, the portal test's destination world.
    @NonNull
    public OcEngineDimension secondDimension(@NonNull OcEngine engine) {
        OcEngineDimension moon = new OcEngineDimension("moon", "The second dimension of a test.",
                0L, new OcEngineWeather("clear", "test weather", 0L,
                        OcEngineTextures.DEFAULT_TEXTURE),
                new OcEngineNoiseChunkGenerator(7L));
        ((OcEngineMap) engine.getMaps().iterator().next()).getDimensions().add(moon);
        return moon;
    }

    @NonNull
    public OcEngineEntity entity(@NonNull OcEngine engine, @NonNull String name) {
        return (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class).get(name);
    }

    @NonNull
    public OcEngineBuilding building(@NonNull OcEngine engine, @NonNull String name) {
        return (OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class).get(name);
    }

    @NonNull
    public OcEngineTile tile(@NonNull OcEngine engine, @NonNull String name) {
        return (OcEngineTile) engine.registryOf(OcEngineApiTile.class).get(name);
    }

    @NonNull
    public OcEngineItem item(@NonNull OcEngine engine, @NonNull String name) {
        return (OcEngineItem) engine.registryOf(OcEngineApiItem.class).get(name);
    }

    @NonNull
    public OcEngineApiRecipe recipe(@NonNull OcEngine engine, @NonNull String name) {
        return engine.registryOf(OcEngineApiRecipe.class).get(name);
    }

    @NonNull
    public OcEngineApiBuildRecipe buildRecipe(@NonNull OcEngine engine, @NonNull String name) {
        return engine.registryOf(OcEngineApiBuildRecipe.class).get(name);
    }

    @NonNull
    public OcEngineApiEntityRecipe entityRecipe(@NonNull OcEngine engine, @NonNull String name) {
        return engine.registryOf(OcEngineApiEntityRecipe.class).get(name);
    }

    @NonNull
    public OcEngineApiTurret turret(@NonNull OcEngine engine, @NonNull String name) {
        return engine.registryOf(OcEngineApiTurret.class).get(name);
    }

    @NonNull
    public OcEngineApiBullet bullet(@NonNull OcEngine engine, @NonNull String name) {
        return engine.registryOf(OcEngineApiBullet.class).get(name);
    }

    @NonNull
    public OcEngineAntiBullet antiBullet(@NonNull OcEngine engine, @NonNull String name) {
        return engine.registryOf(OcEngineAntiBullet.class).get(name);
    }

    @NonNull
    public OcEngineApiPipe pipe(@NonNull OcEngine engine, @NonNull String name) {
        return engine.registryOf(OcEngineApiPipe.class).get(name);
    }

    @NonNull
    public OcEngineApiPortal portal(@NonNull OcEngine engine, @NonNull String name) {
        return engine.registryOf(OcEngineApiPortal.class).get(name);
    }

    @NonNull
    public OcEngineWeather weather(@NonNull OcEngine engine, @NonNull String name) {
        return (OcEngineWeather) engine.registryOf(OcEngineApiWeather.class).get(name);
    }

    @NonNull
    public OcEngineApiTeam team(@NonNull OcEngine engine, @NonNull String name) {
        return engine.registryOf(OcEngineApiTeam.class).get(name);
    }

    // The first inventory instance of an entity, cast for the mutation helpers.
    @NonNull
    public OcEngineInventoryInstance bag(@NonNull OcEngineEntityInstance entity) {
        return (OcEngineInventoryInstance) entity.getInventories().get(0);
    }

    // Stamps the loaded area up to the given tile with the road tile, so routes and spawn
    // sweeps stay noise independent — and the road tile gets exercised on every stamp.
    public void stampRoad(@NonNull OcEngine engine, long maxTileX, long maxTileY) {
        OcEngineTile road = tile(engine, OcTestContentFactory.ROAD_TILE_NAME);
        OcEngineDimension dimension = dimension(engine);
        for (long cx = 0L; cx <= Math.floorDiv(maxTileX, OcEngineChunk.DEFAULT_WIDTH); cx++) {
            for (long cy = 0L; cy <= Math.floorDiv(maxTileY, OcEngineChunk.DEFAULT_HEIGHT); cy++) {
                OcEngineChunk stamped = dimension.loadChunk(cx, cy);
                for (int ty = 0; ty < OcEngineChunk.DEFAULT_HEIGHT; ty++) {
                    for (int tx = 0; tx < OcEngineChunk.DEFAULT_WIDTH; tx++) {
                        stamped.setTile(tx, ty, road);
                    }
                }
            }
        }
    }

    // The same sweep with the grass tile: the land plus buildable ground the build order tile
    // gate needs when a test raises a building outside the noise generator's tagless palette.
    public void stampGrass(@NonNull OcEngine engine, long maxTileX, long maxTileY) {
        OcEngineTile grass = tile(engine, OcTestContentFactory.GRASS_TILE_NAME);
        OcEngineDimension dimension = dimension(engine);
        for (long cx = 0L; cx <= Math.floorDiv(maxTileX, OcEngineChunk.DEFAULT_WIDTH); cx++) {
            for (long cy = 0L; cy <= Math.floorDiv(maxTileY, OcEngineChunk.DEFAULT_HEIGHT); cy++) {
                OcEngineChunk stamped = dimension.loadChunk(cx, cy);
                for (int ty = 0; ty < OcEngineChunk.DEFAULT_HEIGHT; ty++) {
                    for (int tx = 0; tx < OcEngineChunk.DEFAULT_WIDTH; tx++) {
                        stamped.setTile(tx, ty, grass);
                    }
                }
            }
        }
    }

    // Total number of flying bullets over all loaded chunks.
    public int bulletCount(@NonNull OcEngine engine) {
        int total = 0;
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (io.github.sob1234509876.oc.engine.api.OcEngineApiChunk raw
                    : dimension.getLoadedChunks()) {
                if (raw instanceof OcEngineChunk chunk) {
                    total += OcEngineChunkAccess.bulletsIn(chunk).size();
                }
            }
        }
        return total;
    }

    // How many live entities of the given type exist over all loaded chunks.
    public int countUnits(@NonNull OcEngine engine, @NonNull OcEngineApiEntity type) {
        int total = 0;
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (io.github.sob1234509876.oc.engine.api.OcEngineApiChunk raw
                    : dimension.getLoadedChunks()) {
                if (raw instanceof OcEngineChunk chunk) {
                    for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                        if (entity.getType() == type) {
                            total++;
                        }
                    }
                }
            }
        }
        return total;
    }

    // The engine amounts compare by value, never by identity (no equals override on the
    // numbers), so every amount assertion goes through compareTo.
    public void assertAmount(long expected, @NonNull OcGggIntegerNumber actual) {
        assertEquals(0L, actual.compareTo(OcEngineAmounts.natural(expected)),
                "expected " + expected + " but was " + actual);
    }

    public void assertAmount(long expected, @NonNull OcGggIntegerNumber actual,
            @NonNull String message) {
        assertEquals(0L, actual.compareTo(OcEngineAmounts.natural(expected)),
                message + " (expected " + expected + " but was " + actual + ")");
    }

    // Ticks until the executor's own mixed queue runs idle again (order finished), bounded
    // so a bug cannot spin the suite; returns the number of ticks taken.
    public int runUntilIdle(@NonNull OcEngine engine,
            @NonNull OcEngineEntityInstance executor, int maxTicks) {
        return runUntilIdle(engine, executor.getOrderQueue(), maxTicks);
    }

    // The same wait for a component queue (factory/builder orders never ride the owner's
    // mixed queue, so their completion needs the component queue watched).
    public int runUntilIdle(@NonNull OcEngine engine,
            @NonNull io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue<?> queue,
            int maxTicks) {
        for (int i = 0; i < maxTicks; i++) {
            engine.tick();
            if (queue.getCurrent().get().isEmpty()) {
                return i + 1;
            }
        }
        return maxTicks;
    }
}
