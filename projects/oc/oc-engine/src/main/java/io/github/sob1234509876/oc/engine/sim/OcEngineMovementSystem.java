package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.task.OcEngineMoveTask;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Phase 300: moves every entity with a move goal one tick — plans a route when it has none, steers
 * towards the current waypoint, applies the acceleration and arrival ramps, keeps the step out of
 * impassable terrain by sliding along it, writes the 0..1 rotation facing and re-buckets the entity
 * when the step crosses a chunk border. Ported from the old {@code oc-rts-engine}
 * {@code MovementSystem} and {@code SteeringSystem}, reduced to the single dimension free walk the
 * new API models: no formation cohesion and no combat pause, both of which the new engine expresses
 * differently.
 *
 * <p>All speeds are tiles per tick; one tick is the whole integration step, so no delta time rides
 * along.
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

    /** Per entity per goal movement state; keyed by entity id for deterministic iteration. */
    private static final class Goal {

        private final OcEngineEntityInstance entity;
        private final double targetX;
        private final double targetY;
        private boolean computedWaypoints;
        private List<double[]> waypoints;
        private double currentSpeed;

        private Goal(@NonNull OcEngineEntityInstance entity, double targetX, double targetY) {
            this.entity = entity;
            this.targetX = targetX;
            this.targetY = targetY;
        }
    }

    /** Insertion ordered, so the tick order of the goals is the submission order. */
    @NonNull
    private final Map<String, Goal> goals = new LinkedHashMap<>();

    /** A* finder per dimension; stateless, so one per system is fine. */
    @NonNull
    private final Map<OcEngineDimension, OcEnginePathFinder> finders = new LinkedHashMap<>();

    /** Queues a move for the entity; replaces any goal it already had. */
    public void submit(@NonNull OcEngineMoveTask task) {
        goals.put(task.getEntity().getId(),
                new Goal(task.getEntity(), task.getTargetX(), task.getTargetY()));
    }

    /** Whether the entity currently walks towards a goal. */
    public boolean isMoving(@NonNull OcEngineEntityInstance entity) {
        return goals.containsKey(entity.getId());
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
            tickGoal(engine, goal);
        }
    }

    private void tickGoal(@NonNull OcEngine engine, @NonNull Goal goal) {
        OcEngineEntityInstance entity = goal.entity;
        OcEngineChunk chunk = entity.getChunk();
        if (chunk == null) {
            // Loaded into a carrier or otherwise out of the world: nothing to steer.
            goals.remove(entity.getId());
            return;
        }
        OcEngineDimension dimension = dimensionOf(engine, chunk);
        if (!goal.computedWaypoints) {
            computeWaypoints(engine, dimension, goal);
        }
        if (goal.waypoints == null) {
            goals.remove(entity.getId());
            return;
        }
        while (!goal.waypoints.isEmpty()
                && distance(entity.getX(), entity.getY(), goal.waypoints.get(0)) <= WAYPOINT_RADIUS) {
            goal.waypoints.remove(0);
        }
        double[] finalTarget = goal.waypoints.isEmpty()
                ? new double[]{goal.targetX, goal.targetY}
                : goal.waypoints.get(0);
        double distance = distance(entity.getX(), entity.getY(), finalTarget);
        if (goal.waypoints.isEmpty() && distance <= ARRIVAL_RADIUS) {
            snap(entity, goal.targetX, goal.targetY);
            goals.remove(entity.getId());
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

        double dx = finalTarget[0] - entity.getX();
        double dy = finalTarget[1] - entity.getY();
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
        double[] resolved = resolveStep(passability, entity.getX(), entity.getY(), stepX, stepY);
        double travelled = distance(entity.getX(), entity.getY(), resolved[0], resolved[1]);
        if (travelled <= MOVEMENT_EPSILON) {
            // Wedged: report a standstill so the acceleration does not build momentum.
            goal.currentSpeed = 0d;
            return;
        }
        entity.setX(resolved[0]);
        entity.setY(resolved[1]);
        rebucket(entity, dimension);
    }

    /**
     * Computes the route once: tile route through the deterministic A* finder, smoothed to corners,
     * plus the exact target as the final waypoint. A route that comes back empty (goal walled in)
     * marks the goal failed.
     */
    private void computeWaypoints(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull Goal goal) {
        goal.computedWaypoints = true;
        OcEngineEntityInstance entity = goal.entity;
        int startX = (int) Math.floor(entity.getX());
        int startY = (int) Math.floor(entity.getY());
        int goalX = (int) Math.floor(goal.targetX);
        int goalY = (int) Math.floor(goal.targetY);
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
        waypoints.add(new double[]{goal.targetX, goal.targetY});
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

    /** Moves the entity into the chunk the new position belongs to, loading it on demand. */
    private static void rebucket(@NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineDimension dimension) {
        long chunkX = OcEngineChunkAccess.chunkOf(entity.getX());
        long chunkY = OcEngineChunkAccess.chunkOf(entity.getY());
        if (entity.getChunk() != null && entity.getChunk().getX() == chunkX
                && entity.getChunk().getY() == chunkY) {
            return;
        }
        OcEngineChunk target = dimension.loadChunk(chunkX, chunkY);
        entity.getChunk().getEntities().remove(entity);
        target.getEntities().add(entity);
        entity.setChunk(target);
    }

    private static OcEngineDimension dimensionOf(@NonNull OcEngine engine,
            @NonNull OcEngineChunk chunk) {
        for (OcEngineDimension dimension : engine.dimensions()) {
            if (dimension.isLoadedChunk(chunk.getX(), chunk.getY())) {
                return dimension;
            }
        }
        // The chunk lists of the dimensions are disjoint, so this is unreachable for live chunks.
        throw new IllegalStateException("chunk " + chunk.getX() + "," + chunk.getY()
                + " does not belong to any dimension");
    }

    private static void snap(@NonNull OcEngineEntityInstance entity, double x, double y) {
        entity.setX(x);
        entity.setY(y);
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
