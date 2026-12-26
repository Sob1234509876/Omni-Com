package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

// After logistic: moves entities through portals. The portal validates the entity's tags against
// its white/black lists, pays the flow budget (max(1, rate) per entity) and re-buckets the entity
// into the destination's dimension and tile, loading the destination chunk on demand.
//
// send answers a verdict instead of staying silent: the queued task path (the PORTAL command)
// ignores it like it always did, the portal order (the ENTER_PORTAL command) turns it into the
// order's outcome.
public final class OcEnginePortalSystem implements OcEngineSimulationSystem {

    // Why a send did not happen, or that it did.
    public enum Verdict {
        // The entity left through the gate.
        SENT,
        // The gate has no destination: nothing to send to.
        NO_DESTINATION,
        // The gate's white/black lists refuse the entity's tags.
        TAG_REFUSED,
        // The flow budget is below the cost; it recharges, so this one is worth retrying.
        NO_FLOW,
        // The entity is out of the world or the gate is no longer placed.
        GONE
    }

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
    public void tick(@NonNull OcEngine engine) {
        for (OcEnginePortalTask task : List.copyOf(queue)) {
            send(task.getPortalInstance(), task.getEntityInstance());
        }
        queue.clear();
    }

    // Moves the entity through the placed portal when everything allows it.
    @NonNull
    public Verdict send(@NonNull OcEnginePortalInstance portal,
            @NonNull OcEngineEntityInstance entity) {
        // A mounted portal component carries no location (only placed gates do), so the world
        // membership is the entity's alone here.
        if (entity.getChunk() == null)
            return Verdict.GONE;
        OcEngineApiLocation destination = portal.getDestination();
        if (destination == null) {
            return Verdict.NO_DESTINATION;
        }
        if (!OcEngineLogisticSystem.tagsAllowed(entity, portal.getType().getEntityWhiteList(),
                portal.getType().getEntityBlackList())) {
            return Verdict.TAG_REFUSED;
        }
        // One entity through the portal costs the portal rate; a zero rate still costs one flow.
        OcGggIntegerNumber cost = OcEngineAmounts.natural(portal.getType().getRate());
        if (cost.isZero()) {
            cost = OcEngineAmounts.ONE;
        }
        if (OcEngineAmounts.lessThan(portal.getFlow(), cost)) {
            return Verdict.NO_FLOW;
        }
        portal.setFlow(OcEngineAmounts.subtractClamped(portal.getFlow(), cost));
        OcEngineDimension dimension = (OcEngineDimension) destination.getDimension();
        // The shared re-bucketing: unload from the origin chunk, place at the destination tile
        // centre in the destination dimension.
        OcEngineChunkAccess.place(entity, dimension,
                destination.getX() + 0.5d, destination.getY() + 0.5d);
        return Verdict.SENT;
    }
}
