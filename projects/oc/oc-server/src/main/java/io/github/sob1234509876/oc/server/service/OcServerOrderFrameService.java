package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildOrder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiLoadOrder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiProductionOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiActionOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiTrainOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiUnloadOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.order.OcEngineOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.engine.order.OcEnginePortalOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

// The per tick order-queue diff scan behind the order-update websocket frames. After every engine
// tick it walks the loaded chunks' entities and buildings (their own queue plus one queue per
// factory and builder component), compares each queue against the previous tick's snapshot and
// queues a frame when
//
// - the executing order changed (a new order became current, or the queue cleared — completion,
//   timeout, cancellation or an engine-side drop), or
// - the progress of the unchanged current order moved and the tick is a multiple of
//   OcServerPropertyComponent#getOrderProgressStrideTicks().
//
// The stride throttle exists because progress moves every tick — pushing every tick would flood
// the bus with near-identical frames; the stride trades smoothness for volume and is configurable
// for exactly that trade-off. Current-change frames always go out immediately.
//
// A queue that cleared reports what became of the order it last saw executing: done on a normal
// completion, timeout when the budget had run out, and dropped when the order cannot have finished
// even in its final tick (the engine's tile gate, a vanished chase target or a wedged walk drop
// orders the scan never sees leave — a promote+drop pair inside one tick shows no current change
// between two scans). The dropped read is best-effort: it compares the last scan's progress record
// against the executor's per-tick work bound, so a completion whose final tick gained more than
// that bound still reads done.
//
// Frame shape (JSON, one map per frame, pushed to the host's dimension subscribers):
// {"event":"order-update","hostKind":"entity|factory|builder","hostId":n,
// "current":{...}|null,"progress":"12","fraction":0.42,"state":"queued|running|done|timeout|dropped",
// "pending":n}.
// The current payload is a hand-built map of JSON-safe fields (summarizeOrder) — the engine order
// objects are never handed to Jackson directly, they would drag the whole engine graph into the
// serializer.
//
// The timeout state is best-effort: the started tick is engine private (it lives only on the
// OcEngineOrderQueue implementation, read here through the engine face for the timeout
// bookkeeping), and the order progress system promotes the next pending order within the same tick
// it clears a timed-out one — so a timeout is recognisable only when the queue actually stays
// empty afterwards (startedTick + timeoutTicks behind the in-tick counter, compared against
// engine.getTick() - 1 because the scan runs right after engine.tick() advanced the counter).
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerOrderFrameService {

    // The kind of host a queue hangs off; decides the frame's hostKind field.
    public enum HostKind {
        ENTITY("entity"),
        FACTORY("factory"),
        BUILDER("builder");

        // The lowercase wire name.
        @NonNull
        public final String wire;

        HostKind(@NonNull String wire) {
            this.wire = wire;
        }
    }

    // One drained frame plus the dimension id the frame routes to.
    public record OrderFrame(long dimensionId, @NonNull Map<@NonNull String, @NonNull Object> frame) {
    }

    // The previous tick's observation of one queue.
    private static final class QueueSnapshot {

        // Identity of the order that was current at the last scan; null when idle.
        OcEngineApiOrder current;

        // The progress value at the last frame-emitting scan (the stride throttle's baseline).
        @NonNull
        OcGggIntegerNumber progress = OcEngineAmounts.ZERO;

        // The progress value at the last scan of any kind. The dropped diagnosis at a clear reads
        // this fresher record: the queue progress resets the moment the order leaves, so the
        // framed record can lag the true progress by a whole throttle stride.
        @NonNull
        OcGggIntegerNumber observedProgress = OcEngineAmounts.ZERO;

        // The started tick and timeout budget of current when it was current.
        long startedTick = -1L;
        long timeoutTicks;

        // The queue's pause flag at the previous scan: a pause or resume changes no order and no
        // progress, so without this read the button press would push no frame at all and the
        // client would learn the new state only when something else in the queue moved.
        boolean paused;
    }

    @NonNull
    private OcServerPropertyComponent ocServerPropertyComponent;

    // Frames waiting for the scheduler thread's push pass.
    @NonNull
    private ConcurrentLinkedQueue<@NonNull OrderFrame> frames = new ConcurrentLinkedQueue<>();

    // Queue identity to the previous scan's observation; swept when the queue leaves the world.
    @NonNull
    private final Map<@NonNull OcEngineApiOrderQueue<?>, @NonNull QueueSnapshot> snapshots =
            new IdentityHashMap<>();

    // One push-scan pass; scheduler thread only (called right after the dirty tracker scan). The
    // dimension id is the dimension's ordinal in the engine's flat list, same convention as the
    // dirty tracker.
    public void afterTick(@NonNull OcEngine engine) {
        var seen = Collections.newSetFromMap(new IdentityHashMap<>());

        long dimensionId = 0;
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    observe(engine, HostKind.ENTITY, apiId(entity.getId()), dimensionId,
                            entity.getOrderQueue(), OcEngineAmounts.ONE, seen);
                    observeComponents(engine, entity, dimensionId, seen);
                }
                for (var building : dedupedBuildings(chunk)) {
                    observeComponents(engine, building, dimensionId, seen);
                }
            }
            dimensionId++;
        }

        // Sweep the snapshots of queues that left the loaded world this tick.
        snapshots.keySet().retainAll(seen);
    }

    // The owner's factory and builder component queues. An entity's builder frame is hosted
    // by the ENTITY: its hostId is the owner entity's api id, the unit the client draws the
    // build line from (several arms on one body share the host — the per-queue diff still
    // emits one frame per arm).
    private void observeComponents(@NonNull OcEngine engine, @NonNull OcEngineEntityInstance owner,
            long dimensionId, @NonNull Set<@NonNull Object> seen) {
        for (OcEngineApiFactoryInstance factory : owner.getFactories()) {
            observe(engine, HostKind.FACTORY, apiId(factory.getId()), dimensionId,
                    factory.getOrderQueue(), factoryGainPerTick(factory), seen);
        }
        for (OcEngineApiBuilderInstance builder : owner.getBuilders()) {
            observe(engine, HostKind.BUILDER, apiId(owner.getId()), dimensionId,
                    builder.getOrderQueue(), builderGainPerTick(builder), seen);
        }
    }

    // The owner's factory and builder component queues.
    private void observeComponents(@NonNull OcEngine engine, @NonNull OcEngineBuildingInstance owner,
            long dimensionId, @NonNull Set<@NonNull Object> seen) {
        for (OcEngineApiFactoryInstance factory : owner.getFactories()) {
            observe(engine, HostKind.FACTORY, apiId(factory.getId()), dimensionId,
                    factory.getOrderQueue(), factoryGainPerTick(factory), seen);
        }
        for (OcEngineApiBuilderInstance builder : owner.getBuilders()) {
            observe(engine, HostKind.BUILDER, apiId(builder.getId()), dimensionId,
                    builder.getOrderQueue(), builderGainPerTick(builder), seen);
        }
    }

    // Diffs one queue against its snapshot and queues the frame when the executing order changed
    // or the throttled progress step fired. gainPerTick is the executor's per-tick work bound (the
    // order progress system's advancement rate for this queue): the dropped diagnosis at a clear
    // compares the cleared order's remaining work against it.
    private void observe(@NonNull OcEngine engine, @NonNull HostKind kind, long hostId,
            long dimensionId, @NonNull OcEngineApiOrderQueue<OcEngineApiOrder> queue,
            @NonNull OcGggIntegerNumber gainPerTick, @NonNull Set<@NonNull Object> seen) {
        seen.add(queue);

        long tick = engine.getTick() - 1L; // engine.tick() already advanced; this is the in-tick value
        var current = queue.getCurrent().get().orElse(null);
        var progress = progressOf(queue);
        var snapshot = snapshots.computeIfAbsent(queue, key -> new QueueSnapshot());
        // The order the previous scan saw executing, and the orders the engine reports as ended
        // since (OcEngineOrderQueue#drainEnded): a same-tick promote-and-drop, a pulled pending
        // order or an interrupted one never shows as a current change, so their outcome rides
        // its own frame below.
        var previousCurrent = snapshot.current;
        var ended = OcEngineOrderQueue.engine(queue).drainEnded();

        boolean currentChanged = previousCurrent != current;
        boolean pauseChanged = snapshot.paused != queue.isPaused();
        snapshot.paused = queue.isPaused();
        boolean strideFired = tick > 0L
                && tick % Math.max(1L, ocServerPropertyComponent.getOrderProgressStrideTicks()) == 0L;
        // compareTo is the value compare; the wire renders progress as decimal strings either way.
        boolean progressChanged = snapshot.progress.compareTo(progress) != 0;

        // The scan record must refresh on every scan, frame or no frame: the dropped diagnosis at
        // a clear reads the previous scan's value, so a throttled stretch must not leave it stale.
        var observedProgress = snapshot.observedProgress;
        snapshot.observedProgress = progress;

        if (currentChanged || pauseChanged || (progressChanged && strideFired)) {
            String state;
            if (currentChanged && current == null) {
                // The queue just cleared: the engine's own word first ("interrupted", "failed",
                // "timeout" — stamped on the order where it ended), then the best-effort reads:
                // timeout when the budget of the order we last saw had already run out, dropped
                // when that order cannot have finished even in its final tick, done otherwise.
                var outcome = outcomeOf(previousCurrent);
                if (outcome != null) {
                    state = outcome;
                } else if (snapshot.timeoutTicks > 0L && snapshot.startedTick >= 0L
                        && snapshot.startedTick + snapshot.timeoutTicks < tick) {
                    state = "timeout";
                } else if (movementOwned(previousCurrent)) {
                // The movement and combat systems own these orders' progress: a march consumes
                // waypoints at the walker's speed and its arrival tick both finishes the last
                // stretch and clears the queue, so the remaining-work bound (one progress unit)
                // cannot read them — every arrival would misread as dropped, which the owner
                // reported on every move. Their genuine failures are same-tick promotion drops
                // the scan never sees; the stall-budget kill stays silent, as it always was.
                state = "done";
                } else {
                    // The queue progress resets the moment the order leaves, so the previous scan's
                    // record is the freshest observation of it. Since then the executor gained at
                    // most one tick's worth of work; remaining work beyond that marks an order the
                    // engine dropped — the promote+drop pair inside one tick never shows as a current
                    // change between two scans, so this read is the only feedback the client gets.
                    var remaining = OcEngineAmounts.subtractClamped(
                            previousCurrent.getTotalWork(), observedProgress);
                    state = remaining.compareTo(gainPerTick) > 0 ? "dropped" : "done";
                }
            } else if (current != null) {
                state = isComplete(current, progress) ? "done" : "running";
            } else {
                // Idle with pending work the next tick promotes; idle with nothing is plain done.
                state = queue.isEmpty() ? "done" : "queued";
            }

            frames.add(new OrderFrame(dimensionId,
                    frameOf(kind, hostId, state, current, progress, queue)));
            snapshot.progress = progress;
        }

        // The orders that ended without the scan seeing them leave: one frame each, carrying the
        // ended order as the current payload and its outcome as the state. The order whose
        // current-to-idle transition the frame above just reported is not repeated.
        for (var order : ended) {
            var outcome = outcomeOf(order);
            if (outcome == null || (order == previousCurrent && currentChanged && current == null))
                continue;
            frames.add(new OrderFrame(dimensionId,
                    frameOf(kind, hostId, outcome, order, progress, queue)));
        }

        snapshot.current = current;
        if (current != null) {
            // The started tick is engine private; read it through the engine face for the timeout
            // bookkeeping only. Every engine queue is an OcEngineOrderQueue, so this never trips.
            snapshot.startedTick = OcEngineOrderQueue.engine(queue).getStartedTick();
            snapshot.timeoutTicks = current.getTimeoutTicks();
        } else {
            snapshot.startedTick = -1L;
            snapshot.timeoutTicks = 0L;
        }
    }

    // One order-update frame: host, the order the state is about (null = the queue is idle),
    // the queue's progress of the moment and the pending count ("+N queued" on the client).
    @NonNull
    private Map<@NonNull String, @NonNull Object> frameOf(@NonNull HostKind kind, long hostId,
            @NonNull String state, @Nullable OcEngineApiOrder about,
            @NonNull OcGggIntegerNumber progress,
            @NonNull OcEngineApiOrderQueue<OcEngineApiOrder> queue) {
        var frame = new LinkedHashMap<String, Object>();
        frame.put("event", "order-update");
        frame.put("hostKind", kind.wire);
        frame.put("hostId", hostId);
        // Queue level pause flag, same reason as in snapshot(): the pause must reach the client
        // while nothing is running too.
        frame.put("paused", queue.isPaused());
        frame.put("current", (about == null ? null : summarizeOrder(about, queue.isPaused())));
        frame.put("progress", OcServerEngineService.decimal(progress));
        frame.put("fraction", queue.getProgressFraction());
        frame.put("state", state);
        frame.put("pending", queue.size());
        return frame;
    }

    // The engine's own record of how an order ended, or null for a completion / a foreign order.
    @Nullable
    private static String outcomeOf(@Nullable OcEngineApiOrder order) {
        return order instanceof OcEngineOrder engineOrder ? engineOrder.getOutcome() : null;
    }

    // Whether the cleared order belongs to the movement/combat family whose progress the
    // movement and combat systems own at the walker's pace: the remaining-work bound cannot
    // read them (see the clear branch in observe).
    private static boolean movementOwned(@NonNull OcEngineApiOrder order) {
        return order instanceof OcEngineApiMoveOrder
                || order instanceof OcEngineApiAttackMoveOrder
                || order instanceof OcEngineApiAttackOrder
                || order instanceof OcEnginePortalOrder;
    }

    // The per-tick work bound of a factory queue's executor: batch size times speed multiplier,
    // floored at one exactly like the order progress system's capacity floor.
    @NonNull
    private static OcGggIntegerNumber factoryGainPerTick(@NonNull OcEngineApiFactoryInstance factory) {
        var capacity = OcEngineAmounts.natural(factory.getType().getBatchSize())
                .multiply(OcEngineAmounts.natural(factory.getType().getSpeedMultiplier()));
        return capacity.isZero() ? OcEngineAmounts.ONE : capacity;
    }

    // The per-tick work bound of a builder queue's executor: the builder speed, floored at one
    // (a zero speed never advances an order, so the floor only keeps the comparison honest).
    @NonNull
    private static OcGggIntegerNumber builderGainPerTick(@NonNull OcEngineApiBuilderInstance builder) {
        var speed = OcEngineAmounts.natural(builder.getType().getSpeed());
        return speed.isZero() ? OcEngineAmounts.ONE : speed;
    }

    // ------------------------------------------------------------------
    // Drain and snapshot
    // ------------------------------------------------------------------

    // Takes every queued frame; called by the scheduler thread's push pass.
    @NonNull
    public List<@NonNull OrderFrame> drainFrames() {
        var out = new ArrayList<@NonNull OrderFrame>();
        OrderFrame frame;
        while ((frame = frames.poll()) != null) {
            out.add(frame);
        }
        return out;
    }

    // The queue snapshot for the GET /private/oc/orders endpoint: current summary, progress,
    // fraction, state and the pending list summaries. No diff state — a straight read of the live
    // queue.
    @NonNull
    public Map<@NonNull String, @NonNull Object> snapshot(@NonNull OcEngineApiOrderQueue<OcEngineApiOrder> queue) {
        var current = queue.getCurrent().get().orElse(null);
        var progress = progressOf(queue);

        var out = new LinkedHashMap<String, Object>();
        // The pause is the queue's, so it rides the queue: a snapshot only marked it on a
        // running current order, which left an empty or still-queued paused queue reading as
        // not paused (the client's pause button never flipped) and every pending order
        // hardcoded to false while it was in fact frozen.
        out.put("paused", queue.isPaused());
        out.put("current", (current == null ? null : summarizeOrder(current, queue.isPaused())));
        out.put("progress", OcServerEngineService.decimal(progress));
        out.put("fraction", queue.getProgressFraction());
        out.put("state", current == null
                ? (queue.isEmpty() ? "done" : "queued")
                : (isComplete(current, progress) ? "done" : "running"));

        var pending = new ArrayList<Map<@NonNull String, @NonNull Object>>();
        for (OcEngineApiOrder order : queue) {
            pending.add(summarizeOrder(order, queue.isPaused()));
        }
        out.put("pending", pending);
        return out;
    }

    // The JSON-safe summary of one order: type, issuer and the payload fields the order type
    // carries, plus the owning queue's paused state (the client's pause/resume button reads
    // it). Deliberately a hand-built map — never hand the order object to Jackson (it would
    // recurse through destinations, targets, inventories and their whole engine graph).
    public static Map<@NonNull String, @NonNull Object> summarizeOrder(@NonNull OcEngineApiOrder order) {
        return summarizeOrder(order, false);
    }

    public static Map<@NonNull String, @NonNull Object> summarizeOrder(@NonNull OcEngineApiOrder order,
            boolean paused) {
        var out = new LinkedHashMap<String, Object>();
        out.put("type", typeName(order));
        out.put("paused", paused);
        out.put("issuer", order.getIssuer());
        out.put("timeout", order.getTimeoutTicks());
        out.put("totalWork", OcServerEngineService.decimal(order.getTotalWork()));

        if (order instanceof OcEngineApiMoveOrder move) {
            out.put("destinationX", move.getDestination().getX());
            out.put("destinationY", move.getDestination().getY());
        }
        if (order instanceof OcEnginePortalOrder enter) {
            // The gate (component api id) and the ring tile the executor walks to first; the
            // tile slots are null when the gate is sealed in (the order fails on its first tick).
            out.put("portalId", apiId(enter.getPortal().getId()));
            out.put("targetX", enter.getTarget() == null ? null : enter.getTarget().getX());
            out.put("targetY", enter.getTarget() == null ? null : enter.getTarget().getY());
        }
        if (order instanceof OcEngineApiAttackOrder attack) {
            out.put("targetId", apiId(attack.getTarget().getId()));
        }
        if (order instanceof OcEngineApiTrainOrder train) {
            // The frame field stays unitName (the trained unit type's name) — the order now carries
            // the recipe, and the unit rides the recipe.
            out.put("unitName", train.getRecipe().getUnit().getNameKey());
            OcEngineApiLocation rally = train.getRally();
            if (rally != null) {
                out.put("rallyX", rally.getX());
                out.put("rallyY", rally.getY());
            }
        }
        if (order instanceof OcEngineApiProductionOrder production) {
            out.put("recipeName", production.getRecipe().getNameKey());
            out.put("amount", OcServerEngineService.decimal(production.getAmount()));
        }
        if (order instanceof OcEngineApiBuildOrder build) {
            out.put("recipeName", build.getRecipe().getNameKey());
            out.put("x", build.getLocation().getX());
            out.put("y", build.getLocation().getY());
            // The footprint centre (anchor + width/height halves): the endpoint the client's
            // construction beam draws to — a plain anchor would aim at the top-left tile.
            var output = build.getRecipe().getOutput();
            out.put("destinationX", build.getLocation().getX() + output.getWidth() / 2.0);
            out.put("destinationY", build.getLocation().getY() + output.getHeight() / 2.0);
        }
        if (order instanceof OcEngineApiLoadOrder load) {
            out.put("x", load.getLocation().getX());
            out.put("y", load.getLocation().getY());
        }
        if (order instanceof OcEngineApiUnloadOrder unload) {
            out.put("x", unload.getLocation().getX());
            out.put("y", unload.getLocation().getY());
        }
        if (order instanceof OcEngineApiActionOrder action) {
            out.put("actionName", action.getAction().getNameKey());
        }
        return out;
    }

    // The lowercase wire name of an order type.
    public static String typeName(@NonNull OcEngineApiOrder order) {
        if (order instanceof OcEngineApiAttackMoveOrder) return "attack-move";
        if (order instanceof OcEnginePortalOrder) return "enter-portal";
        if (order instanceof OcEngineApiMoveOrder) return "move";
        if (order instanceof OcEngineApiAttackOrder) return "attack";
        if (order instanceof OcEngineApiTrainOrder) return "train";
        if (order instanceof OcEngineApiProductionOrder) return "produce";
        if (order instanceof OcEngineApiBuildOrder) return "build";
        if (order instanceof OcEngineApiLoadOrder) return "load";
        if (order instanceof OcEngineApiUnloadOrder) return "unload";
        if (order instanceof OcEngineApiActionOrder) return "action";
        return order.getClass().getSimpleName();
    }

    // ------------------------------------------------------------------
    // Small helpers
    // ------------------------------------------------------------------

    // Complete when the order carries a positive exact total and the progress reached it. A
    // beyond-scale total (no exact twin) is engine-side only — the server's orders always mint
    // exact totals — so the null branch is a hard "not complete" without pretending a value.
    private static boolean isComplete(@NonNull OcEngineApiOrder order, @NonNull OcGggIntegerNumber progress) {
        var total = order.getTotalWork().asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .orElse(null);
        return total != null && total.signum() > 0 && progress.compareTo(order.getTotalWork()) >= 0;
    }

    @NonNull
    private static OcGggIntegerNumber progressOf(@NonNull OcEngineApiOrderQueue<OcEngineApiOrder> queue) {
        return queue.getProgress().get().orElse(OcEngineAmounts.ZERO);
    }

    // The chunk's buildings once each: buildingsIn repeats footprint tiles.
    private static List<@NonNull OcEngineBuildingInstance> dedupedBuildings(@NonNull OcEngineChunk chunk) {
        var seen = Collections.newSetFromMap(new IdentityHashMap<>());
        var out = new ArrayList<@NonNull OcEngineBuildingInstance>();
        for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
            if (seen.add(building))
                out.add(building);
        }
        return out;
    }

    // Engine instance id "i<n>" to the api numeric id (same translation as the engine service).
    private static long apiId(@NonNull String engineId) {
        return Long.parseLong(engineId.substring(1));
    }

}
