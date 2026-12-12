package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The hostile life the plugin keeps running on its own: the hell dimension, the deterministic
// random invasion and the night zombie pressure. One behaviour group per @Test.
class OcTestContentInvasionTest {

    // A quiet world loads exactly two chunks per tick (the forced origins of surface and hell),
    // so the seed helpers pin both rolls: one seed that hits only the surface origin, one that
    // misses both origins. Used so the spawn and cap tests exercise the exact path they mean to.
    private static long seedWithSurfaceOriginHitOnly() {
        for (long seed = 1L; seed < 100_000L; seed++) {
            if (OcTestEnemySpawnTask.rollHit(seed, 0L, 0L, 0L)
                    && !OcTestEnemySpawnTask.rollHit(seed, 1L, 0L, 0L)) {
                return seed;
            }
        }
        throw new IllegalStateException("no seed with a surface-origin-only hit in range");
    }

    private static long seedWithoutOriginHits() {
        for (long seed = 1L; seed < 100_000L; seed++) {
            if (!OcTestEnemySpawnTask.rollHit(seed, 0L, 0L, 0L)
                    && !OcTestEnemySpawnTask.rollHit(seed, 1L, 0L, 0L)) {
                return seed;
            }
        }
        throw new IllegalStateException("no seed without origin hits in range");
    }

    // The hostile bodies of one engine, as a comparable "id:type:x:y" list in scan order.
    private static List<String> hostileSignatures(OcEngine engine) {
        List<String> out = new ArrayList<>();
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance entity
                        : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getType().getTeam() == OcTestSupport.team(engine,
                            OcTestContentFactory.UNDEAD_TEAM_KEY)) {
                        out.add(entity.getId() + ":" + entity.getType().getNameKey() + ":"
                                + entity.getLocation().getX() + ":" + entity.getLocation().getY());
                    }
                }
            }
        }
        return out;
    }

    @Test
    @DisplayName("hell 维度：dimensions() 扁平化序号 1，挂 inferno 天气，种子派生确定")
    void hellDimensionIsSecondInTheFlattenedList() {
        OcEngine engine = OcTestSupport.engine(1L);

        assertEquals(2, engine.dimensions().size(), "surface plus hell");
        assertEquals("surface", engine.dimensions().get(0).getNameKey());
        assertEquals("hell", engine.dimensions().get(1).getNameKey(),
                "the underworld sits at flattened index 1");

        var hell = engine.dimensions().get(1);
        assertEquals(OcTestContentFactory.INFERNO_WEATHER_KEY,
                hell.getWeather().getNameKey(), "the underworld burns under the inferno sky");

        // The hell map joined the engine's map set with its own description.
        boolean found = false;
        for (var map : engine.getMaps()) {
            if (map.getNameKey().equals(OcTestContentFactory.HELL_MAP_NAME)) {
                found = true;
            }
        }
        assertTrue(found, "the hell map joined the engine's map set");

        // The generator seed is a deterministic derivative of the world seed (the twin engine
        // derives the same one).
        OcEngine twin = OcTestSupport.engine(1L);
        assertEquals(hell.getGenerator().getSeed(),
                twin.dimensions().get(1).getGenerator().getSeed(),
                "the derived generator seed follows the world seed");
    }

    @Test
    @DisplayName("夜晚窗口：24000 周期内 [13000, 23000) 为夜，边界值与负数时钟对")
    void nightWindowFollowsTheFixedConvention() {
        assertFalse(OcTestNightZombieTask.isNight(0L), "tick zero is day");
        assertFalse(OcTestNightZombieTask.isNight(12_999L), "the tick before dusk is day");
        assertTrue(OcTestNightZombieTask.isNight(13_000L), "dusk opens the night");
        assertTrue(OcTestNightZombieTask.isNight(17_000L), "midnight is night");
        assertTrue(OcTestNightZombieTask.isNight(22_999L), "the tick before dawn is night");
        assertFalse(OcTestNightZombieTask.isNight(23_000L), "dawn closes the night");
        assertTrue(OcTestNightZombieTask.isNight(13_000L + 24_000L),
                "the window repeats every 24000 ticks");
        assertFalse(OcTestNightZombieTask.isNight(-1L), "a negative clock stays honest");
        assertTrue(OcTestNightZombieTask.isNight(-24_000L + 13_500L),
                "floor-mod wraps negative clocks into the same phase");
    }

    @Test
    @DisplayName("1% 掷点：同种子同 chunk 恒同结果，双引擎跑出同一批敌军")
    void invasionRollsAreDeterministic() {
        long seed = 7L;
        assertEquals(OcTestEnemySpawnTask.rollHit(seed, 0L, 0L, 0L),
                OcTestEnemySpawnTask.rollHit(seed, 0L, 0L, 0L),
                "the derived roll answers the same for repeated calls");
        assertEquals(OcTestEnemySpawnTask.rollHit(seed, 1L, 0L, 0L),
                OcTestEnemySpawnTask.rollHit(seed, 1L, 0L, 0L),
                "the hell chunk roll is equally stable");

        // Two engines on the same seed run the same sweeps and spawn the same bodies at the
        // same places with the same instance ids.
        OcEngine first = OcTestSupport.engine(seed);
        OcEngine second = OcTestSupport.engine(seed);
        for (int i = 0; i < 40; i++) {
            first.tick();
            second.tick();
        }
        assertEquals(hostileSignatures(first), hostileSignatures(second),
                "same seed, same invasion");
    }

    @Test
    @DisplayName("命中即生成：仅 surface 原点命中的种子在首个 sweep 后正好一具敌军")
    void aRolledChunkSpawnsOneHostile() {
        long seed = seedWithSurfaceOriginHitOnly();
        OcEngine engine = OcTestSupport.engine(seed);
        engine.dimensions().get(0).loadChunk(0L, 0L);
        assertEquals(0, OcTestEnemySpawnTask.hostileCount(engine), "a fresh world is peaceful");

        for (int i = 0; i < OcTestEnemySpawnTask.INTERVAL_TICKS; i++) {
            engine.tick();
        }
        assertEquals(1, OcTestEnemySpawnTask.hostileCount(engine),
                "the hit chunk spawned exactly one hostile body");
    }

    @Test
    @DisplayName("敌军上限：63 具时命中 chunk 补到 64，满员 64 具时命中 chunk 跳过")
    void theInvasionRespectsTheHostileCap() {
        long seed = seedWithSurfaceOriginHitOnly();
        int cap = OcTestEnemySpawnTask.MAX_HOSTILE_ENTITIES;

        // The control run below the cap fills up: the rolled chunk spawns the last body.
        OcEngine control = OcTestSupport.engine(seed);
        control.dimensions().get(0).loadChunk(0L, 0L);
        var zombie = OcTestSupport.entity(control, OcTestContentFactory.ZOMBIE_ENTITY_KEY);
        for (int i = 0; i < cap - 1; i++) {
            OcEngineInstances.spawn(control, zombie, control.dimensions().get(0), 0L, 0L);
        }
        for (int i = 0; i < OcTestEnemySpawnTask.INTERVAL_TICKS; i++) {
            control.tick();
        }
        assertEquals(cap, OcTestEnemySpawnTask.hostileCount(control),
                "one below the cap the rolled chunk still spawns");

        // The capped run: at the cap the hit is skipped, the world stays at the limit.
        OcEngine capped = OcTestSupport.engine(seed);
        capped.dimensions().get(0).loadChunk(0L, 0L);
        var cappedZombie = OcTestSupport.entity(capped, OcTestContentFactory.ZOMBIE_ENTITY_KEY);
        for (int i = 0; i < cap; i++) {
            OcEngineInstances.spawn(capped, cappedZombie, capped.dimensions().get(0), 0L, 0L);
        }
        for (int i = 0; i < OcTestEnemySpawnTask.INTERVAL_TICKS; i++) {
            capped.tick();
        }
        assertEquals(cap, OcTestEnemySpawnTask.hostileCount(capped),
                "at the cap the rolled chunk spawns nothing");
    }

    @Test
    @DisplayName("夜晚僵尸：夜里每 100 tick 生成一只，白天不生成，32 只封顶")
    void nightZombiesSpawnOnlyAtNightAndRespectTheCap() {
        // A quiet seed: the random invasion stays silent, so the zombie counts are the night
        // task's alone.
        long seed = seedWithoutOriginHits();

        // Night run: the clock parked inside the window, one zombie after the cadence fires.
        OcEngine night = OcTestSupport.engine(seed);
        night.dimensions().get(0).setTime(OcTestNightZombieTask.NIGHT_START_TICK + 100L);
        for (int i = 0; i < OcTestNightZombieTask.INTERVAL_TICKS; i++) {
            night.tick();
        }
        assertEquals(1, OcTestNightZombieTask.zombieCount(night),
                "night pressed one zombie onto the surface world");

        // Day run: the same procedure in daylight spawns nothing.
        OcEngine day = OcTestSupport.engine(seed);
        day.dimensions().get(0).setTime(OcTestNightZombieTask.NIGHT_END_TICK + 100L);
        for (int i = 0; i < OcTestNightZombieTask.INTERVAL_TICKS; i++) {
            day.tick();
        }
        assertEquals(0, OcTestNightZombieTask.zombieCount(day), "daytime stays peaceful");

        // Cap run: at the alive cap the night spawn is skipped.
        OcEngine capped = OcTestSupport.engine(seed);
        capped.dimensions().get(0).setTime(OcTestNightZombieTask.NIGHT_START_TICK + 100L);
        var zombie = OcTestSupport.entity(capped, OcTestContentFactory.ZOMBIE_ENTITY_KEY);
        for (int i = 0; i < OcTestNightZombieTask.MAX_ZOMBIES; i++) {
            OcEngineInstances.spawn(capped, zombie, capped.dimensions().get(0), 0L, 0L);
        }
        for (int i = 0; i < OcTestNightZombieTask.INTERVAL_TICKS; i++) {
            capped.tick();
        }
        assertEquals(OcTestNightZombieTask.MAX_ZOMBIES, OcTestNightZombieTask.zombieCount(capped),
                "the night spawn honours the alive cap");
    }

    @Test
    @DisplayName("生成落点：敌军站在命中 chunk 内的可通行地块上")
    void spawnsLandOnPassableTilesInsideTheirChunk() {
        long seed = seedWithSurfaceOriginHitOnly();
        OcEngine engine = OcTestSupport.engine(seed);
        engine.dimensions().get(0).loadChunk(0L, 0L);
        for (int i = 0; i < OcTestEnemySpawnTask.INTERVAL_TICKS; i++) {
            engine.tick();
        }
        assertEquals(1, OcTestEnemySpawnTask.hostileCount(engine));

        OcEngineEntityInstance hostile = null;
        for (var dimension : engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (raw instanceof OcEngineChunk chunk
                        && !OcEngineChunkAccess.entitiesIn(chunk).isEmpty()) {
                    hostile = OcEngineChunkAccess.entitiesIn(chunk).get(0);
                }
            }
        }
        assertNotNull(hostile, "the spawned hostile is findable in a loaded chunk");
        assertTrue(hostile.getType().getTeam() == OcTestSupport.team(engine,
                        OcTestContentFactory.UNDEAD_TEAM_KEY),
                "the spawned body fights for the undead");
        assertEquals(0L, Math.floorDiv((long) hostile.getLocation().getX(),
                        OcEngineChunk.DEFAULT_WIDTH),
                "the spawn stays inside the rolled chunk");
        assertEquals(0L, Math.floorDiv((long) hostile.getLocation().getY(),
                        OcEngineChunk.DEFAULT_HEIGHT),
                "the spawn stays inside the rolled chunk");
        assertTrue(engine.passability((OcEngineDimension) hostile.getLocation().getDimension())
                        .passable((int) hostile.getLocation().getX(),
                                (int) hostile.getLocation().getY()),
                "the spawn stands on a passable tile");
    }
}
