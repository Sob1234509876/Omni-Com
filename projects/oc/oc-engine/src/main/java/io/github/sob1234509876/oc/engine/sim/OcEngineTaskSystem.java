package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.task.OcEngineAbstractTask;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import lombok.NonNull;

/**
 * Phase 200: drains the task queue and routes. Only the internal mechanism tasks remain — transfer
 * tasks go to the logistic system and portal tasks to the portal system, which collect them and act
 * in their own later phases (logistic 600, portal 700) so a submitted task never runs ahead of
 * world state. Everything procedural on instances is an order queue concern now (the former move,
 * attack, build, produce, load and unload tasks retired with their systems); anything the engine
 * does not know falls back to the {@link Runnable} contract and runs directly on the engine thread.
 */
public final class OcEngineTaskSystem implements OcEngineSimulationSystem {

    @NonNull
    private final OcEngineLogisticSystem logistic;

    @NonNull
    private final OcEnginePortalSystem portal;

    public OcEngineTaskSystem(@NonNull OcEngineLogisticSystem logistic,
            @NonNull OcEnginePortalSystem portal) {
        this.logistic = logistic;
        this.portal = portal;
    }

    @Override
    public @NonNull String name() {
        return "tasks";
    }

    @Override
    public int order() {
        return 200;
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        OcEngineApiTask task;
        while ((task = engine.getTaskQueue().poll()) != null) {
            if (task instanceof OcEngineAbstractTask abstractTask && abstractTask.isCancelled()) {
                // Cancelled while queued: drop it silently, its system never sees it.
                continue;
            }
            route(task, engine);
        }
    }

    private void route(@NonNull OcEngineApiTask task, @NonNull OcEngine engine) {
        if (task instanceof OcEngineTransferTask transfer) {
            logistic.submit(transfer);
        } else if (task instanceof OcEnginePortalTask portalTask) {
            portal.submit(portalTask);
        } else if (task instanceof OcEngineAbstractTask) {
            // A known task family the engine has no routing for yet would silently do nothing, so
            // the abstract task's own contract (fail loudly) is the right answer here.
            task.run();
        } else {
            // Foreign task: the Runnable contract is the whole agreement.
            task.run();
        }
    }
}
