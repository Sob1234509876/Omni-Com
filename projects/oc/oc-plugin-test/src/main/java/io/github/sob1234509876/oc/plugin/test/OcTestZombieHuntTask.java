package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

// The zombie threat: a foreign task the engine runs directly on the engine thread (the Runnable
// contract is the whole agreement for unknown tasks). Every INTERVAL_TICKS-th run every live
// zombie sweeps its surroundings for the nearest body the undead camp judges hostile and —
// when one stands inside the aggro range and the zombie is not already chasing — offers an
// ATTACK order on the zombie's own queue. The order path is the engine's existing one: the
// combat system marches the chaser into striking distance and the claw turret (the melee weapon
// the content enrichment mounts on the zombie body) lands the damage; nothing here invents a
// second combat mechanism.
//
// Frequency and reach are deliberately restrained: one sweep every two seconds, one aggro range
// per zombie, at most one standing chase per zombie (an already attacking zombie is skipped, so
// the sweep never thrashes a live engagement). The claw's own cooldown does the per-hit pacing.
//
// Determinism: no random source and no clock — the nearest candidate wins by squared distance
// with the instance id as the tie breaker, the same deterministic acquisition rule the combat
// system's turrets share, so a replay from the same seed produces the same hunts.
//
// The task keeps itself alive: the end of every run() resubmits the very same instance, the
// self-continuation pattern of OcTestNightZombieTask.
public class OcTestZombieHuntTask implements OcEngineApiTask {

    // Sweep cadence in engine ticks (20 ticks read as one second at the content's tick feel;
    // two seconds per sweep keeps the pressure honest without per-tick scans).
    public static final int INTERVAL_TICKS = 40;

    // A zombie hunts the nearest hostile body within this many tiles of its own position.
    public static final double AGGRO_RANGE = 16d;

    // The issuer marker the staged ATTACK orders carry (who ordered the chase: the hunt task).
    public static final String ISSUER = "oc-test-zombie-hunt";

    @NonNull
    private final OcEngine engine;

    // Cancel is a flag: the next drain drops a cancelled task, the run body never fires again.
    private boolean cancelled;

    // Countdown to the next sweep; the first lands INTERVAL_TICKS ticks after submit.
    private int ticksUntilSweep = INTERVAL_TICKS;

    public OcTestZombieHuntTask(@NonNull OcEngine engine) {
        this.engine = engine;
    }

    @Override
    public void cancel() {
        this.cancelled = true;
    }

    // Runs on the engine thread at tick start (the drain phase), so a staged chase order is
    // already on its queue when the combat system of this tick reads the world.
    @Override
    public void run() {
        if (cancelled) {
            return;
        }
        ticksUntilSweep--;
        if (ticksUntilSweep <= 0) {
            sweep(engine);
            ticksUntilSweep = INTERVAL_TICKS;
        }
        // Self-continuation: put this instance back into the queue for the next tick.
        engine.submit(this);
    }

    // One sweep: every live zombie of every loaded chunk acquires its nearest hostile body
    // inside the aggro range, unless it is already executing a chase.
    static void sweep(@NonNull OcEngine engine) {
        OcEngineApiTeam undead = (OcEngineApiTeam) engine.registryOf(OcEngineApiTeam.class)
                .get(OcTestContentFactory.UNDEAD_TEAM_KEY);
        if (undead == null) {
            return;
        }
        for (OcEngineEntityInstance zombie : zombies(engine)) {
            if (alreadyChasing(zombie)) {
                continue;
            }
            OcEngineEntityInstance prey = nearestHostile(engine, zombie, undead);
            if (prey != null) {
                zombie.getOrderQueue().offer(new OcEngineAttackOrder(ISSUER, prey));
            }
        }
    }

    // Every live zombie entity over all loaded chunks of every dimension, in chunk insertion
    // order. Zombies spawn on the surface, but the sweep reads every dimension so a hell side
    // zombie would hunt there too.
    @NonNull
    private static List<@NonNull OcEngineEntityInstance> zombies(
            @NonNull OcEngine engine) {
        var found = new ArrayList<OcEngineEntityInstance>();
        for (var dimension : engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getType().getNameKey()
                            .equals(OcTestContentFactory.ZOMBIE_ENTITY_KEY)) {
                        found.add(entity);
                    }
                }
            }
        }
        return found;
    }

    // Whether the zombie's queue is already executing an attack order (a live engagement the
    // sweep must not disturb; the order completes on its own when the prey dies or the stall
    // budget runs out, and the next sweep re-acquires).
    private static boolean alreadyChasing(@NonNull OcEngineEntityInstance zombie) {
        return zombie.getOrderQueue().getCurrent().get().orElse(null)
                instanceof OcEngineAttackOrder;
    }

    // The nearest body of the zombie's own dimension that the undead camp judges hostile, by
    // squared distance with the instance id as the tie breaker; null when nothing stands inside
    // the aggro range. The camp judgment is the combat system's own isEnemy rule, so the hunt
    // never targets a fellow undead body.
    private static OcEngineEntityInstance nearestHostile(@NonNull OcEngine engine,
            @NonNull OcEngineEntityInstance zombie, @NonNull OcEngineApiTeam undead) {
        if (zombie.getChunk() == null) {
            return null;
        }
        var dimension = OcEngineChunkAccess.dimensionOf(engine, zombie.getChunk());
        double fromX = zombie.getLocation().getX();
        double fromY = zombie.getLocation().getY();
        double rangeSquared = AGGRO_RANGE * AGGRO_RANGE;
        OcEngineEntityInstance best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var raw : dimension.getLoadedChunks()) {
            if (!(raw instanceof OcEngineChunk chunk)) {
                continue;
            }
            for (OcEngineApiEntityInstance candidate : OcEngineChunkAccess.entitiesIn(chunk)) {
                if (!undead.isEnemy(candidate.getType().getTeam())) {
                    continue;
                }
                double dx = candidate.getLocation().getX() - fromX;
                double dy = candidate.getLocation().getY() - fromY;
                double distance = dx * dx + dy * dy;
                if (distance > rangeSquared) {
                    continue;
                }
                if (distance < bestDistance
                        || (distance == bestDistance && best != null
                                && candidate.getId().compareTo(best.getId()) < 0)) {
                    best = (OcEngineEntityInstance) candidate;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }
}
