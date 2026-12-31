package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackOrder;
import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Fourth in the pipeline, right after movement: runs one combat step. A turret no longer deals
// instant damage but spawns a bullet instance that flies with its own lifespan, and an anti
// bullet battery intercepts bullets within its range by spending power. A shell configured with
// a splash radius deals its direct hit first and then splashes the area around the impact onto
// the shooter's enemies, falling off with the squared relative distance.
//
// Camp direction ("our side judges whether the other is an enemy"): the shooter's team is
// stamped onto the bullet at fire time, and every camp judgment about that shell is made from
// the shooter's side — direct hit candidates and splash victims alike must be teams the shooter
// judges hostile, and the turret's automatic acquisition is filtered the same way. A shell on
// the default neutral team judges no camp hostile, so it neither lands nor splashes.
//
// Facing ownership: the combat system never writes an entity body rotation — entity heading is
// the movement system's business (it writes the direction of the actual step). Only turret
// instances rotate on combat business, tracking their resolved target, and bullets fly along
// the firing direction.
//
// The step is ordered: attack orders march first (the chaser follows its route towards its target
// before the shots of this tick fly), then the bullets fly (so a hit lands on the position the target
// actually occupies), then the batteries intercept, then the turrets cool down and fire. Turrets
// always free fire on automatic acquisition — an OcEngineApiAttackOrder never arms a turret
// explicitly; enemies met on the way take shots but do not change the chase, and the order
// completes when its target dies. The same acquisition query powers the attack move cooperation:
// the movement system asks engagementTarget whether an enemy stands inside weapon range and
// pauses the path advance for that tick. Nothing draws a random number or reads a clock: the
// nearest candidate wins by squared distance with the id as the tie breaker, so the same world
// state always produces the same shot.
public final class OcEngineCombatSystem implements OcEngineSimulationSystem {

    // A chaser this close to its target stops marching and holds position: the floor of the
    // chase stop distance, kept for an unarmed attacker (and one whose weapons outrange nothing).
    private static final double CHASE_CLOSE_RADIUS = 0.75d;

    // The building footprint sweep stride of the hit path, in tiles.
    private static final double BUILDING_SWEEP_STRIDE = 0.5d;

    // Chase routes: an attack order never marches straight at its target. The combat system holds
    // an implicit move target per chaser — a move order the queue never sees, carrying waypoints
    // like any planned move — and hands every chase tick to the movement system, which follows
    // the route with the same turn-first walk, terrain slide and collision resolution a move
    // order gets. A route is laid straight to the goal when the goal is in line of sight; a goal
    // behind terrain or a building is planned with the A* path finder (an obstacle is exactly the
    // case the straight march got stuck on).

    // Chases search A* directly for goals this close: a distant goal lies mostly in ground that
    // is not even loaded, and a whole-map search would pull the whole map in. A farther goal is
    // approached in detour legs instead — A* towards a middle point along the way, re-planned
    // when the leg runs out — never by a straight march at it.
    private static final double PLAN_RADIUS = 48d;

    // Replanning throttle for A* routes: at most one search per chaser per this many ticks.
    private static final long REPLAN_INTERVAL_TICKS = 5L;

    // A straight march that stood still this many ticks in a row is wedged on something: it is
    // planned with A* regardless of the planning radius (still under the replan interval).
    private static final long STUCK_TICKS_BEFORE_PLAN = 3L;

    // Progress check: every this many moved ticks the distance to the goal is compared with the
    // distance at the last check (or at the plan, whichever is later).
    private static final long PROGRESS_CHECK_TICKS = 6L;

    // ...and a stretch that closed less than this many tiles counts as making no progress — a
    // march sliding along an obstacle moves every tick yet never rounds it. Such a stretch is
    // replanned at once, straight or A* alike, outside the replan interval.
    private static final double PROGRESS_MIN_TILES = 1d;

    // A failed search is not repeated for the same goal tile for this many ticks: a target walled
    // in would otherwise cost a full budget sweep every replan interval.
    private static final long FAILED_PLAN_RETRY_TICKS = 120L;

    // Expansion budget of one chase search for a goal within the planning radius: the whole map
    // may be loaded, but a chase plans within the radius only, so it needs a fraction of the move
    // orders' budget — and a walled in target sweeps that much cheaper before it answers
    // "unreachable".
    private static final int CHASE_EXPANSION_BUDGET = 1 << 14;

    // Expansion budget for a goal beyond the planning radius. The passability probe loads chunks
    // on demand, so a far goal can be searched directly; the larger budget lets a path round a
    // long shore. A search that still fails falls back to the fan-shaped detour legs below, and
    // only when no detour is found either does the straight march remain (and its stall budget
    // ends the order).
    private static final int CHASE_FAR_EXPANSION_BUDGET = 1 << 17;

    // Per chaser route state.
    private static final class Chase {

        @NonNull
        private final OcEngineEntityInstance entity;

        @NonNull
        private final OcEngineApiAttackOrder order;

        // The implicit move target; null until a route was laid (and while every plan fails).
        @Nullable
        private OcEngineApiMoveOrder route;

        // Whether the current route is a straight one (no search behind it).
        private boolean straight;

        // Whether the current route is a detour: an A* route towards a middle point short of a
        // goal beyond the planning radius (the only route such a goal gets — no straight march).
        // It is walked to its end (or dropped when it stalls) before the next plan.
        private boolean detour;

        // The target tile the current route was laid for (the route's own goal tile is a
        // middle point while it is a detour).
        private int targetTileX;
        private int targetTileY;

        // The tile the current route ends on.
        private int goalTileX;
        private int goalTileY;

        private long plannedTick = -1L;

        // Consecutive ticks the walk did not move.
        private long stuckTicks;

        // Moved ticks since the last progress check, and the goal distance measured then.
        private long progressTicks;
        private double progressDist = Double.POSITIVE_INFINITY;

        // Set by the last progress check: the stretch made no progress, replan at once.
        private boolean stalled;

        // The goal tile of the last failed search and when it failed.
        private int failedTileX;
        private int failedTileY;
        private long failedTick = -1L;

        private Chase(@NonNull OcEngineEntityInstance entity,
                @NonNull OcEngineApiAttackOrder order) {
            this.entity = entity;
            this.order = order;
        }
    }

    // Insertion ordered like the movement system's walks.
    @NonNull
    private final Map<String, Chase> chases = new LinkedHashMap<>();

    // Whether the entity currently follows a chase route (the movement system keeps its walk
    // state alive on this).
    public boolean isChasing(@NonNull OcEngineEntityInstance entity) {
        return chases.containsKey(entity.getId());
    }

    @Override
    public @NonNull String name() {
        return "combat";
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        // Sweep: a chase whose order is no longer current (completed, timed out, cancelled) or
        // whose executor left the world loses its route state.
        for (Chase chase : List.copyOf(chases.values())) {
            if (chase.entity.getChunk() == null
                    || chase.entity.getOrderQueue().getCurrent().get().orElse(null) != chase.order) {
                chases.remove(chase.entity.getId());
            }
        }
        for (OcEngineDimension dimension : engine.dimensions()) {
            List<OcEngineChunk> chunks = chunksOf(dimension);
            for (OcEngineChunk chunk : chunks) {
                stepAttackOrders(engine, dimension, chunk);
            }
            for (OcEngineChunk chunk : chunks) {
                stepBullets(dimension, chunk);
            }
            for (OcEngineChunk chunk : chunks) {
                interceptBullets(chunk);
            }
            for (OcEngineChunk chunk : chunks) {
                stepTurrets(engine, chunk);
            }
        }
    }

    // Attack order march: every entity whose queue executes an attack order resolves its target
    // kind. An entity target runs the chase, a building target runs the footprint assault; both
    // follow a planned route (see the chase notes above) and add one work unit per tick the body
    // actually moved. The order completes — not progress driven — when the target dies
    // or left the world.
    private void stepAttackOrders(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineChunk chunk) {
        for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
            OcEngineApiAttackOrder order = entity.getOrderQueue().getCurrent().get().orElse(null)
                    instanceof OcEngineApiAttackOrder attack ? attack : null;
            if (order == null) {
                continue;
            }
            OcEngineOrderQueue<OcEngineApiOrder> queue =
                    OcEngineOrderQueue.engine(entity.getOrderQueue());
            OcEngineApiInstanceAncestor<?> target = order.getTarget();
            if (target instanceof OcEngineEntityInstance concreteTarget) {
                chaseEntity(engine, dimension, entity, concreteTarget, order, queue);
            } else if (target instanceof OcEngineBuildingInstance concreteBuilding) {
                assaultBuilding(engine, dimension, entity, concreteBuilding, order, queue);
            } else {
                // A foreign target kind cannot be chased: the order completes unused.
                queue.clearCurrent();
            }
        }
    }

    // The entity chase: follow the route towards the live position, hold inside striking
    // distance.
    private void chaseEntity(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineEntityInstance target,
            @NonNull OcEngineApiAttackOrder order,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        if (target.getChunk() == null
                || OcEngineAmounts.natural(target.getHealth()).isZero()) {
            // The chase is over: target dead or gone, the order completes.
            queue.clearCurrent();
            return;
        }
        if (target.getLocation().getDimension() != dimension) {
            // Chasing across dimensions is not a thing; only portals move entities.
            return;
        }
        double targetX = target.getLocation().getX();
        double targetY = target.getLocation().getY();
        double distance = distance(entity.getLocation().getX(), entity.getLocation().getY(),
                targetX, targetY);
        // The entity body never turns towards the target here: facing belongs to the movement
        // system alone (it writes the heading of the actual step). The turret aiming below is
        // the only combat-side rotation.
        if (distance <= chaseStopOf(entity.getType()) && engine.getOrderProgressSystem().hasLineOfSight(
                engine, dimension, (int) Math.floor(entity.getLocation().getX()),
                (int) Math.floor(entity.getLocation().getY()),
                (int) Math.floor(targetX), (int) Math.floor(targetY))) {
            // In weapon range with the ground clear up to the target: hold position, the
            // turrets do the rest. A target merely within the distance but behind a wall does
            // not hold the chase — it keeps rounding the wall until it sees the target.
            return;
        }
        if (entity.getType().getMaxSpeed() <= 0d) {
            return;
        }
        // The route ends on the target's live position, so the last stretch closes on the body
        // wherever inside its tile it stands.
        advanceChase(engine, dimension, entity, queue, order, targetX, targetY);
    }

    // The building assault: the chase marches on the footprint centre, and in contact — the
    // footprint rectangle expanded by the chase close radius, the simplest footprint test — the
    // attacker batters the building directly through the same damage arithmetic the bullets use
    // (shield first, then health), one blow per tick carrying the total weapon damage of the
    // attacker's turrets. A building at zero health is lifted off its anchor tile by the damage
    // path (chunk removeBuilding) and the order completes; an unarmed attacker keeps the siege
    // going until the timeout budget drops the order.
    private void assaultBuilding(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineBuildingInstance building,
            @NonNull OcEngineApiAttackOrder order,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        if (building.getChunk() == null
                || OcEngineAmounts.natural(building.getHealth()).isZero()) {
            // The assault is over: the building died or was unplaced, the order completes.
            queue.clearCurrent();
            return;
        }
        if (building.getLocation().getDimension() != dimension) {
            // Assaulting across dimensions is not a thing; only portals move instances.
            return;
        }
        double centerX = building.getLocation().getX() + building.getType().getWidth() / 2d;
        double centerY = building.getLocation().getY() + building.getType().getHeight() / 2d;
        double fromX = entity.getLocation().getX();
        double fromY = entity.getLocation().getY();
        // Same facing rule as the entity chase: the body keeps its movement heading, only the
        // turrets rotate (they aim in their own step below).
        double stop = chaseStopOf(entity.getType());
        boolean inContact = Math.abs(fromX - centerX)
                <= building.getType().getWidth() / 2d + stop
                && Math.abs(fromY - centerY)
                <= building.getType().getHeight() / 2d + stop;
        if (!inContact) {
            if (entity.getType().getMaxSpeed() <= 0d) {
                return;
            }
            // The footprint itself is impassable ground, so the route ends on the free tile
            // around the footprint nearest to the attacker — contact range from there.
            int[] approach = approachTile(engine.passability(dimension), fromX, fromY, building);
            if (approach == null) {
                return;
            }
            advanceChase(engine, dimension, entity, queue, order,
                    approach[0] + 0.5d, approach[1] + 0.5d);
            return;
        }
        queue.addProgress(OcEngineAmounts.ONE);
        OcGggIntegerNumber damage = OcEngineAmounts.ZERO;
        for (OcEngineApiTurretInstance turret : entity.getTurrets()) {
            damage = OcEngineAmounts.add(damage, turret.getType().getBullet().getDamage());
        }
        if (damage.isZero()) {
            return;
        }
        applyDamage(building, damage);
        if (OcEngineAmounts.natural(building.getHealth()).isZero()) {
            queue.clearCurrent();
        }
    }

    // One tick towards the chase goal. Keeps the chaser's route in step with the goal — laid or
    // re-laid on the triggers below — and then hands the tick to the movement system; a walk that
    // outlives its stall budget ends the order. One work unit per tick the body moved.
    private void advanceChase(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue,
            @NonNull OcEngineApiAttackOrder order, double goalX, double goalY) {
        Chase chase = chases.get(entity.getId());
        if (chase == null || chase.order != order) {
            chase = new Chase(entity, order);
            chases.put(entity.getId(), chase);
        }
        int goalTileX = (int) Math.floor(goalX);
        int goalTileY = (int) Math.floor(goalY);
        // Triggers: no route yet; the route is used up short of the goal; the goal moved to
        // another tile; a straight march wedged on something.
        boolean goalMoved = goalTileX != chase.targetTileX || goalTileY != chase.targetTileY;
        boolean exhausted = chase.route != null
                && OcEngineMovementSystem.routeExhausted(chase.route, entity);
        boolean wedged = chase.stalled || chase.stuckTicks >= STUCK_TICKS_BEFORE_PLAN;
        boolean needsPlan = chase.route == null || exhausted || goalMoved || wedged;
        long sincePlan = engine.getTick() - chase.plannedTick;
        // A detour is not re-laid on the plain interval: only when it ran out, when it is
        // wedged, or when the target moved on and the interval has passed.
        boolean due = chase.route == null || chase.stalled || exhausted && chase.detour
                || sincePlan >= REPLAN_INTERVAL_TICKS || (goalMoved && chase.straight);
        if (needsPlan && due) {
            planChase(engine, dimension, chase, goalX, goalY, goalTileX, goalTileY);
            chase.stalled = false;
            // The next progress check measures against where the fresh route starts.
            chase.progressDist = Double.POSITIVE_INFINITY;
            chase.progressTicks = 0L;
        }
        OcEngineApiMoveOrder route = chase.route;
        OcEngineMovementSystem.ChaseStep step = route == null
                ? OcEngineMovementSystem.ChaseStep.HOLD
                : engine.getMovementSystem().stepChase(engine, dimension, entity, route);
        if (step == OcEngineMovementSystem.ChaseStep.WEDGED) {
            // The route cannot be walked any further (the goal is walled in, the ground closed
            // over it): the order ends here like a stalled move.
            queue.clearCurrent();
            chases.remove(entity.getId());
            return;
        }
        if (step != OcEngineMovementSystem.ChaseStep.MOVED) {
            chase.stuckTicks++;
            return;
        }
        chase.stuckTicks = 0L;
        if (++chase.progressTicks >= PROGRESS_CHECK_TICKS) {
            double dist = distance(entity.getLocation().getX(), entity.getLocation().getY(), goalX, goalY);
            chase.stalled = chase.progressDist - dist < PROGRESS_MIN_TILES;
            chase.progressDist = dist;
            chase.progressTicks = 0L;
        }
        queue.addProgress(OcEngineAmounts.ONE);
    }

    // Lays (or re-lays) the chase route towards the goal. A goal in line of sight — or an
    // executor standing on impassable ground the search cannot start from — gets a straight one
    // waypoint route. Any other goal is searched with A* around the obstacles; a goal beyond the
    // planning radius gets the far budget, and when that search fails it falls back to detour
    // legs towards a middle point (planDetour) before the straight march is the last resort. A
    // route keeps its goal tile while the plan fails, so the chaser walks the stale route out and
    // the stall budget decides; a search that failed for a goal tile is not repeated for it.
    private void planChase(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull Chase chase, double goalX, double goalY, int goalTileX, int goalTileY) {
        OcEngineEntityInstance entity = chase.entity;
        OcEngineOrderProgressSystem progress = engine.getOrderProgressSystem();
        double fromX = entity.getLocation().getX();
        double fromY = entity.getLocation().getY();
        int startX = (int) Math.floor(fromX);
        int startY = (int) Math.floor(fromY);
        var passability = engine.passability(dimension);
        double dist = distance(fromX, fromY, goalX, goalY);
        boolean straight = !passability.passable(startX, startY)
                || progress.hasLineOfSight(engine, dimension, startX, startY, goalTileX, goalTileY);
        chase.plannedTick = engine.getTick();
        chase.targetTileX = goalTileX;
        chase.targetTileY = goalTileY;
        chase.detour = false;
        if (straight) {
            OcEngineApiPreciseLocation goal = new OcEnginePreciseLocation(dimension, goalX, goalY);
            List<OcEngineApiPreciseLocation> waypoints = new ArrayList<>();
            waypoints.add(goal);
            adoptRoute(chase, dimension, waypoints, goalTileX, goalTileY, true);
            return;
        }
        boolean far = dist > PLAN_RADIUS;
        if (chase.failedTick >= 0L && chase.failedTileX == goalTileX
                && chase.failedTileY == goalTileY
                && engine.getTick() - chase.failedTick < FAILED_PLAN_RETRY_TICKS) {
            return;
        }
        Optional<List<long[]>> path = progress.findRoute(engine, dimension, startX, startY,
                goalTileX, goalTileY, far ? CHASE_FAR_EXPANSION_BUDGET : CHASE_EXPANSION_BUDGET);
        if (path.isEmpty()) {
            // A far goal the direct search could not reach: try the fan-shaped detour legs (A*
            // towards a middle point off the line to the goal), and only when no detour exists
            // record the failure and fall back to the straight march that the stall budget ends.
            if (far && planDetour(engine, dimension, chase, passability, startX, startY, goalX, goalY, dist)) {
                return;
            }
            chase.failedTileX = goalTileX;
            chase.failedTileY = goalTileY;
            chase.failedTick = engine.getTick();
            if (chase.route == null) {
                if (far) {
                    // Never laid and no route found: the straight march, ended by the stall budget.
                    List<OcEngineApiPreciseLocation> waypoints = new ArrayList<>();
                    waypoints.add(new OcEnginePreciseLocation(dimension, goalX, goalY));
                    adoptRoute(chase, dimension, waypoints, goalTileX, goalTileY, true);
                } else {
                    // Never laid: an empty route, so the walk still runs its stall accounting and
                    // ends the order when nothing improves.
                    chase.route = new OcEngineMoveOrder(chase.order.getIssuer(),
                            new OcEngineLocation(dimension, goalTileX, goalTileY));
                    finishRoute(chase, goalTileX, goalTileY, false);
                }
            }
            return;
        }
        List<OcEngineApiPreciseLocation> waypoints = new ArrayList<>();
        for (long[] tile : path.get()) {
            waypoints.add(new OcEnginePreciseLocation(dimension, tile[0] + 0.5d, tile[1] + 0.5d));
        }
        // The goal itself closes the route (the search stops on the tile centre, short of a body
        // standing at the tile's rim); the approach is clear from the last corner.
        waypoints.add(new OcEnginePreciseLocation(dimension, goalX, goalY));
        adoptRoute(chase, dimension, waypoints, goalTileX, goalTileY, false);
    }

    // The detour leg of a goal beyond the planning radius: A* towards a middle point on the way
    // to the goal. The straight line to the goal is only the first candidate: with a lake or a
    // wall between, every point on it is water or rock, and the old straight-only sampling gave
    // the chaser no detour at all — it marched straight into the shore and stayed there. The
    // candidates therefore fan out to both sides of the line (15 by 15 degrees up to 120), each
    // tried at three reaches (3/4, 1/2, 1/4 of the planning radius), nearest heading first; the
    // first walkable candidate A* can reach becomes the leg. Whether one was laid (and installed).
    private boolean planDetour(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull Chase chase, @NonNull OcEnginePathFinder.OcEnginePassability passability,
            int startX, int startY, double goalX, double goalY, double dist) {
        double baseAngle = Math.atan2(goalY - (startY + 0.5d), goalX - (startX + 0.5d));
        double[] offsets = {0d, 15d, -15d, 30d, -30d, 45d, -45d, 60d, -60d, 75d, -75d, 90d, -90d,
                105d, -105d, 120d, -120d};

        for (double offset : offsets) {
            double angle = baseAngle + Math.toRadians(offset);

            for (double fraction : new double[]{0.75d, 0.5d, 0.25d}) {
                double reach = PLAN_RADIUS * fraction;
                int midX = (int) Math.floor(startX + 0.5d + Math.cos(angle) * reach);
                int midY = (int) Math.floor(startY + 0.5d + Math.sin(angle) * reach);

                if (midX == startX && midY == startY || !passability.passable(midX, midY)) {
                    continue;
                }
                Optional<List<long[]>> path = engine.getOrderProgressSystem().findRoute(engine,
                        dimension, startX, startY, midX, midY, CHASE_EXPANSION_BUDGET);

                if (path.isEmpty()) {
                    continue;
                }
                List<OcEngineApiPreciseLocation> waypoints = new ArrayList<>();
                for (long[] tile : path.get()) {
                    waypoints.add(new OcEnginePreciseLocation(dimension, tile[0] + 0.5d, tile[1] + 0.5d));
                }
                adoptRoute(chase, dimension, waypoints, midX, midY, false);
                chase.detour = true;
                return true;
            }
        }
        return false;
    }

    // Installs a route. The goal tile staying put (a target strolling inside its tile, a route
    // re-laid towards the same end) refreshes the current route in place, so the stall budget
    // keeps counting and a re-laid route cannot talk its way out of terminating; a new goal
    // tile is a fresh move order whose stall accounting starts over.
    private void adoptRoute(@NonNull Chase chase, @NonNull OcEngineDimension dimension,
            @NonNull List<@NonNull OcEngineApiPreciseLocation> waypoints,
            int goalTileX, int goalTileY, boolean straight) {
        if (chase.route != null && chase.goalTileX == goalTileX
                && chase.goalTileY == goalTileY) {
            chase.route.getWaypoints().clear();
            chase.route.getWaypoints().addAll(waypoints);
        } else {
            chase.route = new OcEngineMoveOrder(chase.order.getIssuer(),
                    new OcEngineLocation(dimension, goalTileX, goalTileY));
            chase.route.getWaypoints().addAll(waypoints);
        }
        finishRoute(chase, goalTileX, goalTileY, straight);
    }

    private void finishRoute(@NonNull Chase chase, int goalTileX, int goalTileY,
            boolean straight) {
        chase.straight = straight;
        chase.goalTileX = goalTileX;
        chase.goalTileY = goalTileY;
    }

    // The free tile around a building footprint (the one tile ring outside it) nearest to the
    // attacker, by tile centre distance; null when the footprint is sealed in.
    @Nullable
    private static int[] approachTile(
            @NonNull OcEnginePathFinder.OcEnginePassability passability,
            double fromX, double fromY, @NonNull OcEngineBuildingInstance building) {
        long anchorX = building.getLocation().getX();
        long anchorY = building.getLocation().getY();
        int width = building.getType().getWidth();
        int height = building.getType().getHeight();
        int[] best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int[] tile : ringTiles(passability, anchorX, anchorY, width, height)) {
            double dx = tile[0] + 0.5d - fromX;
            double dy = tile[1] + 0.5d - fromY;
            double distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                best = tile;
                bestDistance = distance;
            }
        }
        return best;
    }

    // The passable tiles of the one tile ring around a footprint anchored at (anchorX, anchorY):
    // where a walker can stand next to the body. Row major from the top left corner, so the
    // order is deterministic. Empty when the footprint is sealed in. Shared by the building
    // assault (the nearest tile) and the portal approach (the issuer spreads a group over it).
    @NonNull
    public static List<int @NonNull []> ringTiles(
            @NonNull OcEnginePathFinder.OcEnginePassability passability,
            long anchorX, long anchorY, int width, int height) {
        List<int[]> tiles = new ArrayList<>();
        for (long y = anchorY - 1L; y <= anchorY + height; y++) {
            for (long x = anchorX - 1L; x <= anchorX + width; x++) {
                boolean edge = x == anchorX - 1L || x == anchorX + width
                        || y == anchorY - 1L || y == anchorY + height;
                if (!edge || !passability.passable((int) x, (int) y)) {
                    continue;
                }
                tiles.add(new int[]{(int) x, (int) y});
            }
        }
        return tiles;
    }

    private static double distance(double fromX, double fromY, double toX, double toY) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        return Math.sqrt(dx * dx + dy * dy);
    }

    // The attack move cooperation query: the nearest enemy of the walker's own camp within the
    // weapon range of any of the entity's turrets, or null when nothing threatens. The movement
    // The chase stop distance: as far as the attacker's longest-reaching turret fires, so a
    // chaser halts the moment its target enters weapon range and holds there instead of walking
    // up to the body; an unarmed attacker keeps the close radius.
    public static double chaseStopOf(@NonNull OcEngineApiEntity type) {
        double range = 0d;
        for (OcEngineApiTurret turret : type.getTurrets()) {
            range = Math.max(range, rangeOf(turret));
        }
        return range > CHASE_CLOSE_RADIUS ? range : CHASE_CLOSE_RADIUS;
    }

    // The range a turret engages and acquires at: the type's own range when it names one, the
    // bullet's reach (lifespan x speed) otherwise. The one place the figure is derived, so the
    // engagement test, the acquisition scan and the server's registry projection cannot drift.
    public static double rangeOf(@NonNull OcEngineApiTurret turret) {
        double declared = turret.getRange();
        return declared > 0d ? declared : turret.getBullet().getLifespan() * turret.getBullet().getSpeed();
    }

    // system pauses an attack move walk while this answers non-null.
    public OcEngineEntityInstance engagementTarget(@NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineChunk chunk) {
        double range = 0d;
        for (OcEngineApiTurretInstance turret : entity.getTurrets()) {
            range = Math.max(range, rangeOf(turret.getType()));
        }
        if (range <= 0d) {
            return null;
        }
        return nearestInRange(chunk, entity.getLocation().getX(), entity.getLocation().getY(),
                range, entity.getId(), entity.getType().getTeam());
    }

    // Steps every bullet: flight time, movement, chunk re-bucket, hit detection and damage.
    private void stepBullets(@NonNull OcEngineDimension dimension, @NonNull OcEngineChunk chunk) {
        for (OcEngineBulletInstance bullet : OcEngineChunkAccess.bulletsIn(chunk)) {
            // The lifespan counts flight ticks: a bullet with lifespan L flies L steps of speed
            // (so its reach is L x speed, the figure the turret range is derived from). It used
            // to spend one tick on the decrement before the first step, which left every bullet
            // one step short — a target at the far edge of the range (the zombie's claw is the
            // visible case: range 3, reach 2) could never be hit, while the chaser that held at
            // that edge stood there firing at nothing.
            if (bullet.getRemainingLifespan() <= 0) {
                OcEngineChunkAccess.removeBullet(chunk, bullet);
                continue;
            }
            double radians = bullet.getRotation() * 2d * Math.PI;
            bullet.setX(bullet.getX() + Math.cos(radians) * bullet.getType().getSpeed());
            bullet.setY(bullet.getY() + Math.sin(radians) * bullet.getType().getSpeed());
            rebucketBullet(dimension, chunk, bullet);
            hit(chunk, bullet);
            bullet.setRemainingLifespan(bullet.getRemainingLifespan() - 1);
            if (bullet.getRemainingLifespan() <= 0) {
                // The hit may already have consumed the shell; removing an absent bullet is a
                // no-op, and its current chunk is where it went (it may have crossed a border).
                OcEngineChunkAccess.removeBullet(dimension.loadChunk(
                        OcEngineChunkAccess.chunkOf(bullet.getX()),
                        OcEngineChunkAccess.chunkOf(bullet.getY())), bullet);
            }
        }
    }

    // Moves the bullet into the chunk its new position belongs to.
    private void rebucketBullet(@NonNull OcEngineDimension dimension, @NonNull OcEngineChunk current,
            @NonNull OcEngineBulletInstance bullet) {
        long chunkX = OcEngineChunkAccess.chunkOf(bullet.getX());
        long chunkY = OcEngineChunkAccess.chunkOf(bullet.getY());
        if (current.getX() == chunkX && current.getY() == chunkY) {
            return;
        }
        OcEngineChunkAccess.removeBullet(current, bullet);
        OcEngineChunkAccess.addBullet(dimension.loadChunk(chunkX, chunkY), bullet);
    }

    // Damage application: the shield absorbs first, the remainder hits health with saturating
    // subtraction, and a target at zero health is removed from its chunk. Entities and buildings
    // are both legitimate targets. After a consumed hit the shell's splash share resolves around
    // the impact point.
    private void hit(@NonNull OcEngineChunk chunk, @NonNull OcEngineBulletInstance bullet) {
        OcGggIntegerNumber damage = OcEngineAmounts.natural(bullet.getType().getDamage());
        OcEngineEntityInstance entityTarget = nearestEntityTarget(chunk, bullet);
        if (entityTarget != null) {
            applyDamage(entityTarget, damage);
            applySplash(chunk, bullet, entityTarget);
            OcEngineChunkAccess.removeBullet(chunk, bullet);
            return;
        }
        OcEngineBuildingInstance buildingTarget = buildingUnder(chunk, bullet,
                bullet.getShooterId());
        if (buildingTarget != null) {
            applyDamage(buildingTarget, damage);
            applySplash(chunk, bullet, null);
            OcEngineChunkAccess.removeBullet(chunk, bullet);
        }
    }

    // The splash share of a shell, resolved once per consumed hit: around the impact point
    // (the bullet's x/y), entities the SHOOTER judges hostile (bullet.getTeam().isEnemy of the
    // victim's team) within the splash radius take floor(splash * (1 - (d/r)^2)) damage — the
    // squared relative distance is the physical falloff of a radial burst (full damage at the
    // centre, zero at the rim), clamped at zero. The shooter's own camp and every team the
    // shooter does not judge hostile are spared, so an absolute ally shooter — allied with
    // everyone — splashes nobody by construction. The directly struck entity is skipped — it
    // already took the direct hit and must not take the splash on top, and the shooter id is
    // excluded outright like the direct hit. Splash victims are entities only, never buildings;
    // the sweep is chunk scoped like every other combat query. A bullet without a shooter camp
    // (it never went through the fire path — theoretically impossible) splashes nothing.
    private void applySplash(@NonNull OcEngineChunk chunk, @NonNull OcEngineBulletInstance bullet,
            @Nullable OcEngineEntityInstance struck) {
        double radius = bullet.getType().getSplashRadius();
        if (radius <= 0d || bullet.getType().getSplashDamage().isZero()) {
            return;
        }
        OcEngineApiTeam shooterTeam = bullet.getTeam();
        if (shooterTeam == null) {
            // No shooter camp recorded: no camp to judge from, so no splash.
            return;
        }
        double splash = bullet.getType().getSplashDamage().asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .orElse(BigInteger.ZERO)
                .doubleValue();
        if (splash <= 0d) {
            return;
        }
        for (OcEngineEntityInstance victim : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (victim == struck || victim.getId().equals(bullet.getShooterId())) {
                continue;
            }
            if (!shooterTeam.isEnemy(victim.getType().getTeam())) {
                continue;
            }
            double dx = victim.getLocation().getX() - bullet.getX();
            double dy = victim.getLocation().getY() - bullet.getY();
            double distance = Math.sqrt(dx * dx + dy * dy);
            if (distance > radius) {
                continue;
            }
            long amount = (long) Math.floor(splash * Math.max(0d,
                    1d - (distance / radius) * (distance / radius)));
            if (amount <= 0L) {
                continue;
            }
            applyDamage(victim, OcEngineAmounts.natural(amount));
        }
    }

    // The nearest entity the bullet's flight segment this tick overlaps, excluding the shooter
    // and every entity the shooter does not judge hostile — a shell flies through its own camp,
    // it never lands on it. The check sweeps the whole segment the shell flew (the previous
    // position up to the current one), not just its endpoint: the hit samples once per tick, so
    // an endpoint-only test would let a fast shell step over the very bodies a chaser holds
    // contact with — the shell physically crossed them between samples. The body centre is
    // projected onto the segment (clamped to it) and a projection within the body radius counts
    // as crossed; the nearest crossing wins by squared distance with the id as the tie breaker.
    private OcEngineEntityInstance nearestEntityTarget(@NonNull OcEngineChunk chunk,
            @NonNull OcEngineBulletInstance bullet) {
        OcEngineApiTeam shooterTeam = bullet.getTeam();
        double toX = bullet.getX();
        double toY = bullet.getY();
        double radians = bullet.getRotation() * 2d * Math.PI;
        double speed = bullet.getType().getSpeed();
        double stepX = Math.cos(radians) * speed;
        double stepY = Math.sin(radians) * speed;
        double fromX = toX - stepX;
        double fromY = toY - stepY;
        double lengthSquared = stepX * stepX + stepY * stepY;
        OcEngineEntityInstance best = null;
        double bestDistance = Double.MAX_VALUE;
        for (OcEngineEntityInstance candidate : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (candidate.getId().equals(bullet.getShooterId())) {
                continue;
            }
            if (shooterTeam == null
                    || !shooterTeam.isEnemy(candidate.getType().getTeam())) {
                continue;
            }
            double t = lengthSquared <= 1e-12d ? 0d
                    : ((candidate.getLocation().getX() - fromX) * stepX
                            + (candidate.getLocation().getY() - fromY) * stepY) / lengthSquared;
            t = Math.max(0d, Math.min(1d, t));
            double dx = fromX + t * stepX - candidate.getLocation().getX();
            double dy = fromY + t * stepY - candidate.getLocation().getY();
            double distance = dx * dx + dy * dy;
            double reach = candidate.getType().getRadius();
            if (distance > reach * reach) {
                continue;
            }
            if (distance < bestDistance
                    || (distance == bestDistance && best != null
                            && candidate.getId().compareTo(best.getId()) < 0)) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    // Whether the bullet's flight segment crosses the building footprint rectangle, sampled at
    // fixed half tile strides along the segment (the endpoint sample alone would let a fast
    // shell hop clean over a one by one wall between ticks).
    private OcEngineBuildingInstance buildingUnder(@NonNull OcEngineChunk chunk,
            @NonNull OcEngineBulletInstance bullet, String shooterId) {
        double toX = bullet.getX();
        double toY = bullet.getY();
        double radians = bullet.getRotation() * 2d * Math.PI;
        double speed = bullet.getType().getSpeed();
        double stepX = Math.cos(radians) * speed;
        double stepY = Math.sin(radians) * speed;
        int samples = (int) Math.ceil(speed / BUILDING_SWEEP_STRIDE) + 1;
        for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
            if (building.getId().equals(shooterId)) {
                continue;
            }
            for (int i = 0; i < samples; i++) {
                double t = samples == 1 ? 0d : (double) i / (samples - 1);
                double x = toX - stepX + t * stepX;
                double y = toY - stepY + t * stepY;
                if (insideFootprint(building, x, y)) {
                    return building;
                }
            }
        }
        return null;
    }

    // Whether the point lies inside the building footprint rectangle.
    private static boolean insideFootprint(@NonNull OcEngineBuildingInstance building,
            double x, double y) {
        double centerX = building.getLocation().getX() + building.getType().getWidth() / 2d;
        double centerY = building.getLocation().getY() + building.getType().getHeight() / 2d;
        return Math.abs(x - centerX) <= building.getType().getWidth() / 2d
                && Math.abs(y - centerY) <= building.getType().getHeight() / 2d;
    }

    // The one damage gate every combat source funnels through (bullets, splash, the building
    // assault all land here): an invulnerable victim type takes nothing from the normal path,
    // the shield absorbs first, the remainder hits health with saturating subtraction, and a
    // target at zero health is removed from its chunk. The force form rides past the
    // invulnerability flag — the public kill path's privilege below.
    private static void applyDamage(@NonNull OcEngineEntityInstance victim,
            @NonNull OcGggIntegerNumber damage, boolean force) {
        if (!force && victim.getType().isInvulnerable()) {
            return;
        }
        OcGggIntegerNumber shield = OcEngineAmounts.natural(victim.getShield());
        OcGggIntegerNumber absorbed = OcEngineAmounts.min(shield, damage);
        OcGggIntegerNumber remainder = OcEngineAmounts.subtractClamped(damage, absorbed);
        victim.setShield(OcEngineAmounts.subtractClamped(shield, absorbed));
        OcGggIntegerNumber health = OcEngineAmounts.subtractClamped(victim.getHealth(), remainder);
        victim.setHealth(health);
        if (health.isZero()) {
            removeFromWorld(victim);
        }
    }

    private void applyDamage(@NonNull OcEngineEntityInstance victim,
            @NonNull OcGggIntegerNumber damage) {
        applyDamage(victim, damage, false);
    }

    // The building twin of the entity gate, same arithmetic, same invulnerability rule.
    private static void applyDamage(@NonNull OcEngineBuildingInstance victim,
            @NonNull OcGggIntegerNumber damage, boolean force) {
        if (!force && victim.getType().isInvulnerable()) {
            return;
        }
        OcGggIntegerNumber shield = OcEngineAmounts.natural(victim.getShield());
        OcGggIntegerNumber absorbed = OcEngineAmounts.min(shield, damage);
        OcGggIntegerNumber remainder = OcEngineAmounts.subtractClamped(damage, absorbed);
        victim.setShield(OcEngineAmounts.subtractClamped(shield, absorbed));
        OcGggIntegerNumber health = OcEngineAmounts.subtractClamped(victim.getHealth(), remainder);
        victim.setHealth(health);
        if (health.isZero()) {
            OcEngineChunk chunk = victim.getChunk();
            if (chunk != null) {
                chunk.removeBuilding(victim);
            }
        }
    }

    private void applyDamage(@NonNull OcEngineBuildingInstance victim,
            @NonNull OcGggIntegerNumber damage) {
        applyDamage(victim, damage, false);
    }

    // The public instant kill: drives shield and health to zero through the same saturating
    // arithmetic and the same removal path as a combat death (the entity leaves its chunk, the
    // building is lifted off every footprint tile), and it ignores the invulnerability flag —
    // the creative kill's privilege. Engine/tick thread only, like every world write.
    public static void kill(@NonNull OcEngineEntityInstance victim) {
        applyDamage(victim, OcEngineAmounts.BEYOND, true);
    }

    // The building twin of the entity kill; engine/tick thread only.
    public static void kill(@NonNull OcEngineBuildingInstance victim) {
        applyDamage(victim, OcEngineAmounts.BEYOND, true);
    }

    private static void removeFromWorld(@NonNull OcEngineEntityInstance victim) {
        OcEngineChunk chunk = victim.getChunk();
        if (chunk != null) {
            chunk.getEntities().remove(victim);
            victim.setChunk(null);
        }
    }

    // Anti bullet batteries: the nearest bullet within range is destroyed when the battery's
    // power covers the bullet's power requirement, which is then subtracted; the regeneration
    // phase recharges the battery. A battery never intercepts the shells its own owner fired:
    // the turret post mounts both a cannon and a laser defense, and without this exclusion the
    // battery shreds the post's own shells about five tiles out — capping the cannon's effective
    // reach far below the range its type declares. Other camps' shells (friendly or hostile) are
    // still intercepted: a battery covers a position, whatever it fires.
    private void interceptBullets(@NonNull OcEngineChunk chunk) {
        List<OcEngineEntityInstance> entities = OcEngineChunkAccess.entitiesIn(chunk);
        for (OcEngineEntityInstance entity : entities) {
            for (OcEngineAntiBulletInstance battery : entity.getAntiBullet()) {
                intercept(chunk, entity.getId(), entity.getLocation().getX(),
                        entity.getLocation().getY(), battery);
            }
        }
        for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
            for (OcEngineAntiBulletInstance battery : building.getAntiBullet()) {
                intercept(chunk, building.getId(), building.getLocation().getX() + 0.5d,
                        building.getLocation().getY() + 0.5d, battery);
            }
        }
    }

    private void intercept(@NonNull OcEngineChunk chunk, @NonNull String ownerId,
            double centerX, double centerY, @NonNull OcEngineAntiBulletInstance battery) {
        double range = battery.getType().getRange();
        OcEngineBulletInstance target = null;
        double bestDistance = Double.MAX_VALUE;
        for (OcEngineBulletInstance bullet : OcEngineChunkAccess.bulletsIn(chunk)) {
            if (ownerId.equals(bullet.getShooterId())) {
                // The battery's own owner's shell: fly on, the cannon's target is the point.
                continue;
            }
            double dx = bullet.getX() - centerX;
            double dy = bullet.getY() - centerY;
            double distance = dx * dx + dy * dy;
            if (distance > range * range) {
                continue;
            }
            if (distance < bestDistance
                    || (distance == bestDistance && target != null
                            && bullet.getId().compareTo(target.getId()) < 0)) {
                target = bullet;
                bestDistance = distance;
            }
        }
        if (target == null) {
            return;
        }
        OcGggIntegerNumber needed = OcEngineAmounts.natural(target.getType().getPowerNeededToDestroy());
        if (OcEngineAmounts.atLeast(battery.getCurrentPower(), needed)) {
            OcEngineChunkAccess.removeBullet(chunk, target);
            battery.setCurrentPower(OcEngineAmounts.subtractClamped(battery.getCurrentPower(), needed));
        }
    }

    // Turrets: cool down, resolve the target (the explicit instance target first, then the
    // nearest entity the owner's camp judges hostile in the derived range lifespan * speed) and
    // fire a bullet instance into the owner's chunk. The owner camp is the entity type's team
    // for entities and the building instance's team for buildings.
    private void stepTurrets(@NonNull OcEngine engine, @NonNull OcEngineChunk chunk) {
        List<OcEngineEntityInstance> entities = OcEngineChunkAccess.entitiesIn(chunk);
        for (OcEngineEntityInstance entity : entities) {
            for (OcEngineApiTurretInstance turret : entity.getTurrets()) {
                stepTurret(engine, turret, entity.getLocation().getX(),
                        entity.getLocation().getY(), entity.getId(),
                        entity.getType().getTeam(), chunk);
            }
        }
        for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
            for (OcEngineApiTurretInstance turret : building.getTurrets()) {
                stepTurret(engine, turret, building.getLocation().getX()
                                + building.getType().getWidth() / 2d,
                        building.getLocation().getY() + building.getType().getHeight() / 2d,
                        building.getId(), building.getTeam(), chunk);
            }
        }
    }

    private void stepTurret(@NonNull OcEngine engine, @NonNull OcEngineApiTurretInstance turret,
            double centerX, double centerY, @NonNull String ownerId,
            @NonNull OcEngineApiTeam shooterTeam, @NonNull OcEngineChunk chunk) {
        turret.setTicksSinceAttack(turret.getTicksSinceAttack() + 1);
        OcEngineEntityInstance target = resolveTarget(turret, centerX, centerY, ownerId,
                shooterTeam, chunk);
        if (target == null) {
            return;
        }
        double dx = target.getLocation().getX() - centerX;
        double dy = target.getLocation().getY() - centerY;
        // Turret instances are the only thing combat turns: the barrel tracks the target even
        // while the carrier body keeps its movement heading. The turret type's rotation speed
        // integrates the turn, so a slow barrel swings onto the target over several ticks.
        if (dx * dx + dy * dy > 1e-12d) {
            turret.setRotation(OcEngineMovementSystem.rotateToward(turret.getRotation(),
                    OcEngineMovementSystem.rotationOf(dx, dy),
                    turret.getType().getRotationSpeed()));
        }
        if (turret.getTicksSinceAttack() < Math.max(1, turret.getType().getTicksPerAttack())) {
            return;
        }
        fire(engine, chunk, turret, centerX, centerY, ownerId, shooterTeam, dx, dy);
    }

    // Target resolution: the explicit target armed on the turret instance when it is a live
    // entity, otherwise the nearest hostile entity within the derived range, excluding the
    // turret's own carrier. Explicit targets that died are cleared so they do not linger.
    private OcEngineEntityInstance resolveTarget(@NonNull OcEngineApiTurretInstance turret,
            double centerX, double centerY, @NonNull String ownerId,
            @NonNull OcEngineApiTeam shooterTeam, @NonNull OcEngineChunk chunk) {
        OcEngineApiEntityInstance explicit = turret.getTarget();
        if (explicit instanceof OcEngineEntityInstance entity) {
            if (entity.getChunk() != null
                    && OcEngineAmounts.natural(entity.getHealth()).isPositive()) {
                return entity;
            }
            turret.setTarget(null);
        }
        return nearestAcquisition(turret, centerX, centerY, ownerId, shooterTeam, chunk);
    }

    // The nearest hostile entity within the derived range by squared distance, id as tie breaker.
    private OcEngineEntityInstance nearestAcquisition(@NonNull OcEngineApiTurretInstance turret,
            double centerX, double centerY, @NonNull String ownerId,
            @NonNull OcEngineApiTeam shooterTeam, @NonNull OcEngineChunk chunk) {
        return nearestInRange(chunk, centerX, centerY, rangeOf(turret.getType()), ownerId,
                shooterTeam);
    }

    // The nearest entity of the chunk within range of the centre that the shooter camp judges
    // hostile, excluding the owner, by squared distance with the id as the tie breaker — the one
    // deterministic acquisition rule turret firing and attack move engagement both share. Two
    // units of one camp never shoot at each other: same-camp and neutral candidates are skipped.
    private static OcEngineEntityInstance nearestInRange(@NonNull OcEngineChunk chunk,
            double centerX, double centerY, double range, @NonNull String ownerId,
            @Nullable OcEngineApiTeam shooterTeam) {
        OcEngineEntityInstance best = null;
        double bestDistance = Double.MAX_VALUE;
        for (OcEngineEntityInstance candidate : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (candidate.getId().equals(ownerId)) {
                continue;
            }
            if (shooterTeam == null
                    || !shooterTeam.isEnemy(candidate.getType().getTeam())) {
                continue;
            }
            double dx = candidate.getLocation().getX() - centerX;
            double dy = candidate.getLocation().getY() - centerY;
            double distance = dx * dx + dy * dy;
            if (distance > range * range) {
                continue;
            }
            if (distance < bestDistance
                    || (distance == bestDistance && best != null
                            && candidate.getId().compareTo(best.getId()) < 0)) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    // Spawns the bullet and resets the cooldown; the bullet flies in the turret's chunk. The
    // shooter camp rides the bullet, so the splash and the direct hit judge from the shooter's
    // side no matter where the shell lands.
    private void fire(@NonNull OcEngine engine, @NonNull OcEngineChunk chunk,
            @NonNull OcEngineApiTurretInstance turret, double centerX, double centerY,
            @NonNull String ownerId, @NonNull OcEngineApiTeam shooterTeam, double dx, double dy) {
        OcEngineBulletInstance bullet = new OcEngineBulletInstance(engine.nextInstanceId(),
                (OcEngineBullet) turret.getType().getBullet());
        bullet.setX(centerX);
        bullet.setY(centerY);
        bullet.setRotation(OcEngineMovementSystem.rotationOf(dx, dy));
        bullet.setShooterId(ownerId);
        bullet.setTeam(shooterTeam);
        if (turret.getTarget() != null) {
            bullet.setTarget(turret.getTarget());
        }
        OcEngineChunkAccess.addBullet(chunk, bullet);
        turret.setTicksSinceAttack(0);
    }

    @NonNull
    private List<OcEngineChunk> chunksOf(@NonNull OcEngineDimension dimension) {
        List<OcEngineChunk> chunks = new ArrayList<>();
        for (io.github.sob1234509876.oc.engine.api.OcEngineApiChunk raw : dimension.getLoadedChunks()) {
            if (raw instanceof OcEngineChunk chunk) {
                chunks.add(chunk);
            }
        }
        return chunks;
    }
}
