package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.engine.order.OcEnginePortalOrder;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Third in the pipeline: walks every entity whose current order is a move order (a plain move or
// an attack move) one tick along the route the order carries — the route was planned lazily by
// the order progress system when the order became current, so this system only follows it: it
// steers towards the next waypoint, adds one work unit per finished segment to the queue
// progress, applies the acceleration ramp on top of the kinematic arrival braking and clamps the
// step to the remaining distance, keeps the step out of impassable terrain by sliding along it,
// writes the 0..1 rotation facing and re-buckets the entity when the step crosses a chunk border
// (the location write itself re-buckets). Within the arrival radius of the final waypoint the
// order completes (the entity snaps to the tile centre) and the queue goes idle for the order
// progress system to promote the next one. A walk that cannot close distance on its goal for the
// stall budget's consecutive ticks is terminated the same way — the planned route has no
// re-planning loop, so a world change or a slide trap would otherwise leave the order current
// forever and silently block every order queued behind it. The strict counter alone has a blind
// spot: a walk trapped against an obstacle corner can keep producing micro improvements beyond
// the movement epsilon forever (the reported asymptotic slide at 33% that never finished), so a
// second, jitter-proof backstop demands an absolute progress window — a walk whose goal distance
// improves by less than the window's tiles across the window's consecutive ticks is wedged the
// same way, and micro jitter cannot reset it. An attack move order hands its tick
// over to combat whenever an enemy stands inside weapon range; a plain move order never pauses
// (free fire stays decoupled).
//
// All speeds are tiles per tick; one tick is the whole integration step, so no delta time rides
// along. A move order always targets a tile centre; a destination in another dimension is skipped
// (only portals carry entities across worlds).
public final class OcEngineMovementSystem implements OcEngineSimulationSystem {

    // A waypoint this close counts as consumed, so the entity never circles it.
    private static final double WAYPOINT_RADIUS = 0.25d;

    // Movement below this many tiles in a tick is not even worth writing back.
    private static final double MOVEMENT_EPSILON = 1e-4d;

    // Longest terrain probe of one move. The passability check is a tile centre test, so a step
    // longer than half a tile can put its landing tile past a one tile wide wall that an earlier
    // substep would have caught — the reported noclip tunnelling. Every step is therefore split
    // into substeps of at most this length (half a tile can never jump a whole tile), and each
    // substep's landing tile is probed with the same slide fallback.
    private static final double MAX_SUBSTEP_LENGTH = 0.5d;

    // A walk that goes this many consecutive ticks without getting measurably closer to its goal
    // is wedged and is terminated, so the orders behind it keep the queue flowing. The family
    // backstop idea of the attack move / board / debark 600 tick timeout budgets, but measured
    // on goal progress instead of wall ticks: a long honest walk resets the counter every tick
    // it closes distance, while a wedged one (the world closed over a planned route, the greedy
    // slide trapped the body in a pocket, degenerate content data cannot move at all, the
    // executor rides out of the world) can never reset it and dies at the budget.
    private static final long STALL_BUDGET_TICKS = 600L;

    // The absolute progress window: a walk whose goal distance did not improve by this many
    // tiles over this many consecutive ticks is wedged like a stalled one. Where the strict
    // counter resets on every epsilon improvement — and an obstacle-corner slide trap oscillates
    // precisely with such improvements, forever — the window only resets on real goal closure,
    // so the oscillation cannot talk it out of terminating the order.
    private static final long WINDOW_BUDGET_TICKS = 1200L;
    private static final double WINDOW_PROGRESS_TILES = 0.5d;

    // Per entity walk state: the speed ramp plus the stall budget bookkeeping; the route rides
    // on the order.
    private static final class Walk {

        private final OcEngineEntityInstance entity;
        private double currentSpeed;

        // The move order this state tracks; a reused entry adopting a new order resets the
        // stall bookkeeping, because the old route's best distance says nothing about the new
        // one.
        private OcEngineApiMoveOrder order;

        // Best goal distance seen for the current order; progress is a strict improvement
        // beyond the movement epsilon below it.
        private double bestRemainingToGoal = Double.MAX_VALUE;

        // Consecutive ticks without such an improvement against the current order's budget.
        private long stalledTicks;

        // The absolute window's baseline (the goal distance when the window opened) and its age
        // in ticks. Micro improvements the strict counter celebrates do not reset this window —
        // only WINDOW_PROGRESS_TILES of real goal closure does.
        private double windowRemainingToGoal = Double.MAX_VALUE;
        private long windowTicks;

        private Walk(@NonNull OcEngineEntityInstance entity) {
            this.entity = entity;
        }
    }

    // Insertion ordered, so the tick order of the walks is the entity encounter order.
    @NonNull
    private final Map<String, Walk> walks = new LinkedHashMap<>();

    // Whether the entity currently walks a move order (its queue's current order is a move typed
    // one).
    public boolean isMoving(@NonNull OcEngineEntityInstance entity) {
        return entity.getOrderQueue().getCurrent().get().orElse(null) instanceof OcEngineApiMoveOrder;
    }

    @Override
    public @NonNull String name() {
        return "movement";
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        // Sweep: walks whose queue no longer executes a move order (completed elsewhere, timed
        // out, cancelled) lose their speed ramp state.
        for (Walk walk : List.copyOf(walks.values())) {
            // A chase route (the combat system's implicit move target) is not the queue's current
            // order, so the sweep leaves its ramp and stall bookkeeping alone while it runs. The
            // portal order's approach route (stepped through the same primitive) is kept alike.
            if (!(walk.entity.getOrderQueue().getCurrent().get().orElse(null)
                    instanceof OcEngineApiMoveOrder)
                    && !engine.getCombatSystem().isChasing(walk.entity)
                    && !(walk.entity.getOrderQueue().getCurrent().get().orElse(null)
                            instanceof OcEnginePortalOrder)) {
                walks.remove(walk.entity.getId());
            }
        }
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineChunk chunk : loadedChunks(dimension)) {
                // The chunk's neighbour lists computed once per tick: the collision resolution
                // walks them per walker, so per-entity re-scans would be quadratic.
                var neighbours = OcEngineChunkAccess.entitiesIn(chunk);
                var buildings = OcEngineChunkAccess.buildingsIn(chunk);
                for (OcEngineEntityInstance entity : neighbours) {
                    OcEngineApiMoveOrder move = moveOrderOf(entity);
                    if (move == null) {
                        // A body at rest is solid against buildings too: a site raised under a
                        // standing unit (its centre was on the footprint before the body existed)
                        // pushes it out instead of leaving it inside the wall for good.
                        pushOutOfBuildings(engine, dimension, entity, buildings);
                        continue;
                    }
                    if (move instanceof OcEngineApiAttackMoveOrder
                            && engine.getCombatSystem().engagementTarget(entity, chunk) != null) {
                        // Combat owns this tick: an enemy stands inside weapon range, the path
                        // advance pauses until the engagement resolves.
                        continue;
                    }
                    tickWalk(engine, dimension, chunk, neighbours, buildings, entity, move);
                }
            }
        }
    }

    // The building push-out of a non-walking body at its current position (see resolveCollisions:
    // the building never moves, the unit takes the whole overlap).
    private static void pushOutOfBuildings(@NonNull OcEngine engine,
            @NonNull OcEngineDimension dimension, @NonNull OcEngineEntityInstance entity,
            @NonNull List<@NonNull OcEngineBuildingInstance> buildings) {
        if (entity.getChunk() == null || buildings.isEmpty()) {
            return;
        }
        double x = entity.getLocation().getX();
        double y = entity.getLocation().getY();
        var separated = resolveCollisions(engine.passability(dimension), entity,
                List.of(), buildings, x, y);

        if (separated[0] != x || separated[1] != y) {
            entity.setLocation(new OcEnginePreciseLocation(dimension, separated[0], separated[1]));
        }
    }

    private OcEngineApiMoveOrder moveOrderOf(@NonNull OcEngineEntityInstance entity) {
        return entity.getOrderQueue().getCurrent().get().orElse(null) instanceof OcEngineApiMoveOrder move
                ? move : null;
    }

    private void tickWalk(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineChunk chunk, @NonNull List<@NonNull OcEngineEntityInstance> neighbours,
            @NonNull List<@NonNull OcEngineBuildingInstance> buildings,
            @NonNull OcEngineEntityInstance entity, @NonNull OcEngineApiMoveOrder move) {
        OcEngineOrderQueue<OcEngineApiOrder> queue =
                OcEngineOrderQueue.engine(entity.getOrderQueue());
        Walk walk = walks.computeIfAbsent(entity.getId(), key -> new Walk(entity));
        if (!accountProgress(entity, move, walk)) {
            // Wedged beyond the stall budget: terminate the order here so the queue goes back
            // to the order progress system and the next pending order takes over — the walk
            // would otherwise stay current forever and block every later order.
            queue.clearCurrent();
            walks.remove(entity.getId());
            return;
        }
        walkStep(engine, dimension, chunk, neighbours, buildings, entity, move, walk, queue, true);
    }

    // Whether a route is used up: only the final waypoint is left and the walker already stands
    // on it. The combat system replans a chase route on this.
    public static boolean routeExhausted(@NonNull OcEngineApiMoveOrder move,
            @NonNull OcEngineEntityInstance entity) {
        List<OcEngineApiPreciseLocation> waypoints = move.getWaypoints();
        return waypoints.size() == 1
                && distance(entity.getLocation().getX(), entity.getLocation().getY(),
                        waypoints.get(0).getX(), waypoints.get(0).getY()) <= WAYPOINT_RADIUS;
    }

    // One tick of a chase route for the combat system: the same stall accounting and the same
    // walk step (turn first, brake, slide, collision resolution) a move order takes, but nothing
    // completes — arrival on the final waypoint simply holds, and the progress is the caller's
    // business. WEDGED when the walk outlived its stall budget (the caller drops the order),
    // otherwise whether the body moved this tick.
    public ChaseStep stepChase(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineEntityInstance entity, @NonNull OcEngineApiMoveOrder route) {
        if (!(entity.getChunk() instanceof OcEngineChunk)) {
            // Loaded into a carrier or otherwise out of the world: nothing to steer.
            return ChaseStep.HOLD;
        }
        OcEngineChunk chunk = (OcEngineChunk) entity.getChunk();
        Walk walk = walks.computeIfAbsent(entity.getId(), key -> new Walk(entity));
        if (!accountProgress(entity, route, walk)) {
            walks.remove(entity.getId());
            return ChaseStep.WEDGED;
        }
        return walkStep(engine, dimension, chunk, OcEngineChunkAccess.entitiesIn(chunk),
                OcEngineChunkAccess.buildingsIn(chunk), entity, route, walk, null, false)
                ? ChaseStep.MOVED : ChaseStep.HOLD;
    }

    // The outcome of one chase route tick.
    public enum ChaseStep {
        MOVED, HOLD, WEDGED
    }

    // The walk step shared by the move order walk and the chase routes: consumes reached
    // waypoints (counting the queue's work when there is one), brakes, turns, lands the step and
    // resolves the collisions. A null queue (a chase route) never completes on arrival and
    // reports no work; a move order snaps onto its goal and completes. Whether the body moved.
    private boolean walkStep(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineChunk chunk, @NonNull List<@NonNull OcEngineEntityInstance> neighbours,
            @NonNull List<@NonNull OcEngineBuildingInstance> buildings,
            @NonNull OcEngineEntityInstance entity, @NonNull OcEngineApiMoveOrder move,
            @NonNull Walk walk, @Nullable OcEngineOrderQueue<OcEngineApiOrder> queue,
            boolean completeOnArrival) {
        if (entity.getChunk() == null) {
            // Loaded into a carrier or otherwise out of the world: nothing to steer.
            return false;
        }
        if (move.getDestination().getDimension() != dimension) {
            // Walking across dimensions is not a thing; only portals move entities between
            // worlds.
            return false;
        }
        List<OcEngineApiPreciseLocation> waypoints = move.getWaypoints();
        if (waypoints.isEmpty()) {
            // Not planned yet (the order becomes current before the progress system planned it),
            // or planning failed and the drop is pending: nothing to follow this tick.
            return false;
        }
        double x = entity.getLocation().getX();
        double y = entity.getLocation().getY();
        while (waypoints.size() > 1
                && distance(x, y, waypoints.get(0).getX(), waypoints.get(0).getY())
                        <= WAYPOINT_RADIUS) {
            waypoints.remove(0);
            if (queue != null) {
                queue.addProgress(OcEngineAmounts.ONE);
            }
        }
        double[] finalTarget = new double[]{waypoints.get(0).getX(), waypoints.get(0).getY()};
        double distance = distance(x, y, finalTarget);
        if (waypoints.size() == 1 && distance < move.getArrivalRadius()) {
            if (!completeOnArrival) {
                // A chase route holds on its final waypoint.
                return false;
            }
            // The snap is a landing like any other: it still goes through the collision
            // resolution, or the arrival would park the body inside a building for good (it
            // stops walking here, and only walkers resolved overlaps).
            var landed = resolveCollisions(engine.passability(dimension), entity,
                    neighbours, buildings, finalTarget[0], finalTarget[1]);
            snap(entity, dimension, landed[0], landed[1]);
            queue.addProgress(OcEngineAmounts.ONE);
            queue.clearCurrent();
            walks.remove(entity.getId());
            return true;
        }

        // Desired speed is the kinematic arrival brake: vApproach is the highest speed the
        // entity can still brake out of before the waypoint, because braking distance is
        // v^2 / (2 * deceleration). The acceleration/deceleration ramp then eases the current
        // speed onto that curve, so the speed decays into every waypoint instead of stepping
        // over it (the former ARRIVAL_SLOWDOWN_DISTANCE linear ramp is superseded — the
        // kinematic model brakes from any maxSpeed and its step clamp guarantees convergence).
        double maxSpeed = entity.getType().getMaxSpeed();
        double deceleration = entity.getType().getDecelerationSpeed();
        double desired = deceleration > 0d
                ? Math.min(maxSpeed, Math.sqrt(2d * deceleration * distance))
                : maxSpeed;
        if (walk.currentSpeed < desired) {
            walk.currentSpeed = Math.min(desired,
                    walk.currentSpeed + entity.getType().getAccelerationSpeed());
        } else {
            walk.currentSpeed = Math.max(desired,
                    walk.currentSpeed - deceleration);
        }
        if (walk.currentSpeed <= MOVEMENT_EPSILON) {
            walk.currentSpeed = 0d;
        }

        double dx = finalTarget[0] - x;
        double dy = finalTarget[1] - y;
        if (dx * dx + dy * dy > 1e-12d) {
            // Head first, then walk: the body turns toward the waypoint at its turn rate and
            // does not advance on a tick that still ends short of the heading (a unit ordered
            // backwards pivots on the spot before setting off). The turret is not part of this
            // — it aims on its own in the combat system.
            entity.setRotation(rotateToward(entity.getRotation(), rotationOf(dx, dy),
                    entity.getType().getRotationSpeed()));
            // A type with no turn rate cannot pivot at all: it walks whatever way it faces.
            if (entity.getType().getRotationSpeed() > 0d
                    && Math.abs(turnDelta(entity.getRotation(), rotationOf(dx, dy)))
                            > HEADING_TOLERANCE) {
                return false;
            }
        }

        // The step clamp is the second half of the brake: a step never runs past the waypoint,
        // so the final step lands exactly on the waypoint centre — inside the consumption
        // radius (and the arrival radius for the goal) — and the walk converges for any
        // maxSpeed. Degenerate content data (decelerationSpeed <= 0) carries no braking
        // information; there desired stays maxSpeed and this clamp alone does the arrival.
        double stepLength = Math.min(walk.currentSpeed, distance);
        if (stepLength <= MOVEMENT_EPSILON) {
            return false;
        }
        double stepX = dx / distance * stepLength;
        double stepY = dy / distance * stepLength;
        OcEnginePathFinder.OcEnginePassability passability = engine.passability(dimension);
        double[] resolved = resolveStep(passability, x, y, stepX, stepY);
        // Slide along a building face before landing: a step whose landing circle overlaps a
        // body tries the two full-length axis slides (a footprint is axis aligned, so the slide
        // IS the along-the-face motion). Without it every diagonal step towards a wall would
        // land inside and be pushed back out — a one-step sawtooth on the normal — and a body
        // walking straight into the face would alternate in and out until the stall budget
        // ended the order.
        resolved = slideAlongBuildings(passability, entity, buildings, x, y, stepX, stepY, resolved);
        double travelled = distance(x, y, resolved[0], resolved[1]);
        if (travelled <= MOVEMENT_EPSILON) {
            // Wedged: report a standstill so the acceleration does not build momentum.
            walk.currentSpeed = 0d;
            return false;
        }
        // The location write re-buckets the entity across chunk borders on its own.
        // #9 碰撞解算：先落步再解重叠（每 tick 一次收敛，不迭代）——单位-单位按质量反比
        // 互推（mass 1:3 → 位移 3:1），单位-建筑建筑不动（质量视为无穷，单位承担全部
        // 重叠推量）；推离落点仍要过瓦片探针（不许推进石头）。邻居查询用调用方每 tick
        // 备好的本区块列表，O(区块内实体×建筑)，无跨区块搜索。
        var separated = resolveCollisions(passability, entity, neighbours, buildings,
                resolved[0], resolved[1]);
        entity.setLocation(new OcEnginePreciseLocation(dimension, separated[0], separated[1]));
        return true;
    }

    // The building-face slide of one landed step (see the call site): the terrain-resolved
    // landing when it is already clear of every building, else the first axis slide that is
    // both terrain-passable and building-clear, else the terrain-resolved landing unchanged (the
    // push-out below takes the residual).
    @NonNull
    private static double[] slideAlongBuildings(
            @NonNull OcEnginePathFinder.OcEnginePassability passability,
            @NonNull OcEngineEntityInstance self,
            @NonNull List<@NonNull OcEngineBuildingInstance> buildings,
            double fromX, double fromY, double stepX, double stepY, double @NonNull [] resolved) {
        if (buildings.isEmpty()) {
            return resolved;
        }
        if (clearOfBuildings(self, buildings, resolved[0], resolved[1])) {
            return resolved;
        }
        double length = Math.sqrt(stepX * stepX + stepY * stepY);

        if (stepX != 0d) {
            double slideX = fromX + Math.signum(stepX) * length;
            if (passableCircle(passability, fromX, fromY, slideX, fromY)
                    && clearOfBuildings(self, buildings, slideX, fromY)) {
                return new double[]{slideX, fromY};
            }
        }
        if (stepY != 0d) {
            double slideY = fromY + Math.signum(stepY) * length;
            if (passableCircle(passability, fromX, fromY, fromX, slideY)
                    && clearOfBuildings(self, buildings, fromX, slideY)) {
                return new double[]{fromX, slideY};
            }
        }
        return resolved;
    }

    // Whether the body circle at the position overlaps no building footprint. The push-out
    // parks a resting body exactly on contact (penetration 0), so a body held against a face
    // is clear and slides along it.
    private static boolean clearOfBuildings(@NonNull OcEngineEntityInstance self,
            @NonNull List<@NonNull OcEngineBuildingInstance> buildings,
            double x, double y) {
        for (var building : buildings) {
            if (circlePenetration(self, building, x, y) > 0d) {
                return false;
            }
        }
        return true;
    }

    // The depth the body circle sinks into one building footprint: 0 when clear. Rectangle
    // against circle through the closest point on the rectangle.
    private static double circlePenetration(@NonNull OcEngineEntityInstance self,
            @NonNull OcEngineBuildingInstance building, double x, double y) {
        if (building.getLocation() == null) {
            return 0d;
        }
        double bx = building.getLocation().getX();
        double by = building.getLocation().getY();
        double closestX = Math.min(Math.max(x, bx), bx + building.getType().getWidth());
        double closestY = Math.min(Math.max(y, by), by + building.getType().getHeight());
        double dx = x - closestX;
        double dy = y - closestY;
        double radius = self.getType().getRadius();
        double d2 = dx * dx + dy * dy;

        if (d2 > radius * radius) {
            return 0d;
        }
        // The centre inside the rectangle: the depth is the radius plus the run to the nearest
        // face, so the slide comparison stays meaningful for a fully sunken body.
        if (d2 <= 1e-9d) {
            double toFace = Math.min(Math.min(x - bx, bx + building.getType().getWidth() - x),
                    Math.min(y - by, by + building.getType().getHeight() - y));
            return radius + toFace;
        }
        return radius - Math.sqrt(d2);
    }

    // 碰撞解算：见调用点注释。返回推离后的落点；推不出去（贴墙）就原位返回。单位-单位
    // 互推只对走了这一步的单位结算（neighbours 为空列表 = 只解建筑重叠）。
    @NonNull
    public static double[] resolveCollisions(
            @NonNull OcEnginePathFinder.OcEnginePassability passability,
            @NonNull OcEngineEntityInstance self,
            @NonNull List<@NonNull OcEngineEntityInstance> neighbours,
            @NonNull List<@NonNull OcEngineBuildingInstance> buildings,
            double x, double y) {
        double selfRadius = self.getType().getRadius();
        double selfMass = Math.max(self.getType().getMass(), 1e-9);
        double pushX = 0d;
        double pushY = 0d;

        for (var other : neighbours) {
            if (other == self) {
                continue;
            }
            double otherRadius = other.getType().getRadius();
            double dx = x - other.getLocation().getX();
            double dy = y - other.getLocation().getY();
            double dist = Math.sqrt(dx * dx + dy * dy);
            double minDist = selfRadius + otherRadius;
            if (dist >= minDist) {
                continue;
            }
            double otherMass = Math.max(other.getType().getMass(), 1e-9);
            // 圆心几乎重合时给固定方向的分离推量，避免除零卡死。
            if (dist <= 1e-9d) {
                dx = 1d;
                dy = 0d;
                dist = 1d;
            }
            double overlap = minDist - dist;
            double selfShare = otherMass / (selfMass + otherMass);
            pushX += (dx / dist) * overlap * selfShare;
            pushY += (dy / dist) * overlap * selfShare;
        }

        for (var building : buildings) {
            if (building.getLocation() == null) {
                continue;
            }
            // 矩形-圆：最近点在圆外沿径向推出；圆心被覆盖时沿最近面全额推出。
            double bx = building.getLocation().getX();
            double by = building.getLocation().getY();
            double width = building.getType().getWidth();
            double height = building.getType().getHeight();
            double closestX = Math.min(Math.max(x, bx), bx + width);
            double closestY = Math.min(Math.max(y, by), by + height);
            double dx = x - closestX;
            double dy = y - closestY;
            double d2 = dx * dx + dy * dy;
            if (d2 > selfRadius * selfRadius) {
                continue;
            }
            if (d2 <= 1e-9d) {
                double left = x - bx;
                double right = bx + width - x;
                double top = y - by;
                double bottom = by + height - y;
                double minFace = Math.min(Math.min(left, right), Math.min(top, bottom));
                if (minFace == left) {
                    pushX += -(left + selfRadius);
                } else if (minFace == right) {
                    pushX += right + selfRadius;
                } else if (minFace == top) {
                    pushY += -(top + selfRadius);
                } else {
                    pushY += bottom + selfRadius;
                }
            } else {
                double d = Math.sqrt(d2);
                double overlap = selfRadius - d;
                pushX += (dx / d) * overlap;
                pushY += (dy / d) * overlap;
            }
        }

        if (Math.abs(pushX) <= MOVEMENT_EPSILON && Math.abs(pushY) <= MOVEMENT_EPSILON) {
            return new double[]{x, y};
        }
        // 推离落点过瓦片探针：整推不可通行则退轴推，再不可行则放弃（贴墙推离不打穿石头）。
        if (passableCircle(passability, x, y, x + pushX, y + pushY)) {
            return new double[]{x + pushX, y + pushY};
        }
        if (pushX != 0d && passableCircle(passability, x, y, x + pushX, y)) {
            return new double[]{x + pushX, y};
        }
        if (pushY != 0d && passableCircle(passability, x, y, x, y + pushY)) {
            return new double[]{x, y + pushY};
        }
        return new double[]{x, y};
    }

    // One stall-accounting step for the walk; true while the walk may continue. Progress is the
    // goal distance improving by more than the movement epsilon against the best seen for this
    // order — waypoint following, plain walking and the arrival snap all improve it, while a
    // wedged standstill (and every tick an order spends out of the world, out of its dimension
    // or without a planned route) does not. Combat-paused attack move ticks never reach here,
    // so an engagement does not burn the walk's budget. A chase route without waypoints (its
    // goal could not be planned for) never improves, so it stalls out the same way.
    private boolean accountProgress(@NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineApiMoveOrder move, @NonNull Walk walk) {
        if (walk.order != move) {
            walk.order = move;
            walk.bestRemainingToGoal = Double.MAX_VALUE;
            walk.stalledTicks = 0L;
            walk.windowRemainingToGoal = Double.MAX_VALUE;
            walk.windowTicks = 0L;
        }
        List<OcEngineApiPreciseLocation> waypoints = move.getWaypoints();
        double remaining = waypoints.isEmpty() ? Double.MAX_VALUE
                : distance(entity.getLocation().getX(), entity.getLocation().getY(),
                        waypoints.get(waypoints.size() - 1).getX(),
                        waypoints.get(waypoints.size() - 1).getY());

        // The strict counter: any improvement beyond the movement epsilon resets it. Catches a
        // plain standstill within 600 ticks.
        if (remaining < walk.bestRemainingToGoal - MOVEMENT_EPSILON) {
            walk.bestRemainingToGoal = remaining;
            walk.stalledTicks = 0L;
        } else {
            walk.stalledTicks++;
            if (walk.stalledTicks >= STALL_BUDGET_TICKS) {
                return false;
            }
        }

        // The absolute window: only WINDOW_PROGRESS_TILES of real goal closure since the
        // baseline resets it, so the asymptotic slide trap (forever "improving" by a hair
        // against an obstacle corner) is wedged here despite its strict-counter resets.
        if (walk.windowRemainingToGoal == Double.MAX_VALUE
                || walk.windowRemainingToGoal - remaining >= WINDOW_PROGRESS_TILES) {
            walk.windowRemainingToGoal = remaining;
            walk.windowTicks = 0L;
            return true;
        }
        walk.windowTicks++;
        return walk.windowTicks < WINDOW_BUDGET_TICKS;
    }

    // Moves the entity by the step while respecting the terrain, sliding along an obstacle rather
    // than stopping dead at it. The step is split into substeps of at most MAX_SUBSTEP_LENGTH so
    // no probe can straddle a one tile wide wall (each substep's landing tile is checked); every
    // substep tries the full step first, then the two full-length axis slides, then stops the walk
    // there (the already walked substeps stay). Shared with the boarding march,
    // which takes its whole type speed in one call.
    static double[] resolveStep(@NonNull OcEnginePathFinder.OcEnginePassability passability,
            double fromX, double fromY, double stepX, double stepY) {
        double length = Math.sqrt(stepX * stepX + stepY * stepY);
        if (length <= MOVEMENT_EPSILON) {
            return new double[]{fromX, fromY};
        }
        int substeps = (int) Math.ceil(length / MAX_SUBSTEP_LENGTH);
        double subX = stepX / substeps;
        double subY = stepY / substeps;
        double x = fromX;
        double y = fromY;
        for (int index = 0; index < substeps; index++) {
            double[] next = singleStep(passability, x, y, subX, subY);
            if (Math.abs(next[0] - x) <= MOVEMENT_EPSILON
                    && Math.abs(next[1] - y) <= MOVEMENT_EPSILON) {
                // Wedged against terrain mid-step: keep the walked prefix, never push through.
                break;
            }
            x = next[0];
            y = next[1];
        }
        return new double[]{x, y};
    }

    // One terrain probe of at most MAX_SUBSTEP_LENGTH: the landing tile, then the axis slides of
    // the same substep length.
    private static double[] singleStep(@NonNull OcEnginePathFinder.OcEnginePassability passability,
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

    // Centre rule against the shared ground: the new centre tile must be passable — terrain
    // (water, rock) and every tile a building footprint covers (the engine's passability view
    // answers both), so a step never lands a centre inside a body. The residual circle overlap
    // at a face or a corner is the collision resolution's share.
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

    private static double distance(double fromX, double fromY, double[] to) {
        return distance(fromX, fromY, to[0], to[1]);
    }

    private static double distance(double fromX, double fromY, double toX, double toY) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        return Math.sqrt(dx * dx + dy * dy);
    }

    // Angle to the target as a 0..1 turn fraction, matching the API's rotation convention.
    static double rotationOf(double dx, double dy) {
        double radians = Math.atan2(dy, dx);
        double turns = radians / (2d * Math.PI);
        double normalized = turns - Math.floor(turns);
        return normalized == 1d ? 0d : normalized;
    }

    // Integrates one turn step towards the target rotation: the signed delta wraps correctly
    // across the 0/1 boundary (a difference of 0.9 circles is a 0.1 circle turn the other way)
    // and advances at most maxDeltaCircles towards it, so a rotationSpeed below 1 turns over
    // several ticks while the default 1 still snaps any up-to-one-circle turn inside the tick.
    /** A body within this many circles of its heading counts as facing it and may advance. */
    private static final double HEADING_TOLERANCE = 1d / 180d;

    /** Signed shortest turn (circles, ±0.5) from currentRotation to targetRotation. */
    static double turnDelta(double currentRotation, double targetRotation) {
        double delta = (targetRotation - currentRotation) % 1d;
        if (delta > 0.5d) {
            delta -= 1d;
        } else if (delta < -0.5d) {
            delta += 1d;
        }
        return delta;
    }

    static double rotateToward(double currentRotation, double targetRotation,
            double maxDeltaCircles) {
        double delta = (targetRotation - currentRotation) % 1d;
        if (delta > 0.5d) {
            delta -= 1d;
        } else if (delta < -0.5d) {
            delta += 1d;
        }
        double step = Math.signum(delta) * Math.min(Math.abs(delta), Math.max(maxDeltaCircles, 0d));
        double turned = currentRotation + step;
        double normalized = turned - Math.floor(turned);
        return normalized == 1d ? 0d : normalized;
    }
}
