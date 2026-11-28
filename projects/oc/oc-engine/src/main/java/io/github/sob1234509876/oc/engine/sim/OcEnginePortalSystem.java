package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Phase 700: moves entities through portals. The portal validates the entity's tags against its
 * white/black lists, pays the flow budget ({@code max(1, rate)} per entity) and re-buckets the
 * entity into the destination's dimension and tile, loading the destination chunk on demand. A
 * portal without a destination or without enough flow silently skips the task, which keeps the tick
 * deterministic instead of throwing mid phase.
 */
public final class OcEnginePortalSystem implements OcEngineSimulationSystem {

    @NonNull
    private final List<OcEnginePortalTask> queue = new ArrayList<>();

    public void submit(@NonNull OcEnginePortalTask task) {
        queue.add(task);
    }

    @Override
    public @NonNull String name() {
        return "portal";
    }

    @Override
    public int order() {
        return 700;
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        for (OcEnginePortalTask task : List.copyOf(queue)) {
            send(task);
        }
        queue.clear();
    }

    private void send(@NonNull OcEnginePortalTask task) {
        OcEngineEntityInstance entity = task.getEntityInstance();
        var portal = task.getPortalInstance();
        io.github.sob1234509876.oc.engine.api.OcEngineApiLocation destination = portal.getDestination();
        if (destination == null || entity.getChunk() == null) {
            return;
        }
        if (!OcEngineLogisticSystem.tagsAllowed(entity, portal.getType().getEntityWhiteList(),
                portal.getType().getEntityBlackList())) {
            return;
        }
        // One entity through the portal costs the portal rate; a zero rate still costs one flow.
        Natural cost = Natural.of(portal.getType().getRate());
        if (cost.isZero()) {
            cost = Natural.ONE;
        }
        if (OcEngineAmounts.lessThan(portal.getFlow(), cost)) {
            return;
        }
        portal.setFlow(OcEngineAmounts.subtractClamped(portal.getFlow(), cost));
        OcEngineChunk origin = entity.getChunk();
        origin.getEntities().remove(entity);
        entity.setChunk(null);
        OcEngineDimension dimension = (OcEngineDimension) destination.getDimension();
        OcEngineChunk target = dimension.loadChunk(
                Math.floorDiv(destination.getX(), OcEngineChunk.DEFAULT_WIDTH),
                Math.floorDiv(destination.getY(), OcEngineChunk.DEFAULT_HEIGHT));
        entity.setX(destination.getX() + 0.5d);
        entity.setY(destination.getY() + 0.5d);
        target.getEntities().add(entity);
        entity.setChunk(target);
    }
}
