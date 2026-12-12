package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineDeterministicRandom;
import lombok.NonNull;

import java.util.List;

// The night zombie pressure: a foreign task the engine runs directly on the engine thread
// (the Runnable contract is the whole agreement for unknown tasks). Every INTERVAL_TICKS-th run
// it checks the surface world's clock and, while it reads night, spawns one zombie at a random
// passable tile of a random loaded surface chunk — the cheap main force the undead faction
// brings after dark.
//
// Night convention (fixed here because the engine dimension has no day/night cycle of its own):
// OcEngineDimension carries only a plain clock that the chunk loading system advances one unit
// per tick (dimension.setTime(getTime() + 1)), so there is no cycle semantic to read. The
// content plugin therefore defines night as dimension.getTime() % 24000 in [13000, 23000) —
// the classic Minecraft-shaped day count — and this is the single convention every consumer
// (content and client) must key on.
//
// Determinism: the chunk and the tile are derived per event from the world seed and the tick
// ("night-zombie:<tick>" for the chunk pick, "night-zombie-position:<tick>" for the tile), so
// a replay from the same seed spawns the same zombies at the same places and times.
//
// The task keeps itself alive: the end of every run() resubmits the very same instance, the
// self-continuation pattern of OcTestIronMineTask.
public class OcTestNightZombieTask implements OcEngineApiTask {

    // Spawn cadence in engine ticks (while it is night).
    public static final int INTERVAL_TICKS = 100;

    // The length of the fixed day/night phase cycle the convention defines.
    public static final int NIGHT_PERIOD_TICKS = 24000;

    // The night window inside one period: [NIGHT_START_TICK, NIGHT_END_TICK).
    public static final int NIGHT_START_TICK = 13000;
    public static final int NIGHT_END_TICK = 23000;

    // Zombies allowed alive across the whole world; a spawn above the cap is skipped.
    public static final int MAX_ZOMBIES = 32;

    // Position picking gives up on a chunk after this many dices (a fully impassable chunk
    // simply spawns nothing instead of spinning).
    private static final int POSITION_ATTEMPTS = 64;

    @NonNull
    private final OcEngine engine;

    // Cancel is a flag: the next drain drops a cancelled task, the run body never fires again.
    private boolean cancelled;

    // Countdown to the next spawn window; the first lands INTERVAL_TICKS ticks after submit.
    private int ticksUntilSpawn = INTERVAL_TICKS;

    public OcTestNightZombieTask(@NonNull OcEngine engine) {
        this.engine = engine;
    }

    @Override
    public void cancel() {
        this.cancelled = true;
    }

    // Runs on the engine thread at tick start (the drain phase), so a spawned zombie is already
    // in its chunk when the systems of this tick read the world.
    @Override
    public void run() {
        if (cancelled) {
            return;
        }
        ticksUntilSpawn--;
        if (ticksUntilSpawn <= 0) {
            spawnAtNight(engine);
            ticksUntilSpawn = INTERVAL_TICKS;
        }
        // Self-continuation: put this instance back into the queue for the next tick.
        engine.submit(this);
    }

    // The night window of the fixed convention: a dimension time is night when its phase inside
    // the 24000 tick period falls into [13000, 23000). Floor-mod keeps negative clocks honest.
    public static boolean isNight(long dimensionTime) {
        long phase = Math.floorMod(dimensionTime, NIGHT_PERIOD_TICKS);
        return phase >= NIGHT_START_TICK && phase < NIGHT_END_TICK;
    }

    // One night spawn: a random loaded chunk of the surface world (the flattened dimension
    // list's first entry is the surface world by content contract), a random passable tile in
    // it, honouring the alive cap. Daytime does nothing.
    static void spawnAtNight(@NonNull OcEngine engine) {
        List<OcEngineDimension> dimensions = engine.dimensions();
        if (dimensions.isEmpty() || !isNight(dimensions.get(0).getTime())) {
            return;
        }
        var surface = dimensions.get(0);
        var loaded = surface.getLoadedChunks().stream()
                .filter(OcEngineChunk.class::isInstance)
                .map(OcEngineChunk.class::cast)
                .toList();
        if (loaded.isEmpty()) {
            return;
        }
        long tick = engine.getTick();
        var chunkPick = OcEngineDeterministicRandom.forStream(engine.getSeed(),
                "night-zombie:" + tick);
        var chunk = loaded.get(chunkPick.nextInt(loaded.size()));
        if (zombieCount(engine) >= MAX_ZOMBIES) {
            return;
        }
        var placement = OcEngineDeterministicRandom.forStream(engine.getSeed(),
                "night-zombie-position:" + tick);
        var passability = engine.passability(surface);
        for (int attempt = 0; attempt < POSITION_ATTEMPTS; attempt++) {
            long tileX = chunk.getX() * OcEngineChunk.DEFAULT_WIDTH
                    + placement.nextInt(OcEngineChunk.DEFAULT_WIDTH);
            long tileY = chunk.getY() * OcEngineChunk.DEFAULT_HEIGHT
                    + placement.nextInt(OcEngineChunk.DEFAULT_HEIGHT);
            if (!passability.passable((int) tileX, (int) tileY)) {
                continue;
            }
            var zombie = (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class)
                    .get(OcTestContentFactory.ZOMBIE_ENTITY_KEY);
            OcEngineInstances.spawn(engine, zombie, surface, tileX, tileY);
            return;
        }
    }

    // How many zombies are alive over all loaded chunks of every dimension; the cap counter.
    public static int zombieCount(@NonNull OcEngine engine) {
        int total = 0;
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getType().getNameKey()
                            .equals(OcTestContentFactory.ZOMBIE_ENTITY_KEY)) {
                        total++;
                    }
                }
            }
        }
        return total;
    }
}
