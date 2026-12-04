package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.task.OcEngineMoveTask;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Phase 300: moves every entity whose {@code movementTarget} is set one tick — arms from move tasks
 * (the task is a state trigger that writes the entity's target), plans a route when it has none,
 * steers towards the current waypoint, applies the acceleration and arrival ramps, keeps the step out
 * of impassable terrain by sliding along it, writes the 0..1 rotation facing and re-buckets the
 * entity when the step crosses a chunk border (the location write itself re-buckets). Arrival
 * clears the movement target, so the entity's state tells whether it is walking. Ported from the
 * old {@code oc-rts-engine} {@code MovementSystem} and {@code SteeringSystem}.
 *
 * <p>All speeds are tiles per tick; one tick is the whole integration step, so no delta time rides
 * along. A walk order always targets a tile centre; a target in another dimension is skipped (only
 * portals carry entities across worlds).
 */
public final class OcEngineMovementSystem implements OcEngineSimulationSystem {

    /** A waypoint this close counts as consumed, so the entity never circles it. */
    private static final double WAYPOINT_RADIUS = 0.25d;

    /** Below this distance to the final target the entity is considered arrived. */
    private static final double ARRIVAL_RADIUS = 0.05d;

    /** Movement below this many tiles in a tick is not even worth writing back. */
    private static final double MOVEMENT_EPSILON = 1e-4d;

    /** Distance to the goal where braking starts, in tiles. */
    private static final double ARRIVAL_SLOWDOWN_DISTANCE = 1.5d;

    /** Per entity walk state; keyed by entity id for deterministic iteration. */
    private static final class Goal {

        private final OcEngineEntityInstance entity;
        private OcEngineApiLocation target;
        private boolean computedWaypoints;
        private List<double[]> waypoints;
        private double currentSpeed;

        private Goal(@NonNull OcEngineEntityInstance entity) {
            this.entity = entity;
        }
    }

    /** Insertion ordered, so the tick order of the goals is the entity encounter order. */
    @NonNull
    private final Map<String, Goal> goals = new LinkedHashMap<>();

    /** A* finder per dimension; stateless, so one per system is fine. */
    @NonNull
    private final Map<OcEngineDimension, OcEnginePathFinder> finders = new LinkedHashMap<>();

    /**
     * Routes a move task: the task itself only arms the entity's {@code movementTarget}; the walk
     * happens in this system's phase and arrival clears the target again.
     */
    public void submit(@NonNull OcEngineMoveTask task) {
        task.getEntity().setMovementTarget(task.getTarget());
    }

    /** Whether the entity currently walks towards a goal (its movement target is set). */
    public boolean isMoving(@NonNull OcEngineEntityInstance entity) {
        return entity.getMovementTarget().isPresent();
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
        // Snapshot: goals are removed on arrival while this loop runs.
        for (Goal goal : List.copyOf(goals.values())) {
            if (goal.entity.getMovementTarget().isEmpty()) {
                // The target was cleared elsewhere; drop the walk state with it.
                goals.remove(goal.entity.getId());
            }
        }
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineChunk chunk : loadedChunks(dimension)) {
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    Optional<OcEngineApiLocation> target = entity.getMovementTarget();
                    if (target.isPresent()) {
                        tickGoal(engine, dimension, entity, target.get());
                    }
                }
            }
        }
    }

    private void tickGoal(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineEntityInstance entity, @NonNull OcEngineApiLocation target) {
        if (entity.getChunk() == null) {
            // Loaded into a carrier or otherwise out of the world: nothing to steer.
            return;
        }
        if (target.getDimension() != dimension) {
            // Walking across dimensions is not a thing; only portals move entities between worlds.
            return;
        }
        Goal goal = goals.computeIfAbsent(entity.getId(), key -> new Goal(entity));
        if (!target.equals(goal.target)) {
            // A new (or replaced) walk order: forget the old route, recompute from scratch.
            goal.target = target;
            goal.computedWaypoints = false;
            goal.waypoints = null;
            goal.currentSpeed = 0d;
        }
        if (!goal.computedWaypoints) {
            computeWaypoints(engine, dimension, goal, target);
        }
        if (goal.waypoints == null) {
            // The goal tile is walled in: the walk order fails by clearing itself.
            goals.remove(entity.getId());
            entity.setMovementTarget(null);
            return;
        }
        double targetX = target.getX() + 0.5d;
        double targetY = target.getY() + 0.5d;
        double x = entity.getLocation().getX();
        double y = entity.getLocation().getY();
        while (!goal.waypoints.isEmpty()
                && distance(x, y, goal.waypoints.get(0)) <= WAYPOINT_RADIUS) {
            goal.waypoints.remove(0);
        }
        double[] finalTarget = goal.waypoints.isEmpty()
                ? new double[]{targetX, targetY}
                : goal.waypoints.get(0);
        double distance = distance(x, y, finalTarget);
        if (goal.waypoints.isEmpty() && distance <= ARRIVAL_RADIUS) {
            snap(entity, dimension, targetX, targetY);
            goals.remove(entity.getId());
            entity.setMovementTarget(null);
            return;
        }

        // Desired speed with the arrival ramp, then the acceleration/deceleration ramp on top.
        double maxSpeed = entity.getType().getMaxSpeed();
        double desired = Math.min(maxSpeed, distance / Math.max(1.0d, ARRIVAL_SLOWDOWN_DISTANCE)
                * maxSpeed);
        if (distance <= ARRIVAL_RADIUS) {
            desired = 0d;
        }
        if (goal.currentSpeed < desired) {
            goal.currentSpeed = Math.min(desired,
                    goal.currentSpeed + entity.getType().getAccelerationSpeed());
        } else {
            goal.currentSpeed = Math.max(desired,
                    goal.currentSpeed - entity.getType().getDecelerationSpeed());
        }
        if (goal.currentSpeed <= MOVEMENT_EPSILON) {
            goal.currentSpeed = 0d;
        }

        double dx = finalTarget[0] - x;
        double dy = finalTarget[1] - y;
        if (dx * dx + dy * dy > 1e-12d) {
            entity.setRotation(rotationOf(dx, dy));
        }

        double stepLength = goal.currentSpeed;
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
            goal.currentSpeed = 0d;
            return;
        }
        // The location write re-buckets the entity across chunk borders on its own.
        entity.setLocation(new OcEnginePreciseLocation(dimension, resolved[0], resolved[1]));
    }

    /**
     * Computes the route once: tile route through the deterministic A* finder, smoothed to corners,
     * plus the exact target centre as the final waypoint. A route that comes back empty (goal walled
     * in) marks the goal failed.
     */
    private void computeWaypoints(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull Goal goal, @NonNull OcEngineApiLocation target) {
        goal.computedWaypoints = true;
        OcEngineEntityInstance entity = goal.entity;
        int startX = (int) Math.floor(entity.getLocation().getX());
        int startY = (int) Math.floor(entity.getLocation().getY());
        int goalX = (int) target.getX();
        int goalY = (int) target.getY();
        OcEnginePathFinder finder = finders.computeIfAbsent(dimension,
                key -> new OcEnginePathFinder(engine.passability(key)));
        List<double[]> waypoints = new ArrayList<>();
        if (startX != goalX || startY != goalY) {
            Optional<List<long[]>> path = finder.findPath(startX, startY, goalX, goalY);
            if (path.isEmpty()) {
                goal.waypoints = null;
                return;
            }
            for (long[] tile : path.get()) {
                waypoints.add(new double[]{tile[0] + 0.5d, tile[1] + 0.5d});
            }
        }
        waypoints.add(new double[]{goalX + 0.5d, goalY + 0.5d});
        goal.waypoints = waypoints;
    }

    /**
     * Moves the entity by the step while respecting the terrain, sliding along an obstacle rather
     * than stopping dead at it. Ported from the old movement system's step resolution: the full step
     * first, then the two full-length axis slides, then nothing.
     */
    @NonNull
    private static double[] resolveStep(@NonNull OcEnginePathFinder.OcEnginePassability passability,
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
