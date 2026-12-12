package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import lombok.NonNull;

// The iron mine's self-continuing production tick: a foreign task the engine runs directly on
// the engine thread (the Runnable contract is the whole agreement for unknown tasks). Every
// INTERVAL_TICKS-th run it sweeps all loaded chunks for iron-mine buildings and puts one
// iron-ore into the first inventory of the mine that is not full (a put that actually raises
// the stored amount marks the inventory as entered; a full one is skipped in favour of the
// next), so one sweep yields one ore per mine — never one per inventory, which would mint ore
// out of thin air on multi inventory mines — and a mine whose every inventory is full simply
// produces nothing until space frees up.
//
// The task keeps itself alive: the end of every run() resubmits the very same instance, so the
// cycle continues until cancel() marks it (the task system drops cancelled tasks at drain
// time) or the engine goes away. This is the content plugin's answer to the engine having no
// building production system yet.
public class OcTestIronMineTask implements OcEngineApiTask {

    // Sweep cadence in engine ticks.
    public static final int INTERVAL_TICKS = 20;

    // Ore added per sweep, before the capacity clamp.
    public static final long ORE_PER_SWEEP = 1L;

    @NonNull
    private final OcEngine engine;

    // Cancel is a flag: the next drain drops a cancelled task, the run body never fires again.
    private boolean cancelled;

    // Countdown to the next sweep; the first sweep lands INTERVAL_TICKS ticks after submit.
    private int ticksUntilSweep = INTERVAL_TICKS;

    public OcTestIronMineTask(@NonNull OcEngine engine) {
        this.engine = engine;
    }

    @Override
    public void cancel() {
        this.cancelled = true;
    }

    // Runs on the engine thread at tick start (the drain phase), so the ore is already in the
    // stock when the systems of this tick read the world.
    @Override
    public void run() {
        if (cancelled) {
            return;
        }
        ticksUntilSweep--;
        if (ticksUntilSweep <= 0) {
            sweep();
            ticksUntilSweep = INTERVAL_TICKS;
        }
        // Self-continuation: put this instance back into the queue for the next tick.
        engine.submit(this);
    }

    // Every loaded chunk of every dimension: iron-mine buildings feed their stock.
    private void sweep() {
        OcEngineItem ore = (OcEngineItem) engine.registryOf(OcEngineApiItem.class)
                .get(OcTestContentFactory.IRON_ORE_ITEM_KEY);
        if (ore == null) {
            // No ore item registered: nothing this plugin can produce.
            return;
        }
        for (var dimension : engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    if (!building.getType().getNameKey()
                            .equals(OcTestContentFactory.IRON_MINE_BUILDING_KEY)) {
                        continue;
                    }
                    feed(building, ore);
                }
            }
        }
    }

    // The ore goes into the first inventory whose put actually raises the stored amount; a full
    // inventory swallows nothing (put clamps against the free space) and the sweep walks on to
    // the next one. All inventories full: the sweep yields nothing.
    private void feed(@NonNull OcEngineBuildingInstance building, @NonNull OcEngineItem ore) {
        for (OcEngineApiInventoryInstance stock : building.getInventories()) {
            if (!OcEngineInventoryAccess.put(stock, ore,
                    OcEngineAmounts.natural(ORE_PER_SWEEP)).isZero()) {
                return;
            }
        }
    }
}
