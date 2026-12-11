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
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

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
//   timeout or cancellation), or
// - the progress of the unchanged current order moved and the tick is a multiple of
//   OcServerPropertyComponent#getOrderProgressStrideTicks().
//
// The stride throttle exists because progress moves every tick — pushing every tick would flood
// the bus with near-identical frames; the stride trades smoothness for volume and is configurable
// for exactly that trade-off. Current-change frames always go out immediately.
//
// Frame shape (JSON, one map per frame, pushed to the host's dimension subscribers):
// {"event":"order-update","hostKind":"entity|factory|builder","hostId":n,
// "current":{...}|null,"progress":"12","fraction":0.42,"state":"queued|running|done|timeout"}.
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
@Service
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

        // The progress value at the last scan.
        @NonNull
        OcGggIntegerNumber progress = OcEngineAmounts.ZERO;

        // The started tick and timeout budget of current when it was current.
        long startedTick = -1L;
        long timeoutTicks;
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
                            entity.getOrderQueue(), seen);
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

    // The owner's factory and builder component queues.
    private void observeComponents(@NonNull OcEngine engine, @NonNull OcEngineEntityInstance owner,
            long dimensionId, @NonNull Set<@NonNull Object> seen) {
        for (OcEngineApiFactoryInstance factory : owner.getFactories()) {
            observe(engine, HostKind.FACTORY, apiId(factory.getId()), dimensionId,
                    factory.getOrderQueue(), seen);
        }
        for (OcEngineApiBuilderInstance builder : owner.getBuilders()) {
            observe(engine, HostKind.BUILDER, apiId(builder.getId()), dimensionId,
                    builder.getOrderQueue(), seen);
        }
    }

    // The owner's factory and builder component queues.
    private void observeComponents(@NonNull OcEngine engine, @NonNull OcEngineBuildingInstance owner,
            long dimensionId, @NonNull Set<@NonNull Object> seen) {
        for (OcEngineApiFactoryInstance factory : owner.getFactories()) {
            observe(engine, HostKind.FACTORY, apiId(factory.getId()), dimensionId,
                    factory.getOrderQueue(), seen);
        }
        for (OcEngineApiBuilderInstance builder : owner.getBuilders()) {
            observe(engine, HostKind.BUILDER, apiId(builder.getId()), dimensionId,
                    builder.getOrderQueue(), seen);
        }
    }

    // Diffs one queue against its snapshot and queues the frame when the executing order changed
    // or the throttled progress step fired.
    private void observe(@NonNull OcEngine engine, @NonNull HostKind kind, long hostId,
            long dimensionId, @NonNull OcEngineApiOrderQueue<OcEngineApiOrder> queue,
            @NonNull Set<@NonNull Object> seen) {
        seen.add(queue);

        long tick = engine.getTick() - 1L; // engine.tick() already advanced; this is the in-tick value
        var current = queue.getCurrent().get().orElse(null);
        var progress = progressOf(queue);
        var snapshot = snapshots.computeIfAbsent(queue, key -> new QueueSnapshot());

        boolean currentChanged = snapshot.current != current;
        boolean strideFired = tick > 0L
                && tick % Math.max(1L, ocServerPropertyComponent.getOrderProgressStrideTicks()) == 0L;
        // compareTo is the value compare; the wire renders progress as decimal strings either way.
        boolean progressChanged = snapshot.progress.compareTo(progress) != 0;

        if (!currentChanged && !(progressChanged && strideFired))
            return;

        String state;
        if (currentChanged && current == null) {
            // The queue just cleared: done on a normal completion, timeout when the budget of the
            // order we last saw had already run out (best-effort — see the class comment).
            state = snapshot.timeoutTicks > 0L && snapshot.startedTick >= 0L
                    && snapshot.startedTick + snapshot.timeoutTicks < tick
                    ? "timeout" : "done";
        } else if (current != null) {
            state = isComplete(current, progress) ? "done" : "running";
        } else {
            // Idle with pending work the next tick promotes; idle with nothing is plain done.
            state = queue.isEmpty() ? "done" : "queued";
        }

        var frame = new LinkedHashMap<String, Object>();
        frame.put("event", "order-update");
        frame.put("hostKind", kind.wire);
        frame.put("hostId", hostId);
        frame.put("current", current == null ? null : summarizeOrder(current));
        frame.put("progress", OcServerEngineService.decimal(progress));
        frame.put("fraction", queue.getProgressFraction());
        frame.put("state", state);
        frames.add(new OrderFrame(dimensionId, frame));

        snapshot.current = current;
        snapshot.progress = progress;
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
        out.put("current", current == null ? null : summarizeOrder(current));
        out.put("progress", OcServerEngineService.decimal(progress));
        out.put("fraction", queue.getProgressFraction());
        out.put("state", current == null
                ? (queue.isEmpty() ? "done" : "queued")
                : (isComplete(current, progress) ? "done" : "running"));

        var pending = new ArrayList<Map<@NonNull String, @NonNull Object>>();
        for (OcEngineApiOrder order : queue) {
            pending.add(summarizeOrder(order));
        }
        out.put("pending", pending);
        return out;
    }

    // The JSON-safe summary of one order: type, issuer and the payload fields the order type
    // carries. Deliberately a hand-built map — never hand the order object to Jackson (it would
    // recurse through destinations, targets, inventories and their whole engine graph).
    public static Map<@NonNull String, @NonNull Object> summarizeOrder(@NonNull OcEngineApiOrder order) {
        var out = new LinkedHashMap<String, Object>();
        out.put("type", typeName(order));
        out.put("issuer", order.getIssuer());
        out.put("timeout", order.getTimeoutTicks());
        out.put("totalWork", OcServerEngineService.decimal(order.getTotalWork()));

        if (order instanceof OcEngineApiMoveOrder move) {
            out.put("destinationX", move.getDestination().getX());
            out.put("destinationY", move.getDestination().getY());
        }
        if (order instanceof OcEngineApiAttackOrder attack) {
            out.put("targetId", apiId(attack.getTarget().getId()));
        }
        if (order instanceof OcEngineApiTrainOrder train) {
            // The frame field stays unitName (the trained unit type's name) — the order now carries
            // the recipe, and the unit rides the recipe.
            out.put("unitName", train.getRecipe().getUnit().getName());
            OcEngineApiLocation rally = train.getRally();
            if (rally != null) {
                out.put("rallyX", rally.getX());
                out.put("rallyY", rally.getY());
            }
        }
        if (order instanceof OcEngineApiProductionOrder production) {
            out.put("recipeName", production.getRecipe().getName());
            out.put("amount", OcServerEngineService.decimal(production.getAmount()));
        }
        if (order instanceof OcEngineApiBuildOrder build) {
            out.put("recipeName", build.getRecipe().getName());
            out.put("x", build.getLocation().getX());
            out.put("y", build.getLocation().getY());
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
            out.put("actionName", action.getAction().getName());
        }
        return out;
    }

    // The lowercase wire name of an order type.
    public static String typeName(@NonNull OcEngineApiOrder order) {
        if (order instanceof OcEngineApiAttackMoveOrder) return "attack-move";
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
