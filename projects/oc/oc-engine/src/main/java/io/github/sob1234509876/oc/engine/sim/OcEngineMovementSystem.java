package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Phase 300: walks every entity whose current order is a move order (a plain
 * {@link OcEngineApiMoveOrder} or an {@link OcEngineApiAttackMoveOrder}) one tick along the route
 * the order carries — the route was planned lazily by the order progress system when the order
 * became current, so this system only follows it: it steers towards the next waypoint, adds one
 * work unit per finished segment to the queue progress, applies the acceleration and arrival
 * ramps, keeps the step out of impassable terrain by sliding along it, writes the 0..1 rotation
 * facing and re-buckets the entity when the step crosses a chunk border (the location write itself
 * re-buckets). Within the arrival radius of the final waypoint the order completes (the entity
 * snaps to the tile centre) and the queue goes idle for the order progress system to promote the
 * next one. An attack move order hands its tick over to combat whenever an enemy stands inside
 * weapon range; a plain move order never pauses (free fire stays decoupled). Ported from the old
 * {@code oc-rts-engine} {@code MovementSystem} and {@code SteeringSystem}.
 *
 * <p>All speeds are tiles per tick; one tick is the whole integration step, so no delta time rides
 * along. A move order always targets a tile centre; a destination in another dimension is skipped
 * (only portals carry entities across worlds).
 */
public final class OcEngineMovementSystem implements OcEngineSimulationSystem {

    /** A waypoint this close counts as consumed, so the entity never circles it. */
    private static final double WAYPOINT_RADIUS = 0.25d;

    /**
     * Standstill distance for the speed ramp: well inside the waypoint consumption radius, so the
     * ramp cannot zero the speed before the last-but-one waypoint is consumed (the order's arrival
     * radius is deliberately not used here — it is bigger than the consumption radius and would
     * deadlock the walk short of the final segment).
     */
    private static final double RAMP_STANDSTILL_RADIUS = 0.05d;

    /** Movement below this many tiles in a tick is not even worth writing back. */
    private static final double MOVEMENT_EPSILON = 1e-4d;

    /** Distance to the goal where braking starts, in tiles. */
    private static final double ARRIVAL_SLOWDOWN_DISTANCE = 1.5d;

    /** Per entity walk state: only the speed ramp lives here, the route rides on the order. */
    private static final class Walk {

        private final OcEngineEntityInstance entity;
        private double currentSpeed;

        private Walk(@NonNull OcEngineEntityInstance entity) {
            this.entity = entity;
        }
    }

    /** Insertion ordered, so the tick order of the walks is the entity encounter order. */
    @NonNull
    private final Map<String, Walk> walks = new LinkedHashMap<>();

    /**
     * Whether the entity currently walks a move order (its queue's current order is a move typed
     * one).
     */
    public boolean isMoving(@NonNull OcEngineEntityInstance entity) {
        return entity.getOrderQueue().getCurrent().get().orElse(null) instanceof OcEngineApiMoveOrder;
    }

    @Override
    public @NonNull String name() {
        return "movement";
    }

    @Override
    public int order() {
        return 300;
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        // Sweep: walks whose queue no longer executes a move order (completed elsewhere, timed
        // out, cancelled) lose their speed ramp state.
        for (Walk walk : List.copyOf(walks.values())) {
            if (!(walk.entity.getOrderQueue().getCurrent().get().orElse(null)
                    instanceof OcEngineApiMoveOrder)) {
                walks.remove(walk.entity.getId());
            }
        }
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineChunk chunk : loadedChunks(dimension)) {
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    OcEngineApiMoveOrder move = moveOrderOf(entity);
                    if (move == null) {
                        continue;
                    }
                    if (move instanceof OcEngineApiAttackMoveOrder
                            && engine.getCombatSystem().engagementTarget(entity, chunk) != null) {
                        // Combat owns this tick: an enemy stands inside weapon range, the path
                        // advance pauses until the engagement resolves.
                        continue;
                    }
                    tickWalk(engine, dimension, entity, move);
                }
            }
        }
    }

    private OcEngineApiMoveOrder moveOrderOf(@NonNull OcEngineEntityInstance entity) {
        return entity.getOrderQueue().getCurrent().get().orElse(null) instanceof OcEngineApiMoveOrder move
                ? move : null;
    }

    private void tickWalk(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineEntityInstance entity, @NonNull OcEngineApiMoveOrder move) {
        if (entity.getChunk() == null) {
            // Loaded into a carrier or otherwise out of the world: nothing to steer.
            return;
        }
        if (move.getDestination().getDimension() != dimension) {
            // Walking across dimensions is not a thing; only portals move entities between worlds.
            return;
        }
        List<OcEngineApiPreciseLocation> waypoints = move.getWaypoints();
        if (waypoints.isEmpty()) {
            // Not planned yet (the order becomes current before the progress system planned it),
            // or planning failed and the drop is pending: nothing to follow this tick.
            return;
        }
        OcEngineOrderQueue<OcEngineApiOrder> queue =
                OcEngineOrderQueue.engine(entity.getOrderQueue());
        Walk walk = walks.computeIfAbsent(entity.getId(), key -> new Walk(entity));
        double x = entity.getLocation().getX();
        double y = entity.getLocation().getY();
        while (waypoints.size() > 1
                && distance(x, y, waypoints.get(0).getX(), waypoints.get(0).getY())
                        <= WAYPOINT_RADIUS) {
            waypoints.remove(0);
            queue.addProgress(Natural.ONE);
        }
        double[] finalTarget = new double[]{waypoints.get(0).getX(), waypoints.get(0).getY()};
        double distance = distance(x, y, finalTarget);
        if (waypoints.size() == 1 && distance < move.getArrivalRadius()) {
            snap(entity, dimension, finalTarget[0], finalTarget[1]);
            queue.addProgress(Natural.ONE);
            queue.clearCurrent();
            walks.remove(entity.getId());
            return;
        }

        // Desired speed with the arrival ramp, then the acceleration/deceleration ramp on top.
        double maxSpeed = entity.getType().getMaxSpeed();
        double desired = Math.min(maxSpeed, distance / Math.max(1.0d, ARRIVAL_SLOWDOWN_DISTANCE)
                * maxSpeed);
        if (distance <= RAMP_STANDSTILL_RADIUS) {
            desired = 0d;
        }
        if (walk.currentSpeed < desired) {
            walk.currentSpeed = Math.min(desired,
                    walk.currentSpeed + entity.getType().getAccelerationSpeed());
        } else {
            walk.currentSpeed = Math.max(desired,
                    walk.currentSpeed - entity.getType().getDecelerationSpeed());
        }
        if (walk.currentSpeed <= MOVEMENT_EPSILON) {
            walk.currentSpeed = 0d;
        }

        double dx = finalTarget[0] - x;
        double dy = finalTarget[1] - y;
        if (dx * dx + dy * dy > 1e-12d) {
            entity.setRotation(rotationOf(dx, dy));
        }

        double stepLength = walk.currentSpeed;
        if (stepLength <= MOVEMENT_EPSILON) {
            return;
        }
        double stepX = dx / distance * stepLength;
        double stepY = dy / distance * stepLength;
        OcEnginePathFinder.OcEnginePassability passability = engine.passability(dimension);
        double[] resolved = resolveStep(passability, x, y, stepX, stepY);
        double travelled = distance(x, y, resolved[0], resolved[1]);
        if (travelled <= MOVEMENT_EPSILON) {
            // Wedged: report a standstill so the acceleration does not build momentum.
            walk.currentSpeed = 0d;
            return;
        }
        // The location write re-buckets the entity across chunk borders on its own.
        entity.setLocation(new OcEnginePreciseLocation(dimension, resolved[0], resolved[1]));
    }

    /**
     * Moves the entity by the step while respecting the terrain, sliding along an obstacle rather
     * than stopping dead at it. Ported from the old movement system's step resolution: the full step
     * first, then the two full-length axis slides, then nothing. Shared with the combat system's
     * chase march.
     */
    @NonNull
    static double[] resolveStep(@NonNull OcEnginePathFinder.OcEnginePassability passability,
            double fromX, double fromY, double stepX, double stepY) {
        double candidateX = fromX + stepX;
        double candidateY = fromY + stepY;
        if (passableCircle(passability, fromX, fromY, candidateX, candidateY)) {
            return new double[]{candidateX, candidateY};
        }
        double length = Math.sqrt(stepX * stepX + stepY * stepY);
        if (stepX != 0d) {
            double slideX = fromX + Math.signum(stepX) * length;
            if (passableCircle(passability, fromX, fromY, slideX, fromY)) {
                return new double[]{slideX, fromY};
            }
        }
        if (stepY != 0d) {
            double slideY = fromY + Math.signum(stepY) * length;
            if (passableCircle(passability, fromX, fromY, fromX, slideY)) {
                return new double[]{fromX, slideY};
            }
        }
        return new double[]{fromX, fromY};
    }

    /**
     * Centre rule against the terrain: the new centre tile must be passable. The old engine's body
     * circle against building footprints is not ported because the new API has no obstacle marking
     * on buildings; buildings are placed on tiles the movement treats like open ground.
     */
    private static boolean passableCircle(@NonNull OcEnginePathFinder.OcEnginePassability passability,
            double fromX, double fromY, double toX, double toY) {
        int fromTileX = (int) Math.floor(fromX);
        int fromTileY = (int) Math.floor(fromY);
        if (!passability.passable(fromTileX, fromTileY)) {
            // Escape hatch: standing on an impossible tile, any step off it is an improvement.
            return true;
        }
        return passability.passable((int) Math.floor(toX), (int) Math.floor(toY));
    }

    private static void snap(@NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineDimension dimension, double x, double y) {
        entity.setLocation(new OcEnginePreciseLocation(dimension, x, y));
    }

    @NonNull
    private List<OcEngineChunk> loadedChunks(@NonNull OcEngineDimension dimension) {
        List<OcEngineChunk> chunks = new ArrayList<>();
        for (io.github.sob1234509876.oc.engine.api.OcEngineApiChunk raw : dimension.getLoadedChunks()) {
            if (raw instanceof OcEngineChunk chunk) {
                chunks.add(chunk);
            }
        }
        return chunks;
    }

    private static double distance(double fromX, double fromY, @NonNull double[] to) {
        return distance(fromX, fromY, to[0], to[1]);
    }

    private static double distance(double fromX, double fromY, double toX, double toY) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** Angle to the target as a 0..1 turn fraction, matching the API's rotation convention. */
    static double rotationOf(double dx, double dy) {
        double radians = Math.atan2(dy, dx);
        double turns = radians / (2d * Math.PI);
        double normalized = turns - Math.floor(turns);
        return normalized == 1d ? 0d : normalized;
    }
}
