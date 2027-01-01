package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiLoadOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiActionOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiDebarkOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiUnloadOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineProductionOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineBoardOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.engine.order.OcEnginePortalOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineTrainOrder;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Between combat and logistic in the pipeline: the one system that drives every instance's order
// queues. Per tick and queue it
//
// - promotes the next pending order when the queue is idle — a move order is planned exactly here
//   (lazy planning: the A* route is written back onto the order, total work = segment count,
//   planned from the executor's current position, so a queued move that only starts after a
//   predecessor routes from the predecessor's endpoint);
// - enforces the timeout budget: an order whose startedTick + timeoutTicks fell behind the engine
//   tick is dropped and the next pending order takes over;
// - gates build orders on their ground: a freshly promoted build order whose footprint tiles
//   (the recipe output's width by height square) do not all carry one of the recipe output's
//   tilesCanBeOn tags (matched by name) is dropped before any input is paid and the next pending
//   order takes over;
// - advances the progress of the orders it owns — production and train by the factory batch
//   capacity, build by the builder speed, load/unload/action one unit per tick — and runs the
//   completion effects (outputs pushed, building placed, unit spawned plus rally move, goods
//   moved by the bus pack priority, action run). The board order marches its executor towards the
//   carrier owner with the movement step primitive the combat chase shares and completes on
//   entering contact range; the debark order pops the vehicle's passengers back into the world on
//   completion.
//
// Move, attack move and attack orders are deliberately not advanced here: the movement system
// (right before combat in the list) adds one unit per finished path segment and completes on
// arrival, the combat system adds one unit per marching tick and completes when the chase target
// dies.
//
// Goods handling is pinned by design: the bus flags of a pack only order the candidates, they
// never restrict them — loading picks from the host at the order's location preferring output bus
// packs, then plain packs, then the rest (first non-empty wins, list order breaks ties inside a
// priority class) into the carrier's first pack that still has room; unloading takes the
// carrier's first non-empty pack into the location host preferring input bus packs (first pack
// with free space wins).
public final class OcEngineOrderProgressSystem implements OcEngineSimulationSystem {

    // Tile offsets tried, in order, when a trained unit looks for a free tile next to the
    // factory.
    private static final int[][] SPAWN_OFFSETS = {
            {0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, 1}, {1, -1}, {-1, -1}};

    // A boarding executor this close to the carrier owner may board.
    private static final double BOARD_CONTACT_RADIUS = 0.75d;

    // A* finder per dimension; stateless, so one per system is fine.
    @NonNull
    private final Map<OcEngineDimension, OcEnginePathFinder> finders = new LinkedHashMap<>();

    @Override
    public @NonNull String name() {
        return "order-progress";
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineChunk chunk : loadedChunks(dimension)) {
                for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    tickComponentQueues(engine, building);
                }
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    tickMixedQueue(engine, entity);
                    tickComponentQueues(engine, entity);
                }
            }
        }
    }

    // The factory and builder queues hanging off one owner instance.
    private void tickComponentQueues(@NonNull OcEngine engine,
            @NonNull OcEngineBuildingInstance owner) {
        // A construction-site body's own queues stall until the site completes (its order is
        // elsewhere anyway — on the builder that started it).
        if (owner.isBuilding()) {
            return;
        }
        for (OcEngineApiFactoryInstance factory : owner.getFactories()) {
            tickFactoryQueue(engine, factory, owner);
        }
        for (OcEngineApiBuilderInstance builder : owner.getBuilders()) {
            tickBuilderQueue(engine, builder, owner);
        }
    }

    private void tickComponentQueues(@NonNull OcEngine engine,
            @NonNull OcEngineEntityInstance owner) {
        for (OcEngineApiFactoryInstance factory : owner.getFactories()) {
            tickFactoryQueue(engine, factory, owner);
        }
        for (OcEngineApiBuilderInstance builder : owner.getBuilders()) {
            tickBuilderQueue(engine, builder, owner);
        }
    }

    // Production and train orders share the factory queue and advance by the batch capacity.
    private void tickFactoryQueue(@NonNull OcEngine engine,
            @NonNull OcEngineApiFactoryInstance factory, @NonNull Object owner) {
        OcEngineOrderQueue<OcEngineApiOrder> queue =
                OcEngineOrderQueue.engine(factory.getOrderQueue());
        // A paused queue stalls entirely: no promotion, no timeout burn, no advance. The
        // factory's stride throttles the advance itself (production-rate content knob).
        if (queue.isPaused()) {
            return;
        }
        if (factory.getType().getTickStride() > 1
                && engine.getTick() % factory.getType().getTickStride() != 0) {
            return;
        }
        promote(engine, queue, owner);
        if (expire(engine, queue)) {
            promote(engine, queue, owner);
        }
        OcEngineApiOrder current = currentOf(queue);
        if (current instanceof OcEngineProductionOrder order) {
            advanceProduction(factory, order, queue);
        } else if (current instanceof OcEngineTrainOrder order) {
            advanceTrain(engine, factory, order, owner, queue);
        }
    }

    // FIFO queue of player-built gates awaiting a peer: the first completion stands unpaired,
    // the next completion pairs with it (destinations set both ways) and both leave the queue.
    // Oldest-first per the pairing requirement.
    @NonNull
    private final java.util.ArrayDeque<OcEnginePortalInstance> unpairedGates =
            new java.util.ArrayDeque<>();

    // Puts a gate back into the pairing queue — the restore path of a persisted gate whose
    // document carries no destination: it stood unpaired when the server stopped, so the next
    // completion pairs with it like it would have before. Idempotent.
    public void awaitPeer(@NonNull OcEnginePortalInstance gate) {
        if (!unpairedGates.contains(gate)) {
            unpairedGates.add(gate);
        }
    }

    // Build orders advance by the builder speed; completion places the building. A freshly
    // promoted order whose footprint forbids the recipe output is dropped before anything is
    // paid and the next pending order takes over.
    private void tickBuilderQueue(@NonNull OcEngine engine,
            @NonNull OcEngineApiBuilderInstance builder, @NonNull Object owner) {
        OcEngineOrderQueue<OcEngineApiOrder> queue =
                OcEngineOrderQueue.engine(builder.getOrderQueue());
        if (queue.isPaused()) {
            return;
        }
        promote(engine, queue, owner);
        if (expire(engine, queue)) {
            promote(engine, queue, owner);
        }
        if (dropBlockedBuild(engine, queue)) {
            promote(engine, queue, owner);
        }
        OcEngineApiOrder current = currentOf(queue);
        if (current instanceof OcEngineBuildOrder order) {
            advanceBuild(engine, builder, order, owner, queue);
        }
    }

    // The build order site gate, run every tick while the current order has not paid its
    // inputs yet (started is still false) — so the check lands on the promotion tick, before any
    // material is consumed, and a dropped order needs no refund semantics. One verdict covers
    // both refusals (siteBlockReason): ground the output cannot stand on, and a footprint that
    // overlaps a standing body. The server's BUILD translation asks the same question at command
    // time, so a player learns the refusal up front instead of watching an order vanish.
    private boolean dropBlockedBuild(@NonNull OcEngine engine,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        OcEngineApiOrder current = currentOf(queue);
        if (!(current instanceof OcEngineBuildOrder order) || order.isStarted()) {
            return false;
        }
        if (siteBlockReason(engine, order.getRecipe(), order.getLocation()) == null) {
            return false;
        }
        queue.clearCurrent();
        return true;
    }

    // Why a build recipe cannot be raised at the location, or null when the site is free. Two
    // rules over the recipe output's full footprint (width by height, anchored at the location):
    //
    // Ground — every tile must carry at least one tag of the output's tilesCanBeOn list, matched
    // by tag name; an empty list means any ground.
    //
    // Occupancy — every tile must be bare: any standing body there (a complete building or a
    // site body under construction — both occupy their whole footprint) makes the footprint
    // taken. This is the stacking guard: two build orders pointed at overlapping footprints must
    // never stack bodies, and a one tile building must not drop into a big one's off-anchor cells.
    //
    // Ground the world cannot resolve (the tile's chunk is not loaded) stays unrestricted, like
    // the other world lookups here.
    @Nullable
    public static String siteBlockReason(@NonNull OcEngine engine,
            @NonNull OcEngineApiBuildRecipe recipe, @NonNull OcEngineApiLocation location) {
        var output = recipe.getOutput();
        if (!(location.getDimension() instanceof OcEngineDimension dimension)) {
            return null;
        }
        var allowedTags = output.getTilesCanBeOn();
        List<String> allowedNames = new ArrayList<>();
        for (var tag : allowedTags) {
            allowedNames.add(tag.getNameKey());
        }
        for (long tileY = location.getY(); tileY < location.getY() + output.getHeight(); tileY++) {
            for (long tileX = location.getX(); tileX < location.getX() + output.getWidth(); tileX++) {
                long chunkX = Math.floorDiv(tileX, OcEngineChunk.DEFAULT_WIDTH);
                long chunkY = Math.floorDiv(tileY, OcEngineChunk.DEFAULT_HEIGHT);
                if (!dimension.isLoadedChunk(chunkX, chunkY)) {
                    continue;
                }
                var tile = dimension.loadChunk(chunkX, chunkY).getTileInstance(
                        Math.floorMod(tileX, OcEngineChunk.DEFAULT_WIDTH),
                        Math.floorMod(tileY, OcEngineChunk.DEFAULT_HEIGHT));
                if (tile.getBuilding().orElse(null) != null) {
                    return "the footprint overlaps a standing building at tile ("
                            + tileX + ", " + tileY + ")";
                }
                if (allowedNames.isEmpty()) {
                    continue;
                }
                boolean matches = false;
                for (var tag : tile.getType().getTags()) {
                    if (allowedNames.contains(tag.getNameKey())) {
                        matches = true;
                        break;
                    }
                }
                if (!matches) {
                    return "the ground at tile (" + tileX + ", " + tileY
                            + ") cannot take " + output.getNameKey();
                }
            }
        }
        return null;
    }

    // The entity's own mixed queue: promotion with lazy move planning, timeout, and the orders
    // The entity's own mixed queue: promotion with lazy move planning, timeout, and the orders
    // this system owns (load, unload, action). Production typed orders offered here by mistake
    // are left untouched — they belong on the factory and builder component queues.
    private void tickMixedQueue(@NonNull OcEngine engine, @NonNull OcEngineEntityInstance entity) {
        OcEngineOrderQueue<OcEngineApiOrder> queue =
                OcEngineOrderQueue.engine(entity.getOrderQueue());
        if (queue.isPaused()) {
            return;
        }
        promote(engine, queue, entity);
        if (expire(engine, queue)) {
            promote(engine, queue, entity);
        }
        OcEngineApiOrder current = currentOf(queue);
        if (current instanceof OcEngineApiLoadOrder order) {
            advanceUnitWork(engine, queue, () -> executeLoad(engine, order, entity));
        } else if (current instanceof OcEngineApiUnloadOrder order) {
            advanceUnitWork(engine, queue, () -> executeUnload(engine, order, entity));
        } else if (current instanceof OcEngineApiActionOrder order) {
            advanceUnitWork(engine, queue, order.getAction());
        } else if (current instanceof OcEngineBoardOrder order) {
            advanceBoard(engine, order, entity);
        } else if (current instanceof OcEnginePortalOrder order) {
            advancePortalOrder(engine, order, entity, queue);
        } else if (current instanceof OcEngineApiDebarkOrder order) {
            advanceUnitWork(engine, queue, () -> executeDebark(engine, order, entity));
        }
    }

    // One work unit per tick; on completion runs the effect and clears the queue.
    private void advanceUnitWork(@NonNull OcEngine engine,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue, @NonNull Runnable effect) {
        OcEngineApiOrder current = currentOf(queue);
        if (current == null) {
            return;
        }
        queue.addProgress(OcEngineAmounts.ONE);
        if (OcEngineAmounts.atLeast(progressOf(queue), current.getTotalWork())) {
            queue.clearCurrent();
            effect.run();
        }
    }

    // ---------------------------------------------------------------------
    // Promotion, timeout, lazy planning
    // ---------------------------------------------------------------------

    // Polls the next pending order into the idle queue and lazy plans move orders.
    private void promote(@NonNull OcEngine engine,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue, @NonNull Object owner) {
        if (currentOf(queue) != null || queue.isEmpty()) {
            return;
        }
        // The urgent order (an interrupting movement order) runs ahead of the pending head.
        OcEngineApiOrder next = queue.pollNext();
        if (next == null) {
            return;
        }
        queue.start(next, engine.getTick());
        if (next instanceof OcEngineMoveOrder move) {
            // Lazy planning happens exactly here: becoming current is the trigger, so a queued
            // move plans from wherever its predecessor left the executor.
            if (!(owner instanceof OcEngineEntityInstance entity) || !planRoute(engine, move, entity)) {
                // A move order on a building queue, or a goal walled in: the order fails.
                queue.clearCurrent();
            }
        }
    }

    // The timeout drop with its outcome stamped: the order leaves as "timeout" so the order
    // frames can tell it from a completion.
    private boolean expire(@NonNull OcEngine engine,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        if (!timedOut(engine, queue)) {
            return false;
        }
        if (currentOf(queue) instanceof OcEngineOrder order) {
            order.setOutcome("timeout");
        }
        queue.clearCurrent();
        return true;
    }

    // One tick of the portal order (the ENTER_PORTAL command). The walk half plans its route on
    // the first tick — A* from the executor's tile to the target ring tile, written onto an
    // order-owned move order like a chase route — and follows it through the movement system's
    // step primitive (terrain slide, collision resolution and stall budget included), one work
    // unit per tick the body moved. Inside the arrival radius the send half takes over and
    // retries every tick until the portal takes the entity. An executor standing in another
    // dimension than the gate skips the walk (there is no route across dimensions) and goes
    // straight to the send — the PORTAL command's own semantics.
    private void advancePortalOrder(@NonNull OcEngine engine,
            @NonNull OcEnginePortalOrder order, @NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        var portal = order.getPortal();
        var gateLocation = portal.getLocation();
        OcEngineChunk chunk = entity.getChunk();
        // A placed gate that left the world (demolition) strands the order; a mounted component
        // (no location of its own) is sent straight through, like the PORTAL command does.
        boolean gateGone = gateLocation != null && !OcEngineInstances.isPlaced(engine, portal);
        if (gateGone || chunk == null) {
            fail(queue, order);
            return;
        }
        OcEngineDimension dimension = OcEngineChunkAccess.dimensionOf(engine, chunk);
        OcEngineDimension gateDimension = gateLocation == null ? null
                : (OcEngineDimension) gateLocation.getDimension();
        if (gateDimension == dimension && !order.isArrived()) {
            var target = order.getTarget();
            if (target == null) {
                fail(queue, order);
                return;
            }
            int startX = (int) Math.floor(entity.getLocation().getX());
            int startY = (int) Math.floor(entity.getLocation().getY());
            int goalX = (int) target.getX();
            int goalY = (int) target.getY();
            var route = order.getRoute();
            if (route == null) {
                List<OcEngineApiPreciseLocation> waypoints = new ArrayList<>();
                if (startX != goalX || startY != goalY) {
                    Optional<List<long[]>> path = finder(engine, gateDimension)
                            .findPath(startX, startY, goalX, goalY);
                    if (path.isEmpty()) {
                        fail(queue, order);
                        return;
                    }
                    for (long[] tile : path.get()) {
                        waypoints.add(new OcEnginePreciseLocation(gateDimension,
                                tile[0] + 0.5d, tile[1] + 0.5d));
                    }
                }
                waypoints.add(new OcEnginePreciseLocation(gateDimension, goalX + 0.5d, goalY + 0.5d));
                route = new OcEngineMoveOrder(order.getIssuer(),
                        new OcEngineLocation(gateDimension, goalX, goalY));
                route.getWaypoints().addAll(waypoints);
                order.setRoute(route);
                order.setTotalWork(OcEngineAmounts.natural(waypoints.size()));
            }
            if (!OcEngineMovementSystem.routeExhausted(route, entity)) {
                var step = engine.getMovementSystem().stepChase(engine, gateDimension, entity, route);
                if (step == OcEngineMovementSystem.ChaseStep.WEDGED) {
                    // The walk outlived its stall budget: the gate cannot be reached.
                    fail(queue, order);
                    return;
                }
                if (step == OcEngineMovementSystem.ChaseStep.MOVED) {
                    queue.addProgress(OcEngineAmounts.ONE);
                }
                double dx = entity.getLocation().getX() - (goalX + 0.5d);
                double dy = entity.getLocation().getY() - (goalY + 0.5d);
                if (dx * dx + dy * dy > OcEnginePortalOrder.ARRIVAL_RADIUS
                        * OcEnginePortalOrder.ARRIVAL_RADIUS) {
                    return;
                }
            }
            order.setRoute(null);
            order.setArrived(true);
        }
        switch (engine.getPortalSystem().send(portal, entity)) {
            case SENT -> queue.clearCurrent();
            case NO_FLOW -> {
                // The budget recharges: wait for it, bounded.
                if (order.getWaitingSince() < 0L) {
                    order.setWaitingSince(engine.getTick());
                } else if (engine.getTick() - order.getWaitingSince()
                        >= OcEnginePortalOrder.FLOW_WAIT_TICKS) {
                    order.setOutcome("timeout");
                    queue.clearCurrent();
                }
            }
            default -> fail(queue, order);
        }
    }

    // Ends the order as "failed": the engine refused it or could not finish it.
    private static void fail(@NonNull OcEngineOrderQueue<OcEngineApiOrder> queue,
            @NonNull OcEngineOrder order) {
        order.setOutcome("failed");
        queue.clearCurrent();
    }

    // Whether the executing order outlived its timeout budget (0 disables the limit).
    private boolean timedOut(@NonNull OcEngine engine,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        OcEngineApiOrder current = currentOf(queue);
        if (current == null) {
            return false;
        }
        if (queue.getStartedTick() < 0L) {
            // The order was published without the sanctioned start() path; stamp it so the
            // budget counts from now instead of drifting on the idle marker.
            queue.markStarted(engine.getTick());
        }
        return current.getTimeoutTicks() > 0L
                && queue.getStartedTick() + current.getTimeoutTicks() < engine.getTick();
    }

    // Lazy route planning: A* from the entity's current tile to the destination tile, smoothed to
    // tile centre waypoints with the destination centre last; written back onto the order
    // together with the total work (= segment count). false when the goal is unreachable (or the
    // entity is out of the world) — the caller drops the order then.
    private boolean planRoute(@NonNull OcEngine engine, @NonNull OcEngineMoveOrder move,
            @NonNull OcEngineEntityInstance entity) {
        OcEngineChunk chunk = entity.getChunk();
        if (chunk == null) {
            return false;
        }
        OcEngineDimension dimension = OcEngineChunkAccess.dimensionOf(engine, chunk);
        if (move.getDestination().getDimension() != dimension) {
            return false;
        }
        int startX = (int) Math.floor(entity.getLocation().getX());
        int startY = (int) Math.floor(entity.getLocation().getY());
        int goalX = (int) move.getDestination().getX();
        int goalY = (int) move.getDestination().getY();
        OcEnginePathFinder finder = finders.computeIfAbsent(dimension,
                key -> new OcEnginePathFinder(engine.passability(key)));
        List<OcEngineApiPreciseLocation> waypoints = new ArrayList<>();
        if (startX != goalX || startY != goalY) {
            Optional<List<long[]>> path = finder.findPath(startX, startY, goalX, goalY);
            if (path.isEmpty()) {
                return false;
            }
            for (long[] tile : path.get()) {
                waypoints.add(new OcEnginePreciseLocation(dimension, tile[0] + 0.5d, tile[1] + 0.5d));
            }
        }
        waypoints.add(new OcEnginePreciseLocation(dimension, goalX + 0.5d, goalY + 0.5d));
        move.getWaypoints().clear();
        move.getWaypoints().addAll(waypoints);
        move.setTotalWork(OcEngineAmounts.natural(waypoints.size()));
        return true;
    }

    // Whether the ground between two tiles is walkable in a straight line (the path finder's
    // line of sight); the combat system asks this before it plans a chase route.
    public boolean hasLineOfSight(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            int fromX, int fromY, int toX, int toY) {
        return finder(engine, dimension).hasLineOfSight(fromX, fromY, toX, toY);
    }

    // A planned route between two tiles for a chase (the move orders plan through planRoute)
    // under the caller's expansion budget: the smoothed corner waypoints in walk order, empty
    // when the goal is unreachable within the budget.
    @NonNull
    public Optional<List<long[]>> findRoute(@NonNull OcEngine engine,
            @NonNull OcEngineDimension dimension, int startX, int startY, int goalX, int goalY,
            int maxExpansions) {
        // The finder is stateless, so a chase builds its own budgeted one instead of sharing
        // the move orders' full budget finder.
        return new OcEnginePathFinder(engine.passability(dimension), 1.0d, maxExpansions)
                .findPath(startX, startY, goalX, goalY);
    }

    private OcEnginePathFinder finder(@NonNull OcEngine engine,
            @NonNull OcEngineDimension dimension) {
        return finders.computeIfAbsent(dimension,
                key -> new OcEnginePathFinder(engine.passability(key)));
    }

    // One production step: capacity batchSize * speedMultiplier (at least one for degenerate
    // types), capped by the remaining amount and by what the inputs still cover; inputs are
    // consumed and outputs pushed per executed batch.
    private void advanceProduction(@NonNull OcEngineApiFactoryInstance factory,
            @NonNull OcEngineProductionOrder order,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        OcGggIntegerNumber capacity = OcEngineAmounts.natural(factory.getType().getBatchSize())
                .multiply(OcEngineAmounts.natural(factory.getType().getSpeedMultiplier()));
        if (capacity.isZero()) {
            capacity = OcEngineAmounts.ONE;
        }
        OcGggIntegerNumber remaining = OcEngineAmounts.subtractClamped(order.getAmount(),
                progressOf(queue));
        OcGggIntegerNumber affordable = batchesAffordable(order.getInput(),
                order.getRecipe().getInput());
        OcGggIntegerNumber batches = OcEngineAmounts.min(OcEngineAmounts.min(capacity, remaining),
                affordable);
        if (batches.isZero()) {
            return;
        }
        consumeInputs(order.getInput(), order.getRecipe().getInput(), batches);
        for (var stack : order.getRecipe().getOutput()) {
            OcEngineItemStack outputStack = (OcEngineItemStack) stack;
            OcEngineInventoryAccess.put(order.getOutput(), outputStack.getType(),
                    OcEngineAmounts.natural(outputStack.getAmount().get().orElseThrow())
                            .multiply(batches));
        }
        queue.addProgress(batches);
        if (OcEngineAmounts.atLeast(progressOf(queue), order.getAmount())) {
            queue.clearCurrent();
        }
    }

    // One training step: same capacity formula as production. The recipe inputs are paid once
    // from the factory owner's input pack when first affordable — the build flow's gate,
    // mirrored — so the training waits while the goods are missing and the unit spawns on
    // completion. An owner without any inventory has nothing to pay from, which leaves the
    // training ungated (degenerate types keep training for free).
    private void advanceTrain(@NonNull OcEngine engine,
            @NonNull OcEngineApiFactoryInstance factory, @NonNull OcEngineTrainOrder order,
            @NonNull Object owner, @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        OcEngineInventoryInstance input = ownerInputPack(owner);
        if (input != null && !order.isPaid()) {
            if (!coversInputs(input, order.getRecipe().getInput(), OcEngineAmounts.ONE)) {
                return;
            }
            consumeInputs(input, order.getRecipe().getInput(), OcEngineAmounts.ONE);
            order.setPaid(true);
        }
        OcGggIntegerNumber capacity = OcEngineAmounts.natural(factory.getType().getBatchSize())
                .multiply(OcEngineAmounts.natural(factory.getType().getSpeedMultiplier()));
        if (capacity.isZero()) {
            capacity = OcEngineAmounts.ONE;
        }
        queue.addProgress(capacity);
        if (OcEngineAmounts.atLeast(progressOf(queue), order.getTotalWork())) {
            queue.clearCurrent();
            spawnTrained(engine, order, owner);
        }
    }

    // The owner's input pack the training pays from: the first input bus inventory, else the
    // first inventory in list order; null when the owner has none.
    private OcEngineInventoryInstance ownerInputPack(@NonNull Object owner) {
        Iterable<OcEngineApiInventoryInstance> inventories =
                owner instanceof OcEngineEntityInstance entity ? entity.getInventories()
                        : owner instanceof OcEngineBuildingInstance building
                                ? building.getInventories() : null;
        if (inventories == null) {
            return null;
        }
        OcEngineInventoryInstance first = null;
        for (OcEngineApiInventoryInstance inventory : inventories) {
            if (inventory.getType().isInputBus()) {
                return (OcEngineInventoryInstance) inventory;
            }
            if (first == null) {
                first = (OcEngineInventoryInstance) inventory;
            }
        }
        return first;
    }

    // Spawns the trained unit next to the factory owner; the rally move goes to its queue.
    private void spawnTrained(@NonNull OcEngine engine, @NonNull OcEngineTrainOrder order,
            @NonNull Object owner) {
        OcEngineChunk ownerChunk = owner instanceof OcEngineEntityInstance entity
                ? entity.getChunk()
                : owner instanceof OcEngineBuildingInstance building ? building.getChunk() : null;
        OcEngineDimension dimension = ownerChunk != null
                ? OcEngineChunkAccess.dimensionOf(engine, ownerChunk)
                : engine.dimensions().get(0);
        long anchorX = owner instanceof OcEngineEntityInstance entity
                ? (long) Math.floor(entity.getLocation().getX())
                : owner instanceof OcEngineBuildingInstance building
                        ? building.getLocation().getX() : 0L;
        long anchorY = owner instanceof OcEngineEntityInstance entity
                ? (long) Math.floor(entity.getLocation().getY())
                : owner instanceof OcEngineBuildingInstance building
                        ? building.getLocation().getY() : 0L;
        var passability = engine.passability(dimension);
        long spawnX = anchorX;
        long spawnY = anchorY;
        for (int[] offset : SPAWN_OFFSETS) {
            long candidateX = anchorX + offset[0];
            long candidateY = anchorY + offset[1];
            if (passability.passable((int) candidateX, (int) candidateY)) {
                spawnX = candidateX;
                spawnY = candidateY;
                break;
            }
        }
        OcEngineEntityInstance trained = OcEngineInstances.spawn(engine,
                (OcEngineEntity) order.getRecipe().getUnit(), dimension, spawnX, spawnY);
        // Stamp the issuing player so the server can claim the unit on its first add frame —
        // trained units have no spawn task to register ownership for them.
        trained.setIssuedBy(order.getIssuer());
        if (order.getRally() != null) {
            trained.getOrderQueue().offer(new OcEngineMoveOrder(order.getIssuer(), order.getRally()));
        }
    }

    // One construction step: the recipe inputs are consumed once when first affordable, then the
    // builder speed accumulates; on completion the building lands on the anchor tile of its
    // owner's chunk.
    // Construction-site build flow. Start of work (tile gates passed, inputs paid) instantiates
    // the building body immediately as a translucent site (isBuilding): it occupies the
    // footprint (a second order pointed there drops at the occupancy gate), cannot be operated,
    // does not regenerate and only destruction removes it — destruction fails the order with
    // the materials sunk. Completion promotes the site body in place (isBuilding false:
    // regeneration and its production queues resume); nothing instantiates at completion.
    private void advanceBuild(@NonNull OcEngine engine,
            @NonNull OcEngineApiBuilderInstance builder, @NonNull OcEngineBuildOrder order,
            @NonNull Object owner, @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        OcEngineInventoryInstance input = order.getInput();
        var output = order.getRecipe().getOutput();
        if (!order.isStarted()) {
            // Authoritative site re-check at the moment of payment (the per-tick gate already
            // dropped most races; this one guards the same-tick window).
            if (siteBlockReason(engine, order.getRecipe(), order.getLocation()) != null) {
                queue.clearCurrent();
                return;
            }
            if (!coversInputs(input, order.getRecipe().getInput(), OcEngineAmounts.ONE)) {
                return;
            }
            consumeInputs(input, order.getRecipe().getInput(), OcEngineAmounts.ONE);
            order.setStarted(true);
            // Start of work: the site body stands right away — instantiate, mark translucent,
            // anchor and place (location first, then the footprint write, the build flow's order).
            // The site stands at the ORDER's location, in that tile's own chunk — never in the
            // builder's: the old code placed it through the builder's chunk, which wrapped the
            // anchor into that chunk's local grid whenever the site lay in another chunk and
            // silently overwrote whatever stood on the wrapped cell.
            OcEngineBuildingInstance site = OcEngineInstances.instantiate(engine,
                    order.getRecipe().getOutput());
            site.setBuilding(true);
            if (order.getLocation().getDimension() instanceof OcEngineDimension siteDimension) {
                site.setLocation(new OcEngineLocation(siteDimension,
                        order.getLocation().getX(), order.getLocation().getY()));
                siteDimension.loadChunk(Math.floorDiv(order.getLocation().getX(),
                                OcEngineChunk.DEFAULT_WIDTH),
                        Math.floorDiv(order.getLocation().getY(), OcEngineChunk.DEFAULT_HEIGHT))
                        .placeBuilding(site);
            }
            order.setBuilding(site);
        }

        // Ghost death: a site body no longer standing in the world (a tile swap unstood it, a
        // cancel demolished it) fails the order — the materials are sunk, the queue moves on.
        var site = order.getBuilding();
        if (site == null || site.getChunk() == null
                || !OcEngineChunkAccess.buildingsIn(site.getChunk()).contains(site)) {
            queue.clearCurrent();
            return;
        }

        // The builder faces the footprint centre while building, integrated at the builder
        // type's turning rate (no movement order competes during a build).
        if (owner instanceof OcEngineEntityInstance worker && worker.getChunk() != null) {
            double centerX = order.getLocation().getX() + output.getWidth() / 2.0;
            double centerY = order.getLocation().getY() + output.getHeight() / 2.0;
            double dxC = centerX - worker.getLocation().getX();
            double dyC = centerY - worker.getLocation().getY();
            if (dxC * dxC + dyC * dyC > 1e-12d) {
                worker.setRotation(OcEngineMovementSystem.rotateToward(worker.getRotation(),
                        OcEngineMovementSystem.rotationOf(dxC, dyC),
                        worker.getType().getRotationSpeed()));
            }
        }

        queue.addProgress(OcEngineAmounts.natural(builder.getType().getSpeed()));
        if (!OcEngineAmounts.atLeast(progressOf(queue), order.getTotalWork())) {
            return;
        }
        // Completion: portal-site builds replace the site body with their gate and pair FIFO
        // with the oldest unpaired player-built gate; ordinary builds promote the site body in
        // place (regeneration and its own queues resume). A gate is a portal instance, not a
        // building, anchored at the footprint's top-left tile like every portal — the site type
        // therefore carries the gate's own footprint, and the body is lifted BEFORE the spawn:
        // its tiles are impassable while it stands, and the portal site rule would refuse them.
        var portalType = order.getRecipe().getPortalType();
        var portalRecipe = order.getRecipe().isPortalSite() && portalType != null;
        var startChunk = site.getChunk();
        if (portalRecipe) {
            var gateDimension = startChunk != null
                    ? OcEngineChunkAccess.dimensionOf(engine, startChunk)
                    : (OcEngineDimension) order.getLocation().getDimension();
            if (startChunk != null) {
                startChunk.removeBuilding(site);
            }
            try {
                var gate = OcEngineInstances.spawnPortal(engine, gateDimension, portalType,
                        order.getLocation().getX(), order.getLocation().getY());
                // FIFO pairing: pair with the oldest unpaired player-built gate; the first
                // completion stands unpaired awaiting its peer. Each destination carries the
                // gate it points at in that gate's own dimension.
                // A queued gate that left the world in the meantime is no peer: skip it.
                OcEnginePortalInstance peer = unpairedGates.poll();
                while (peer != null && !OcEngineInstances.isPlaced(engine, peer)) {
                    peer = unpairedGates.poll();
                }
                if (peer != null) {
                    peer.setDestination(gate.getLocation());
                    gate.setDestination(peer.getLocation());
                } else {
                    unpairedGates.add(gate);
                }
            } catch (@NonNull RuntimeException e) {
                // The portal site check refused the tile despite the free buildable site: the
                // site body stands again, promoted, rather than eating the paid materials. The
                // engine module carries no logger — the promoted body is the visible trace,
                // fixable by the player with a fresh order.
                site.setBuilding(false);
                if (startChunk != null) {
                    startChunk.placeBuilding(site);
                }
            }
        } else {
            site.setBuilding(false);
        }
        queue.clearCurrent();
    }

    // Whether the inventory covers the listed input stacks batches times over.
    private boolean coversInputs(@NonNull OcEngineInventoryInstance inventory,
            @NonNull Iterable<OcEngineApiItemStack> inputs,
            @NonNull OcGggIntegerNumber batches) {
        for (var stack : inputs) {
            OcGggIntegerNumber needed = OcEngineAmounts.natural(
                    stack.getAmount().get().orElseThrow()).multiply(batches);
            if (!OcEngineInventoryAccess.hasAtLeast(inventory, stack.getType().getNameKey(), needed)) {
                return false;
            }
        }
        return true;
    }

    private void consumeInputs(@NonNull OcEngineInventoryInstance inventory,
            @NonNull Iterable<OcEngineApiItemStack> inputs,
            @NonNull OcGggIntegerNumber batches) {
        for (var stack : inputs) {
            OcGggIntegerNumber needed = OcEngineAmounts.natural(
                    stack.getAmount().get().orElseThrow()).multiply(batches);
            OcEngineInventoryAccess.take(inventory, stack.getType().getNameKey(), needed);
        }
    }

    // How many whole batches the inventory can still pay for, saturating when an input is free.
    @NonNull
    private OcGggIntegerNumber batchesAffordable(@NonNull OcEngineInventoryInstance inventory,
            @NonNull Iterable<OcEngineApiItemStack> inputs) {
        OcGggIntegerNumber affordable = OcEngineAmounts.BEYOND;
        for (var stack : inputs) {
            OcGggIntegerNumber perBatch = OcEngineAmounts.natural(
                    stack.getAmount().get().orElseThrow());
            if (perBatch.isZero()) {
                continue;
            }
            OcGggIntegerNumber available = OcEngineInventoryAccess.amountOf(inventory,
                    stack.getType().getNameKey());
            affordable = OcEngineAmounts.min(affordable, available.divide(perBatch));
        }
        return affordable;
    }

    // ---------------------------------------------------------------------
    // Goods loading and unloading (bus pack priority, pinned by design)
    // ---------------------------------------------------------------------

    // Load: take from the location host (output bus packs first) into the carrier's first pack
    // with room.
    private void executeLoad(@NonNull OcEngine engine, @NonNull OcEngineApiLoadOrder order,
            @NonNull OcEngineEntityInstance carrier) {
        OcEngineInventoryInstance source = resolveLocationPack(engine, order.getOutput(),
                order.getLocation(), true, false);
        OcEngineInventoryInstance target = firstPack(carrier.getInventories(), false);
        if (target == null) {
            target = (OcEngineInventoryInstance) order.getInput();
        }
        moveGoods(source, target);
    }

    // Unload: take the carrier's first non-empty pack into the location host (input bus packs
    // first).
    private void executeUnload(@NonNull OcEngine engine,
            @NonNull OcEngineApiUnloadOrder order, @NonNull OcEngineEntityInstance carrier) {
        OcEngineInventoryInstance source = firstPack(carrier.getInventories(), true);
        if (source == null) {
            source = (OcEngineInventoryInstance) order.getOutput();
        }
        OcEngineInventoryInstance target = resolveLocationPack(engine, order.getInput(),
                order.getLocation(), false, true);
        moveGoods(source, target);
    }

    // The pack of the host at the given location, candidates ordered by the bus priority (output
    // bus first for a load source, input bus first for an unload target); falls back to the
    // order's own anchor pack when no host stands at the location or none of the host's packs
    // satisfies the need.
    @NonNull
    private OcEngineInventoryInstance resolveLocationPack(@NonNull OcEngine engine,
            @NonNull OcEngineApiInventoryInstance fallback,
            @NonNull OcEngineApiLocation location, boolean outputBias, boolean needSpace) {
        Object host = hostAt(engine, location);
        OcEngineInventoryInstance picked = host instanceof OcEngineEntityInstance entity
                ? pickPack(entity.getInventories(), outputBias, needSpace)
                : host instanceof OcEngineBuildingInstance building
                        ? pickPack(building.getInventories(), outputBias, needSpace) : null;
        return picked != null ? picked : (OcEngineInventoryInstance) fallback;
    }

    // Walks the host's packs in the bus priority order — biased bus packs, then plain packs, then
    // the rest, list order inside each class — and returns the first pack that satisfies the need
    // (holding goods, or having free space); null when none does, so the caller falls back to the
    // order's anchor pack. The bus flags only order the candidates, they never restrict.
    private OcEngineInventoryInstance pickPack(
            @NonNull Iterable<OcEngineApiInventoryInstance> inventories, boolean outputBias,
            boolean needSpace) {
        List<OcEngineApiInventoryInstance> biased = new ArrayList<>();
        List<OcEngineApiInventoryInstance> plain = new ArrayList<>();
        List<OcEngineApiInventoryInstance> other = new ArrayList<>();
        for (OcEngineApiInventoryInstance inventory : inventories) {
            boolean bus = outputBias ? inventory.getType().isOutputBus()
                    : inventory.getType().isInputBus();
            boolean counterBus = outputBias ? inventory.getType().isInputBus()
                    : inventory.getType().isOutputBus();
            if (bus) {
                biased.add(inventory);
            } else if (counterBus) {
                other.add(inventory);
            } else {
                plain.add(inventory);
            }
        }
        List<OcEngineApiInventoryInstance> ordered = new ArrayList<>(biased);
        ordered.addAll(plain);
        ordered.addAll(other);
        for (OcEngineApiInventoryInstance inventory : ordered) {
            if (satisfies(inventory, needSpace)) {
                return (OcEngineInventoryInstance) inventory;
            }
        }
        return null;
    }

    // The carrier's own pack in plain list order: the first pack with goods when needGoods, the
    // first pack with free space otherwise.
    private OcEngineInventoryInstance firstPack(
            @NonNull Iterable<OcEngineApiInventoryInstance> inventories, boolean needGoods) {
        for (OcEngineApiInventoryInstance inventory : inventories) {
            if (satisfies(inventory, !needGoods)) {
                return (OcEngineInventoryInstance) inventory;
            }
        }
        return null;
    }

    private boolean satisfies(@NonNull OcEngineApiInventoryInstance inventory, boolean needSpace) {
        if (needSpace) {
            return !OcEngineInventoryAccess.freeSpace(inventory).isZero();
        }
        return !inventory.getItems().isEmpty();
    }

    // Moves whatever fits: stacks leave the source in list order and merge into the target,
    // capped by the target's free space — no amount field exists on the order, so the handover is
    // "as much as the receiving pack can take".
    private void moveGoods(@NonNull OcEngineInventoryInstance source,
            @NonNull OcEngineInventoryInstance target) {
        for (OcEngineApiItemStack stack : List.copyOf(source.getItems())) {
            OcGggIntegerNumber free = OcEngineInventoryAccess.freeSpace(target);
            if (free.isZero()) {
                return;
            }
            if (!(stack.getType() instanceof OcEngineItem item)) {
                // Foreign stack content cannot be merged by the engine's item access.
                continue;
            }
            OcGggIntegerNumber wanted = OcEngineAmounts.min(
                    OcEngineAmounts.natural(stack.getAmount().get().orElseThrow()), free);
            OcGggIntegerNumber moved = OcEngineInventoryAccess.put(target, item, wanted);
            if (moved.isZero()) {
                return;
            }
            OcEngineInventoryAccess.take(source, item.getNameKey(), moved);
        }
    }

    // The entity or building standing at the tile (building footprint first, then entity tile).
    private Object hostAt(@NonNull OcEngine engine, @NonNull OcEngineApiLocation location) {
        if (!(location.getDimension() instanceof OcEngineDimension dimension)) {
            return null;
        }
        long chunkX = Math.floorDiv(location.getX(), OcEngineChunk.DEFAULT_WIDTH);
        long chunkY = Math.floorDiv(location.getY(), OcEngineChunk.DEFAULT_HEIGHT);
        if (!dimension.isLoadedChunk(chunkX, chunkY)) {
            return null;
        }
        OcEngineChunk chunk = dimension.loadChunk(chunkX, chunkY);
        int tileX = Math.floorMod(location.getX(), OcEngineChunk.DEFAULT_WIDTH);
        int tileY = Math.floorMod(location.getY(), OcEngineChunk.DEFAULT_HEIGHT);
        var building = chunk.getTileInstance(tileX, tileY).getBuilding().orElse(null);
        if (building != null) {
            return building;
        }
        for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
            if ((long) Math.floor(entity.getLocation().getX()) == location.getX()
                    && (long) Math.floor(entity.getLocation().getY()) == location.getY()) {
                return entity;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------------
    // Boarding and debarking (entities into and out of carrier components)
    // ---------------------------------------------------------------------

    // Board march: the executor steps towards the carrier owner's live position with the movement
    // step primitive the combat chase shares (terrain slides included, one work unit per marching
    // tick). In contact range the carrier decides: capacity (usedSpace + the rider's crewSize <= maxSize)
    // and the entity tag filter must both pass — then the entity leaves the world and rides in
    // carrier.getEntities(); otherwise (full, filtered, or the owner gone from the world) the
    // order is dropped and the next pending one takes over. The timeout budget is the backstop
    // for a carrier that keeps moving away.
    private void advanceBoard(@NonNull OcEngine engine, @NonNull OcEngineBoardOrder order,
            @NonNull OcEngineEntityInstance entity) {
        OcEngineOrderQueue<OcEngineApiOrder> queue =
                OcEngineOrderQueue.engine(entity.getOrderQueue());
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) order.getCarrier();
        Object owner = carrier.getOwner();
        if (owner == entity) {
            // A unit cannot board its own carrier: it would leave the world inside itself, with
            // no chunk and no vehicle left to ever debark it. The command layer refuses this
            // up front; this is the engine backstop for any other order source.
            queue.clearCurrent();
            return;
        }
        double targetX;
        double targetY;
        OcEngineDimension dimension;
        if (owner instanceof OcEngineEntityInstance vehicle && vehicle.getChunk() != null) {
            targetX = vehicle.getLocation().getX();
            targetY = vehicle.getLocation().getY();
            dimension = OcEngineChunkAccess.dimensionOf(engine, vehicle.getChunk());
        } else if (owner instanceof OcEngineBuildingInstance building && building.getChunk() != null) {
            targetX = building.getLocation().getX() + building.getType().getWidth() / 2d;
            targetY = building.getLocation().getY() + building.getType().getHeight() / 2d;
            dimension = OcEngineChunkAccess.dimensionOf(engine, building.getChunk());
        } else {
            // The carrier owner left the world: nobody to board, the order is dropped.
            queue.clearCurrent();
            return;
        }
        if (entity.getChunk() == null
                || OcEngineChunkAccess.dimensionOf(engine, entity.getChunk()) != dimension) {
            // Boarding across dimensions is not a thing; the order waits for the budget to drop
            // it.
            return;
        }
        double fromX = entity.getLocation().getX();
        double fromY = entity.getLocation().getY();
        double dx = targetX - fromX;
        double dy = targetY - fromY;
        if (dx * dx + dy * dy > 1e-12d) {
            entity.setRotation(OcEngineMovementSystem.rotateToward(entity.getRotation(),
                    OcEngineMovementSystem.rotationOf(dx, dy),
                    entity.getType().getRotationSpeed()));
        }
        double distance = Math.sqrt(dx * dx + dy * dy);
        if (distance > BOARD_CONTACT_RADIUS) {
            double stepLength = entity.getType().getMaxSpeed();
            if (stepLength <= 0d) {
                return;
            }
            double[] resolved = OcEngineMovementSystem.resolveStep(engine.passability(dimension),
                    fromX, fromY, dx / distance * stepLength, dy / distance * stepLength);
            double travelled = Math.sqrt(Math.pow(resolved[0] - fromX, 2d)
                    + Math.pow(resolved[1] - fromY, 2d));
            if (travelled <= 1e-4d) {
                return;
            }
            entity.setLocation(new OcEnginePreciseLocation(dimension, resolved[0], resolved[1]));
            queue.addProgress(OcEngineAmounts.ONE);
            return;
        }
        // In contact range: the carrier's free space and the tag filter decide. A unit's hold
        // weight is its crewSize (tank 50, soldier 5, base truck 1000), not the collision size.
        OcGggIntegerNumber crewSize = OcEngineAmounts.natural(entity.getType().getCrewSize());
        OcGggIntegerNumber free = OcEngineAmounts.subtractClamped(
                OcEngineAmounts.natural(carrier.getType().getMaxSize()),
                OcEngineAmounts.natural(carrier.getUsedSpace()));
        boolean tagsOk = OcEngineLogisticSystem.tagsAllowed(entity,
                carrier.getType().getEntityWhiteList(), carrier.getType().getEntityBlackList());
        if (OcEngineAmounts.lessThan(free, crewSize) || !tagsOk) {
            // Full or filtered: the carrier refuses, the order is dropped (timeout behaves
            // alike).
            queue.clearCurrent();
            return;
        }
        // Leaving the world: out of the chunk's entity list (the spatial index rebuilds from the
        // lists every tick, so no index touch is needed), chunk back-reference cleared, then the
        // ride position — a location write with chunk null no longer re-buckets.
        OcEngineChunk chunk = entity.getChunk();
        chunk.getEntities().remove(entity);
        entity.setChunk(null);
        entity.setLocation(new OcEnginePreciseLocation(dimension, targetX, targetY));
        carrier.getEntities().add(entity);
        carrier.setUsedSpace(OcEngineAmounts.add(carrier.getUsedSpace(), crewSize));
        queue.clearCurrent();
    }

    // Debark sweep on completion: every passenger of the vehicle's carrier components takes the
    // first passable tile around the vehicle (the training spawn offset order), re-enters the
    // world through the shared re-bucketing helper and leaves the carrier list; the carrier's
    // used space shrinks accordingly. Simple one-pass scheme, deliberately: passengers with no
    // free neighbouring tile stay inside, and the order completes either way — a second debark
    // order picks up whatever remains.
    private void executeDebark(@NonNull OcEngine engine,
            @NonNull OcEngineApiDebarkOrder order, @NonNull OcEngineEntityInstance vehicle) {
        OcEngineChunk chunk = vehicle.getChunk();
        if (chunk == null) {
            // The vehicle itself is out of the world: nothing to pop onto.
            return;
        }
        OcEngineDimension dimension = OcEngineChunkAccess.dimensionOf(engine, chunk);
        var passability = engine.passability(dimension);
        long anchorX = (long) Math.floor(vehicle.getLocation().getX());
        long anchorY = (long) Math.floor(vehicle.getLocation().getY());
        for (OcEngineApiCarrierInstance raw : vehicle.getCarriers()) {
            OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) raw;
            for (io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance passenger
                    : List.copyOf(carrier.getEntities())) {
                long spotX = 0L;
                long spotY = 0L;
                boolean found = false;
                for (int[] offset : SPAWN_OFFSETS) {
                    long candidateX = anchorX + offset[0];
                    long candidateY = anchorY + offset[1];
                    if (passability.passable((int) candidateX, (int) candidateY)) {
                        spotX = candidateX;
                        spotY = candidateY;
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    continue;
                }
                OcEngineChunkAccess.place((OcEngineEntityInstance) passenger, dimension,
                        spotX + 0.5d, spotY + 0.5d);
                carrier.getEntities().remove(passenger);
                carrier.setUsedSpace(OcEngineAmounts.subtractClamped(
                        OcEngineAmounts.natural(carrier.getUsedSpace()),
                        OcEngineAmounts.natural(passenger.getType().getCrewSize())));
            }
        }
    }

    // ---------------------------------------------------------------------
    // Small helpers
    // ---------------------------------------------------------------------

    private OcEngineApiOrder currentOf(@NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        return queue.getCurrent().get().orElse(null);
    }

    @NonNull
    private OcGggIntegerNumber progressOf(@NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        return OcEngineAmounts.natural(queue.getProgress().get().orElse(OcEngineAmounts.ZERO));
    }

    @NonNull
    private List<OcEngineChunk> loadedChunks(@NonNull OcEngineDimension dimension) {
        List<OcEngineChunk> chunks = new ArrayList<>();
        for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
            if (raw instanceof OcEngineChunk chunk) {
                chunks.add(chunk);
            }
        }
        return chunks;
    }
}
