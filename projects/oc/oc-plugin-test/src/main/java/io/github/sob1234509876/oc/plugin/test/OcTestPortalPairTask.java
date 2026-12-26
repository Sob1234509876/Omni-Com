package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineDeterministicRandom;
import lombok.NonNull;

// The opening portal pair: a foreign task the engine runs directly on the engine thread (the
// Runnable contract is the whole agreement for unknown tasks). Every INTERVAL_TICKS-th run it
// looks for the first warehouse of the surface world — the anchor of a staged opening base, so
// by the time one stands the player entity and the stocked warehouse are both in the world —
// and, once found, stands a bidirectional gate pair: one gate beside the base, one on a walkable
// non-lava patch of the hell dimension, each with its destination set to the other side's
// landing tile.
//
// Landing tiles: a portal arrival drops the traveller at the destination tile centre, so every
// destination here is the OTHER gate's footprint anchor — the site rule guarantees the whole
// 2x2 footprint passable, which gives the freshly arrived body four standable tiles and keeps
// it out of water, lava and rock.
//
// Determinism: the site searches draw from named streams of the world seed (opening-portal-surface
// / opening-portal-hell), one generator per side held as task state, so a replay from the same
// seed places the same pair at the same tiles in the same sweep. The sweep order depends only on
// when the first warehouse appeared, which itself is a deterministic consequence of the seed.
//
// The task stops resubmitting itself once the pair stands (one pair per world is the test's
// whole demand) and keeps itself alive until then, the self-continuation pattern of
// OcTestNightZombieTask.
public class OcTestPortalPairTask implements OcEngineApiTask {

    // Sweep cadence in engine ticks (the warehouse scan is a building grid walk, so it is
    // throttled; 20 ticks read as two seconds at the content's tick feel).
    public static final int INTERVAL_TICKS = 20;

    // Diced site attempts per sweep before the spiral fallback takes over.
    private static final int SITE_ATTEMPTS = 64;

    // The diced search window around the base anchor / the hell origin, in tiles.
    private static final int SURFACE_RADIUS = 16;
    private static final int HELL_RADIUS = 32;

    // A gate keeps this much distance from the warehouse footprint so the base rectangle stays
    // free and the footprint overlap check below has room to reject.
    private static final int BASE_CLEARANCE = 2;

    @NonNull
    private final OcEngine engine;

    // Cancel is a flag: the next drain drops a cancelled task, the run body never fires again.
    private boolean cancelled;

    // Set once both gates stand with crossed destinations; the task then stops resubmitting.
    private boolean placed;

    // Countdown to the next sweep; the first lands INTERVAL_TICKS ticks after submit.
    private int ticksUntilSweep = INTERVAL_TICKS;

    public OcTestPortalPairTask(@NonNull OcEngine engine) {
        this.engine = engine;
    }

    @Override
    public void cancel() {
        this.cancelled = true;
    }

    // Runs on the engine thread at tick start (the drain phase), so the placed gates are already
    // on their dimension lists when the systems of this tick read the world.
    @Override
    public void run() {
        if (cancelled || placed) {
            return;
        }
        ticksUntilSweep--;
        if (ticksUntilSweep <= 0) {
            placed = placePair(engine);
            ticksUntilSweep = INTERVAL_TICKS;
        }
        if (!placed) {
            // Self-continuation: put this instance back into the queue for the next tick.
            engine.submit(this);
        }
    }

    // One sweep: find the base warehouse, find both sites, place both gates, cross the
    // destinations. Every stage is a no-op the next sweep retries when its precondition fails;
    // true once the pair stands.
    static boolean placePair(@NonNull OcEngine engine) {
        var dimensions = engine.dimensions();
        if (dimensions.size() < 2) {
            // No hell dimension on this engine (the plugin contract keeps surface = 0, hell = 1).
            return false;
        }
        var surface = dimensions.get(0);
        var hell = dimensions.get(1);
        // Gates persist now, so the pair survives a restart and is stood back up at boot before
        // this task ever runs. The `placed` flag is process memory only, so without this check
        // every restart would mint a second pair on the same deterministic sites, stacked on the
        // restored one. Any standing gate means the opening pair is already there.
        for (var dimension : dimensions) {
            if (!dimension.getPortals().isEmpty()) {
                return true;
            }
        }
        var warehouse = firstWarehouse(engine, surface);
        if (warehouse == null) {
            // The opening base has not staged yet (or holds no warehouse): nothing to anchor on.
            return false;
        }
        var gateType = engine.registryOf(OcEngineApiPortal.class)
                .get(OcTestContentFactory.GATE_PORTAL_KEY);
        if (!(gateType instanceof OcEnginePortal gate)) {
            return false;
        }
        var surfaceRandom = OcEngineDeterministicRandom.forStream(engine.getSeed(),
                "opening-portal-surface:" + warehouse.getId());
        long[] surfaceSite = siteNear(surfaceRandom, engine, surface,
                warehouse.getLocation().getX(), warehouse.getLocation().getY(),
                SURFACE_RADIUS, warehouse);
        if (surfaceSite == null) {
            return false;
        }
        var hellRandom = OcEngineDeterministicRandom.forStream(engine.getSeed(),
                "opening-portal-hell");
        long[] hellSite = siteNear(hellRandom, engine, hell, 0, 0, HELL_RADIUS, null);
        if (hellSite == null) {
            return false;
        }
        // The spawn entry validates both sites again (the site rule refuses water/lava/rock
        // footprints) and registers the instances on their dimension's placed portal list.
        OcEnginePortalInstance hellGate = OcEngineInstances.spawnPortal(engine, hell, gate,
                hellSite[0], hellSite[1]);
        OcEnginePortalInstance surfaceGate = OcEngineInstances.spawnPortal(engine, surface, gate,
                surfaceSite[0], surfaceSite[1]);
        // Crossed destinations: each landing tile is the other gate's footprint anchor, which
        // the site rule guarantees fully passable.
        surfaceGate.setDestination(new OcEngineLocation(hell, hellSite[0], hellSite[1]));
        hellGate.setDestination(new OcEngineLocation(surface, surfaceSite[0], surfaceSite[1]));
        return true;
    }

    // The first warehouse of the dimension's loaded chunks, in chunk insertion then tile grid
    // order — deterministic. Null while no opening base has staged a warehouse yet.
    private static OcEngineBuildingInstance firstWarehouse(@NonNull OcEngine engine,
            @NonNull OcEngineDimension dimension) {
        for (var raw : dimension.getLoadedChunks()) {
            if (!(raw instanceof OcEngineChunk chunk)) {
                continue;
            }
            for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                if (building.getType().getNameKey().equals(OcEngine.WAREHOUSE_BUILDING_KEY)) {
                    return building;
                }
            }
        }
        return null;
    }

    // Site search around (centerX, centerY): SITE_ATTEMPTS diced candidates in the ±radius
    // square, then a deterministic Chebyshev ring spiral outward as the fallback. A candidate
    // passes the engine's portal site rule (2x2 passable ground — no water, no lava, no rock)
    // and, for the surface side, stays clear of the warehouse footprint and its immediate
    // skirt. Null when the whole window yields nothing; the sweep retries with fresh dices.
    private static long[] siteNear(@NonNull OcEngineDeterministicRandom random,
            @NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            long centerX, long centerY, int radius, OcEngineBuildingInstance avoid) {
        for (int attempt = 0; attempt < SITE_ATTEMPTS; attempt++) {
            long x = centerX + random.nextInt(-radius, radius + 1);
            long y = centerY + random.nextInt(-radius, radius + 1);
            if (clearOf(avoid, x, y) && sitePasses(engine, dimension, x, y)) {
                return new long[] {x, y};
            }
        }
        for (int ring = 0; ring <= radius * 2; ring++) {
            for (long dx = -ring; dx <= ring; dx++) {
                for (long dy = -ring; dy <= ring; dy++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != ring) {
                        continue;
                    }
                    long x = centerX + dx;
                    long y = centerY + dy;
                    if (clearOf(avoid, x, y) && sitePasses(engine, dimension, x, y)) {
                        return new long[] {x, y};
                    }
                }
            }
        }
        return null;
    }

    // The engine's real site rule, evaluated per candidate without throwing: a 2x2 footprint
    // whose tiles are all passable ground.
    private static boolean sitePasses(@NonNull OcEngine engine,
            @NonNull OcEngineDimension dimension, long x, long y) {
        try {
            OcEngineInstances.requirePortalSite(engine, dimension, x, y);
            return true;
        } catch (@NonNull IllegalStateException rejected) {
            return false;
        }
    }

    // Whether the 2x2 candidate at (x, y) stays clear of the building footprint plus the base
    // clearance skirt; always true when there is nothing to avoid (the hell side).
    private static boolean clearOf(OcEngineBuildingInstance avoid, long x, long y) {
        if (avoid == null || avoid.getChunk() == null) {
            return true;
        }
        long left = avoid.getLocation().getX() - BASE_CLEARANCE;
        long top = avoid.getLocation().getY() - BASE_CLEARANCE;
        long right = avoid.getLocation().getX() + avoid.getType().getWidth() + BASE_CLEARANCE;
        long bottom = avoid.getLocation().getY() + avoid.getType().getHeight() + BASE_CLEARANCE;
        return x + 1 < left || x > right || y + 1 < top || y > bottom;
    }
}
