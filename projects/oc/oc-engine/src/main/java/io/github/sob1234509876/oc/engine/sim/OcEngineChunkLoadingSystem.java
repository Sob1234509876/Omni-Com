package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;

import io.github.sob1234509876.oc.engine.OcEngine;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pipeline head, doing four things in one pass so data always exists before anything reads it:
 *
 * <ol>
 *   <li><b>Streaming prefetch</b> — every loaded entity holding movement intent (a current move or
 *       attack move order with a planned route) gets its next waypoint chunk and its own chunk
 *       loaded, and every attack order target chunk is fetched the same way (entity position or
 *       building anchor tile). Pure idempotent {@code loadChunk} calls: the noise generator is
 *       deterministic and no server FTP layer is involved, so the movement and combat phases never
 *       step into unloaded terrain.</li>
 *   <li><b>Per dimension housekeeping</b> — the world clock advances, the origin chunk is
 *       guaranteed loaded, and chunks holding live entities (bullets ride the same list, so they
 *       count as in use) get their LRU freshness stamp refreshed: being used keeps a chunk young.</li>
 *   <li><b>Spatial index rebuild</b> — the per dimension index is rebuilt from the currently loaded
 *       chunks, which keeps combat target selection proportional to the neighbourhood instead of
 *       the whole board.</li>
 *   <li><b>LRU eviction</b> — when the loaded chunks of all dimensions combined exceed the
 *       engine's budget ({@code OcEngine#getMaxLoadedChunks()}), the oldest chunks that carry
 *       nothing alive (no entities, no buildings, no pipes) are dropped — {@code isLoadedChunk}
 *       turns false and the noise generator (or the server's FTP layer) regenerates the data on
 *       demand — until the budget holds again. The stamp order (access tick, then chunk x/y as tie
 *       break) is engine deterministic, so a double run evicts in the same order.</li>
 * </ol>
 */
public final class OcEngineChunkLoadingSystem implements OcEngineSimulationSystem {

    @Override
    public @NonNull String name() {
        return "chunk-loading";
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        long tick = engine.getTick();
        // Prefetch first: guarantee the route data before any system reads it this tick. The chunk
        // list is snapshotted because the loads below append to the live map.
        for (OcEngineDimension dimension : engine.dimensions()) {
            prefetchRoutes(dimension, tick);
        }
        for (OcEngineDimension dimension : engine.dimensions()) {
            dimension.setTime(dimension.getTime() + 1);
            stamp(dimension.loadChunk(0L, 0L), tick);
            refreshUsedChunks(dimension, tick);
            OcEngineGridSpatialIndex index = engine.spatialIndex(dimension);
            index.clear();
            for (OcEngineApiChunk rawChunk : dimension.getLoadedChunks()) {
                if (!(rawChunk instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    index.insert(entity);
                }
            }
        }
        evictBeyondBudget(engine);
    }

    /**
     * The streaming prefetch: per loaded entity with movement intent, the next waypoint's chunk and
     * the entity's own chunk; per attack order, the target's chunk (entity position, or the anchor
     * tile of a building target). Every load the system performs counts as an access.
     */
    private void prefetchRoutes(@NonNull OcEngineDimension dimension, long tick) {
        List<OcEngineApiChunk> snapshot = List.copyOf(dimension.getLoadedChunks());
        for (OcEngineApiChunk rawChunk : snapshot) {
            if (!(rawChunk instanceof OcEngineChunk chunk)) {
                continue;
            }
            for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                var current = entity.getOrderQueue().getCurrent().get().orElse(null);
                if (current instanceof OcEngineApiMoveOrder move && !move.getWaypoints().isEmpty()) {
                    var waypoint = move.getWaypoints().get(0);
                    if (waypoint.getDimension() == dimension) {
                        stamp(dimension.loadChunk(OcEngineChunkAccess.chunkOf(waypoint.getX()),
                                OcEngineChunkAccess.chunkOf(waypoint.getY())), tick);
                    }
                    stamp(dimension.loadChunk(chunk.getX(), chunk.getY()), tick);
                } else if (current instanceof OcEngineApiAttackOrder attack) {
                    prefetchTarget(dimension, tick, attack.getTarget());
                }
            }
        }
    }

    /** The chunk of an attack target: an entity's live position or a building's anchor tile. */
    private void prefetchTarget(@NonNull OcEngineDimension dimension, long tick,
            @NonNull OcEngineApiInstanceAncestor<?> target) {
        if (target instanceof OcEngineEntityInstance entity
                && entity.getLocation().getDimension() == dimension) {
            stamp(dimension.loadChunk(OcEngineChunkAccess.chunkOf(entity.getLocation().getX()),
                    OcEngineChunkAccess.chunkOf(entity.getLocation().getY())), tick);
        } else if (target instanceof OcEngineBuildingInstance building
                && building.getLocation().getDimension() == dimension) {
            stamp(dimension.loadChunk(OcEngineChunkAccess.chunkOf(building.getLocation().getX()),
                    OcEngineChunkAccess.chunkOf(building.getLocation().getY())), tick);
        }
    }

    /**
     * Freshness pass: a chunk holding live entities is in use right now, so its LRU stamp follows
     * the tick; empty chunks keep their load-time stamp and age towards eviction.
     */
    private void refreshUsedChunks(@NonNull OcEngineDimension dimension, long tick) {
        for (OcEngineApiChunk rawChunk : dimension.getLoadedChunks()) {
            if (rawChunk instanceof OcEngineChunk chunk && !chunk.getEntities().isEmpty()) {
                chunk.setLastAccessTick(tick);
            }
        }
    }

    /**
     * The LRU pass at the end of the system tick: beyond the budget, candidates — no entities, no
     * buildings, no pipes — are dropped oldest stamp first until the total holds again. Evicted
     * chunks carry nothing alive, so the just rebuilt index stays correct; the next tick's rebuild
     * settles the rest.
     */
    private void evictBeyondBudget(@NonNull OcEngine engine) {
        int budget = engine.getMaxLoadedChunks();
        int loaded = 0;
        List<OcEngineDimension> dimensions = engine.dimensions();
        for (OcEngineDimension dimension : dimensions) {
            loaded += dimension.getLoadedChunks().size();
        }
        if (loaded <= budget) {
            return;
        }
        List<OcEngineChunk> candidates = new ArrayList<>();
        for (OcEngineDimension dimension : dimensions) {
            for (OcEngineApiChunk rawChunk : dimension.getLoadedChunks()) {
                if (rawChunk instanceof OcEngineChunk chunk
                        && chunk.getEntities().isEmpty()
                        && OcEngineChunkAccess.buildingsIn(chunk).isEmpty()
                        && chunk.getPipes().isEmpty()) {
                    candidates.add(chunk);
                }
            }
        }
        candidates.sort(Comparator.comparingLong(OcEngineChunk::getLastAccessTick)
                .thenComparingLong(OcEngineChunk::getX)
                .thenComparingLong(OcEngineChunk::getY));
        for (OcEngineChunk chunk : candidates) {
            if (loaded <= budget) {
                return;
            }
            OcEngineChunkAccess.dimensionOf(engine, chunk).unloadChunk(chunk.getX(), chunk.getY());
            loaded--;
        }
    }

    /** A load the system itself performed counts as an access: refresh the LRU stamp. */
    private void stamp(@NonNull OcEngineChunk chunk, long tick) {
        chunk.setLastAccessTick(tick);
    }
}
