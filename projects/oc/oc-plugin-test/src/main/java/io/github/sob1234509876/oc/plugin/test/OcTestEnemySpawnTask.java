package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineDeterministicRandom;
import lombok.NonNull;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

// The random hostile invasion: a foreign task the engine runs directly on the engine thread
// (the Runnable contract is the whole agreement for unknown tasks). Every INTERVAL_TICKS-th run
// it sweeps all loaded chunks of every dimension; a chunk seen for the first time rolls a small
// chance and, on a hit, spawns one hostile body at a random passable tile inside it.
//
// Determinism: the roll and the placement are not drawn from a shared mutable stream — they are
// derived per event from the world seed and the event's coordinates ("enemy-spawn:<dimension
// ordinal>:<chunk x>:<chunk y>" for the roll, "enemy-position:..." for the tile), so a replay
// from the same seed produces exactly the same spawns in the same chunks no matter how the
// sweeps interleave with the rest of the simulation.
//
// The task keeps itself alive: the end of every run() resubmits the very same instance, the
// self-continuation pattern of OcTestIronMineTask.
public class OcTestEnemySpawnTask implements OcEngineApiTask {

    // Sweep cadence in engine ticks.
    public static final int INTERVAL_TICKS = 20;

    // The per chunk spawn chance of a first-seen chunk.
    public static final float SPAWN_CHANCE = 0.01f;

    // Hostile bodies allowed alive across the whole world; a hit above the cap is skipped.
    public static final int MAX_HOSTILE_ENTITIES = 64;

    // Spawn weights: zombie 60, demon 25, hellhound 15 (out of 100).
    public static final int ZOMBIE_WEIGHT = 60;
    public static final int DEMON_WEIGHT = 25;
    public static final int HELLHOUND_WEIGHT = 15;

    // Position picking gives up on a chunk after this many dices (a fully impassable chunk
    // simply spawns nothing instead of spinning).
    private static final int POSITION_ATTEMPTS = 64;

    @NonNull
    private final OcEngine engine;

    // Cancel is a flag: the next drain drops a cancelled task, the run body never fires again.
    private boolean cancelled;

    // Countdown to the next sweep; the first sweep lands INTERVAL_TICKS ticks after submit.
    private int ticksUntilSweep = INTERVAL_TICKS;

    // The chunk keys already rolled on, "dimension ordinal:chunk x:chunk y" per entry.
    @NonNull
    private final Set<@NonNull String> seenChunks = new HashSet<>();

    public OcTestEnemySpawnTask(@NonNull OcEngine engine) {
        this.engine = engine;
    }

    @Override
    public void cancel() {
        this.cancelled = true;
    }

    // Runs on the engine thread at tick start (the drain phase), so a spawned body is already
    // in its chunk when the systems of this tick read the world.
    @Override
    public void run() {
        if (cancelled) {
            return;
        }
        ticksUntilSweep--;
        if (ticksUntilSweep <= 0) {
            sweepNow(engine, seenChunks);
            ticksUntilSweep = INTERVAL_TICKS;
        }
        // Self-continuation: put this instance back into the queue for the next tick.
        engine.submit(this);
    }

    // One full sweep over the loaded chunks; static and package visible so a test can drive a
    // sweep without waiting out the tick cadence. The seen set carries across sweeps (per task
    // instance) so every chunk rolls exactly once over the task's lifetime.
    static void sweepNow(@NonNull OcEngine engine, @NonNull Set<@NonNull String> seenChunks) {
        List<OcEngineDimension> dimensions = engine.dimensions();
        for (int dimensionId = 0; dimensionId < dimensions.size(); dimensionId++) {
            OcEngineDimension dimension = dimensions.get(dimensionId);
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                String key = dimensionId + ":" + chunk.getX() + ":" + chunk.getY();
                if (!seenChunks.add(key)) {
                    continue;
                }
                if (!rollHit(engine.getSeed(), dimensionId, chunk.getX(), chunk.getY())) {
                    continue;
                }
                spawnInto(engine, dimension, chunk);
            }
        }
    }

    // The deterministic per chunk roll: derived from the world seed and the chunk's identity,
    // so the same seed always answers the same hit or miss for a given chunk.
    public static boolean rollHit(long seed, long dimensionId, long chunkX, long chunkY) {
        return OcEngineDeterministicRandom
                .forStream(seed, "enemy-spawn:" + dimensionId + ":" + chunkX + ":" + chunkY)
                .chance(SPAWN_CHANCE);
    }

    // Spawns one hostile body at a random passable tile of the chunk, honouring the alive cap.
    // A fully impassable chunk (all water or rock) spawns nothing.
    static void spawnInto(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineChunk chunk) {
        if (hostileCount(engine) >= MAX_HOSTILE_ENTITIES) {
            return;
        }
        int dimensionId = engine.dimensions().indexOf(dimension);
        var placement = OcEngineDeterministicRandom.forStream(engine.getSeed(),
                "enemy-position:" + dimensionId + ":" + chunk.getX() + ":" + chunk.getY());
        var passability = engine.passability(dimension);
        for (int attempt = 0; attempt < POSITION_ATTEMPTS; attempt++) {
            long tileX = chunk.getX() * OcEngineChunk.DEFAULT_WIDTH
                    + placement.nextInt(OcEngineChunk.DEFAULT_WIDTH);
            long tileY = chunk.getY() * OcEngineChunk.DEFAULT_HEIGHT
                    + placement.nextInt(OcEngineChunk.DEFAULT_HEIGHT);
            if (!passability.passable((int) tileX, (int) tileY)) {
                continue;
            }
            OcEngineInstances.spawn(engine, pickHostile(engine, placement), dimension,
                    tileX, tileY);
            return;
        }
    }

    // The weighted body pick off the same placement stream: 60 zombie, 25 demon, 15 hellhound.
    @NonNull
    static OcEngineEntity pickHostile(@NonNull OcEngine engine,
            @NonNull OcEngineDeterministicRandom placement) {
        int roll = placement.nextInt(
                ZOMBIE_WEIGHT + DEMON_WEIGHT + HELLHOUND_WEIGHT);
        String name = roll < ZOMBIE_WEIGHT
                ? OcTestContentFactory.ZOMBIE_ENTITY_NAME
                : roll < ZOMBIE_WEIGHT + DEMON_WEIGHT
                        ? OcTestContentFactory.DEMON_ENTITY_NAME
                        : OcTestContentFactory.HELLHOUND_ENTITY_NAME;
        return (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class).get(name);
    }

    // How many undead bodies are alive over all loaded chunks; the cap counter.
    public static int hostileCount(@NonNull OcEngine engine) {
        var undead = (OcEngineApiTeam) engine.registryOf(OcEngineApiTeam.class)
                .get(OcTestContentFactory.UNDEAD_TEAM_NAME);
        if (undead == null) {
            return 0;
        }
        int total = 0;
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getType().getTeam() == undead) {
                        total++;
                    }
                }
            }
        }
        return total;
    }
}
