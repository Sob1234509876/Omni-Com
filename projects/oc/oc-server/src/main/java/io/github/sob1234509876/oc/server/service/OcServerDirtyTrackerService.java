package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortal;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// The persistence and push bridge between the engine's world state and the server. Every loaded
// chunk is tracked once; at every tick end (afterTick(OcEngine)) the tracker produces the dirty
// markers (no IO here) and the tick collector change lines that the engine service groups into
// websocket frames and the persistence pass drains.
//
// Bullet policy. Bullets ride in the same chunk entity list as entities and spawn and die in
// large numbers every tick. They are never persisted and never pushed: the entity side of the
// tracking works on OcEngineChunkAccess#entitiesIn(OcEngineChunk), which filters them by
// instanceof before anything else sees them, so no bullet payload ever reaches OcServerApiEntity
// persistence.
//
// Why everything is diffed at the tick boundary. Entities and buildings both diff against a per
// chunk snapshot taken at the end of the previous tick, keyed by api id over the payload value.
// Entities come from entitiesIn: unseen id is an add, a changed payload is a set, a missing id is
// a remove — the value diff is what makes walking units stream position sets at tick rate (the
// old identity-only diff never pushed a movement, so clients only saw units move when the next
// chunk view or add happened to refresh them). Buildings come from
// OcEngineChunkAccess#buildingsIn(OcEngineChunk) — since the TileInstance rework the chunk keeps
// no building list at all, buildings stand on tile instances and the grid walk is the only
// enumeration — keyed by building id with a payload value diff: first sight is an add, a changed
// payload (health, shield) is a set, a missing id is a remove. Tile replacement folds into the
// same scan: setTile swaps the cell's instance and silently unstands its building, which the next
// scan sees as a remove; a swap that touches no building changes nothing in the diff and
// therefore pushes no frame.
//
// Removals are collected into removals as "entity:<id>" / "building:<id>" keys: the persistence
// pass deletes those documents instead of saving them.
//
// Only the required-args constructor exists on purpose: with a no-arg constructor alongside it,
// Spring's multi-constructor resolution picked the no-arg one for the @Import-ed bean definition,
// which left tickCollector null and NPE'd afterTick on the first fresh chunk — and the unguarded
// periodic scheduler then silently cancelled the whole tick loop from the first seconds of every
// deployment (the simulation froze while REST serving kept working, so nothing looked broken
// until something that actually needs ticks, like the opening-base spawn, exposed it).
@Slf4j
@Data
@RequiredArgsConstructor
public class OcServerDirtyTrackerService {

    @NonNull
    private OcServerTickCollectorService tickCollector;

    // Key "entity:<api id>" or "building:<api id>" to the payload the persistence pass saves.
    @NonNull
    private Map<@NonNull String, @NonNull Object> dirty = new ConcurrentHashMap<>();

    // Keys of instances that left the world; the persistence pass deletes those documents.
    @NonNull
    private Set<@NonNull String> removals = ConcurrentHashMap.newKeySet();

    // Api ids whose low-frequency detail fields (factory/carrier/inventories/builder) changed
    // this cycle — the payload of the entity-changed frame, whose clients pull the full
    // projection per id. Position/rotation-only changes never enter the set: those stream on
    // the entity-update rows.
    @NonNull
    private final Set<@NonNull Long> detailChangedIds = ConcurrentHashMap.newKeySet();

    // Chunk coordinates (dimension identity + chunk x/y) already tracked.
    @NonNull
    private Set<@NonNull ChunkKey> subscribedChunks = ConcurrentHashMap.newKeySet();

    // The entity payload snapshot (api id to payload) of the previous tick per chunk.
    @NonNull
    private final Map<@NonNull OcEngineChunk, @NonNull Map<@NonNull Long, @NonNull OcServerApiEntity>> entitySnapshots = new IdentityHashMap<>();

    // The building payload snapshot (api id to payload) of the previous tick per chunk.
    @NonNull
    private final Map<@NonNull OcEngineChunk, @NonNull Map<@NonNull Long, @NonNull OcServerApiBuilding>> buildingSnapshots = new IdentityHashMap<>();

    // The portal payload snapshot (api id to payload) of the previous tick per dimension.
    // Portals are rare and change only at placement/destination time, so the diff almost always
    // answers empty.
    @NonNull
    private final Map<@NonNull OcEngineDimension, @NonNull Map<@NonNull Long, @NonNull OcServerApiPortal>> portalSnapshots = new IdentityHashMap<>();

    // The DTO converter is the engine service's, injected as the functional surface.
    @NonNull
    private OcServerEntityConverter converter = new OcServerEntityConverter() {

        @Override
        @NonNull
        public OcServerApiEntity entity(@NonNull OcEngineEntityInstance instance) {
            throw new IllegalStateException("converter not wired");
        }

        @Override
        @NonNull
        public OcServerApiBuilding building(@NonNull OcEngineBuildingInstance instance) {
            throw new IllegalStateException("converter not wired");
        }

        @Override
        @NonNull
        public OcServerApiPortal portal(@NonNull OcEnginePortalInstance portal) {
            throw new IllegalStateException("converter not wired");
        }
    };

    // Runs at the end of every afterTick scan, still on the thread that ran the scan (the
    // scheduler thread in production, the test thread in the fixtures). The engine service
    // rebuilds its save-thread chunk snapshot here: the dimension's chunk collection is the
    // tick thread's own (the chunk loading system loads and evicts inside engine.tick), so the
    // persistence thread may never iterate it — it iterates the immutable snapshot instead.
    @NonNull
    private Runnable chunkScanCallback = () -> {
    };

    // Called by the engine service right after engine.tick(): tracks every loaded chunk, emitting
    // the entity and building deltas against the previous tick's snapshots and marking not-yet-
    // known chunks (first-seen chunks emit their "chunk" frame and back-fill). Runs on the
    // scheduler thread, so never concurrent with a tick. The chunk scan callback fires last,
    // still on this thread.
    public void afterTick(@NonNull OcEngine engine) {
        long dimensionId = 0;

        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                var key = new ChunkKey(dimension, chunk.getX(), chunk.getY());
                var fresh = subscribedChunks.add(key);

                if (fresh)
                    tickCollector.chunkLoaded(dimensionId, chunk.getX(), chunk.getY());

                diffEntities(chunk, fresh);
                diffBuildings(chunk, fresh);
            }
            diffPortals(dimension, dimensionId);
            dimensionId++;
        }

        chunkScanCallback.run();
    }

    // The portal delta of this tick against the previous snapshot, keyed by api id over the
    // dimension's placed portal list (identity/value diff like the buildings: unseen id is an
    // add, a changed payload — the destination link — is a set, a vanished id is a remove).
    private void diffPortals(@NonNull OcEngineDimension dimension, long dimensionId) {
        var current = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiPortal>();

        for (var portal : dimension.getPortals()) {
            var payload = converter.portal(portal);
            current.put(payload.getId(), payload);
        }

        Map<@NonNull Long, @NonNull OcServerApiPortal> previous =
                portalSnapshots.getOrDefault(dimension, Map.of());

        for (var entry : current.entrySet()) {
            var before = previous.get(entry.getKey());

            if (before == null)
                trackPortal(OcServerTickCollectorService.KIND_ADD, entry.getValue());
            else if (!before.equals(entry.getValue()))
                trackPortal(OcServerTickCollectorService.KIND_SET, entry.getValue());
        }
        for (var entry : previous.entrySet()) {
            if (!current.containsKey(entry.getKey()))
                trackPortal(OcServerTickCollectorService.KIND_REMOVE, entry.getValue());
        }

        portalSnapshots.put(dimension, current);
    }

    // Files one portal payload into the push line queue (portals are not persisted — they live
    // on the dimension's placed list and survive eviction, so there is no dirty document).
    private void trackPortal(@NonNull String kind, @NonNull OcServerApiPortal payload) {
        tickCollector.portalChange(payload.getDimensionId(), payload.getId(), payload.getTypeName(),
                kind, payload.getX(), payload.getY(), payload.getDestinationDimensionId(),
                payload.getDestinationX(), payload.getDestinationY());
    }

    // The entity delta of this tick against the previous snapshot, bullets already filtered.
    // Keyed by api id over the payload value like the buildings: unseen id is an add, a changed
    // payload is a set — that set is the walking unit's position stream — and a missing id is a
    // remove (framed from the stored payload, so a gone instance is never reconverted). The doc
    // variants ride alongside so the dirty map files the uncapped persistence payloads.
    private void diffEntities(@NonNull OcEngineChunk chunk, boolean fresh) {
        var current = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiEntity>();
        var docs = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiEntity>();

        for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
            var payload = converter.entity(entity);
            current.put(payload.getId(), payload);
            docs.put(payload.getId(), converter.entityDoc(entity));
        }

        Map<@NonNull Long, @NonNull OcServerApiEntity> previous =
                fresh ? Map.of() : entitySnapshots.getOrDefault(chunk, Map.of());

        for (var entry : current.entrySet()) {
            var before = previous.get(entry.getKey());

            if (before == null) {
                track(OcServerTickCollectorService.KIND_ADD, entry.getValue(), docs.get(entry.getKey()));
                // A fresh entity that carries components: its details have never streamed (the
                // entity-update rows do not carry them), so its id rides the entity-changed
                // frame and the clients pull the projection.
                if (hasDetailSlots(entry.getValue()))
                    detailChangedIds.add(entry.getKey());
            } else if (!before.equals(entry.getValue())) {
                track(OcServerTickCollectorService.KIND_SET, entry.getValue(), docs.get(entry.getKey()));
                // Only a detail-slot change files the id: position/rotation/health/shield
                // deltas stream on the entity-update rows and would spam the pull channel.
                if (detailFieldsChanged(before, entry.getValue()))
                    detailChangedIds.add(entry.getKey());
            }
        }
        for (var entry : previous.entrySet()) {
            if (!current.containsKey(entry.getKey()))
                track(OcServerTickCollectorService.KIND_REMOVE, entry.getValue(), null);
        }

        entitySnapshots.put(chunk, current);
    }

    // Whether any of the four component detail slots differs between the two payloads.
    private boolean detailFieldsChanged(@NonNull OcServerApiEntity before,
            @NonNull OcServerApiEntity after) {
        return !java.util.Objects.equals(before.getFactory(), after.getFactory())
                || !java.util.Objects.equals(before.getCarrier(), after.getCarrier())
                || !java.util.Objects.equals(before.getInventories(), after.getInventories())
                || !java.util.Objects.equals(before.getBuilder(), after.getBuilder());
    }

    // Whether the payload carries any component detail at all (a fresh entity with components
    // is a detail change from "nothing known").
    private boolean hasDetailSlots(@NonNull OcServerApiEntity payload) {
        return payload.getFactory() != null
                || payload.getCarrier() != null
                || payload.getInventories() != null
                || payload.getBuilder() != null;
    }

    // The building delta of this tick against the previous scan, keyed by api id. Buildings never
    // move (their anchor tile is fixed for their lifetime), so the payload value comparison
    // decides everything: unseen id is an add, changed payload (health, shield) is a set, vanished
    // id is a remove. A setTile on a standing building shows up as that remove; a swap on an
    // empty cell changes no payload and pushes no frame. The doc variants ride alongside so the
    // dirty map files the uncapped persistence payloads.
    private void diffBuildings(@NonNull OcEngineChunk chunk, boolean fresh) {
        var current = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiBuilding>();
        var docs = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiBuilding>();

        for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
            var payload = converter.building(building);
            current.put(payload.getId(), payload);
            docs.put(payload.getId(), converter.buildingDoc(building));
        }

        Map<@NonNull Long, @NonNull OcServerApiBuilding> previous =
                fresh ? Map.of() : buildingSnapshots.getOrDefault(chunk, Map.of());

        for (var entry : current.entrySet()) {
            var before = previous.get(entry.getKey());

            if (before == null)
                track(OcServerTickCollectorService.KIND_ADD, entry.getValue(), docs.get(entry.getKey()));
            else if (!before.equals(entry.getValue()))
                track(OcServerTickCollectorService.KIND_SET, entry.getValue(), docs.get(entry.getKey()));
        }
        for (var entry : previous.entrySet()) {
            if (!current.containsKey(entry.getKey()))
                track(OcServerTickCollectorService.KIND_REMOVE, entry.getValue(), null);
        }

        buildingSnapshots.put(chunk, current);
    }

    // Files one entity payload into the dirty/removal sets and the push line queue. The two sets
    // reconcile per id the same way the collector merges its lines: a remove after an add/set of
    // the same cycle drops the stale dirty payload (the id truly left the world), and an add/set
    // after a remove clears the pending deletion — the cross chunk mover is alive at its new
    // address and only needs its document saved. The dirty map takes the doc variant (uncapped
    // inventory lists); the push line keeps the capped wire shape.
    private void track(@NonNull String kind, @NonNull OcServerApiEntity payload,
            @Nullable OcServerApiEntity doc) {
        if (OcServerTickCollectorService.KIND_REMOVE.equals(kind)) {
            dirty.remove("entity:" + payload.getId());
            removals.add("entity:" + payload.getId());
        } else {
            removals.remove("entity:" + payload.getId());
            dirty.put("entity:" + payload.getId(), doc);
        }

        tickCollector.entityChange(kind, payload);
    }

    // Files one building payload into the dirty/removal sets and the push line queue; the same
    // per id reconciliation as the entity side. The component summary slots (factory,
    // inventories) ride the payload, so a floor whose contents changed this tick diffs as a set
    // and the client's building panel refreshes without a re-fetch. The dirty map takes the doc
    // variant (uncapped inventory lists); the push line keeps the capped wire shape.
    private void track(@NonNull String kind, @NonNull OcServerApiBuilding payload,
            @Nullable OcServerApiBuilding doc) {
        if (OcServerTickCollectorService.KIND_REMOVE.equals(kind)) {
            dirty.remove("building:" + payload.getId());
            removals.add("building:" + payload.getId());
        } else {
            removals.remove("building:" + payload.getId());
            dirty.put("building:" + payload.getId(), doc);
        }

        tickCollector.buildingChange(kind, payload);
    }

    // Removes and returns every dirty payload. Single-consumer by contract: only the tick
    // thread's batch staging calls this (afterTick's writes and the drain share that thread,
    // so copy-then-clear cannot swallow a concurrent put). The persistence thread reads the
    // map through the service's dirty snapshot instead — never through this drain.
    @NonNull
    public Map<@NonNull String, @NonNull Object> drainDirty() {
        if (dirty.isEmpty())
            return Map.of();

        var out = new HashMap<>(dirty);
        dirty.clear();
        return out;
    }

    // Takes up to limit api ids whose detail fields changed this or an earlier cycle; a spike
    // beyond the limit stays filed (ids are removed only when taken, so the entity-changed
    // frame truncates on spikes and the overflow re-reports on the next cycle — the client
    // pull is idempotent, a late report only delays the detail refresh).
    @NonNull
    public List<@NonNull Long> drainDetailChangedEntityIds(int limit) {
        var out = new ArrayList<@NonNull Long>();

        var iterator = detailChangedIds.iterator();
        while (out.size() < limit && iterator.hasNext()) {
            out.add(iterator.next());
            iterator.remove();
        }

        if (!detailChangedIds.isEmpty()) {
            log.warn("Entity-changed frame truncated: {} detail-changed ids re-report next cycle",
                    detailChangedIds.size());
        }
        return out;
    }

    // Removes and returns the keys whose documents the persistence pass must delete. The
    // persistence thread drains while the tick thread keeps filing keys, so the removal is
    // per element through the concurrent set's own iterator — a bulk copy-then-clear would
    // swallow an add that landed after the copy, and a lost removal key never deletes its
    // document (which is how orphaned documents used to come back on every restart).
    @NonNull
    public Set<@NonNull String> drainRemovals() {
        if (removals.isEmpty())
            return Set.of();

        var out = new HashSet<@NonNull String>();

        for (var iterator = removals.iterator(); iterator.hasNext(); ) {
            out.add(iterator.next());
            iterator.remove();
        }

        return out;
    }

    // Drops the snapshots; called on shutdown.
    public void close() {
        subscribedChunks.clear();
        entitySnapshots.clear();
        buildingSnapshots.clear();
        portalSnapshots.clear();
    }

    // Converts one engine instance into the persisted API DTO; implemented by the engine service.
    // The doc variants are the persistence shapes of the same payloads: identical fields except
    // the inventory item lists ride uncapped (the wire variants truncate at the converter's cap
    // to keep pushed rows slim). The dirty map stores the doc variants so a chunk reload or a
    // restart restores the full floor contents; the push lines keep the capped shape.
    public interface OcServerEntityConverter {

        @NonNull
        OcServerApiEntity entity(@NonNull OcEngineEntityInstance instance);

        @NonNull
        OcServerApiBuilding building(@NonNull OcEngineBuildingInstance building);

        @NonNull
        OcServerApiPortal portal(@NonNull OcEnginePortalInstance portal);

        default @NonNull OcServerApiEntity entityDoc(@NonNull OcEngineEntityInstance instance) {
            return entity(instance);
        }

        default @NonNull OcServerApiBuilding buildingDoc(@NonNull OcEngineBuildingInstance building) {
            return building(building);
        }
    }

    // Identity of one tracked chunk: dimension object identity plus chunk coordinates.
    private record ChunkKey(@NonNull OcEngineDimension dimension, long x, long y) {

        // Dimension identity on purpose: two equal-valued dimensions are still different worlds.
        @Override
        public boolean equals(Object other) {
            if (!(other instanceof ChunkKey key))
                return false;

            return dimension == key.dimension && x == key.x && y == key.y;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(dimension) * 31 + (int) (x * 31 + y);
        }
    }

}
