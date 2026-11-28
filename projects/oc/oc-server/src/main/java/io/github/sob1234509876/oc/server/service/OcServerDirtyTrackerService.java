package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.collection.OccSubscription;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.server.api.entity.OcApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The persistence and push bridge between the engine's world state and the server. Every loaded
 * chunk is tracked once; at every tick end ({@link #afterTick(OcEngine)}) the tracker produces the
 * dirty markers (no IO here) and the tick collector change lines that the engine service groups
 * into websocket frames and the persistence pass drains.
 *
 * <p><strong>Bullet policy.</strong> Bullets ride in the same chunk entity list as entities and
 * spawn and die in large numbers every tick. They are never persisted and never pushed: the entity
 * side of the tracking works on {@link OcEngineChunkAccess#entitiesIn(OcEngineChunk)}, which
 * filters them by {@code instanceof} before anything else sees them, so no bullet payload ever
 * reaches {@code OcApiEntity} persistence.
 *
 * <p><strong>Why entities are diffed instead of subscribed.</strong> The engine's entity list is
 * typed {@code OccObservableList<OcEngineApiEntityInstance>}; its subscribeOnAdd/OnSet listeners
 * hand the element to the listener through a bridge that casts to that element type, so a listener
 * on the shared list throws {@code ClassCastException} the moment a bullet enters. Entity field
 * mutations (movement, health) do not fire list events at all, so subscriptions would only ever
 * catch add/remove — exactly what the identity diff below yields, at the tick granularity the
 * push cadence has anyway. Buildings never share their list with foreign elements, so the
 * building list keeps its real Occ subscriptions (add/set/remove, with a mirror to resolve the
 * victim of index-only remove events).
 *
 * <p>Removals are collected into {@code removals} as {@code "entity:<id>"} / {@code "building:<id>"}
 * keys: the persistence pass deletes those documents instead of saving them.
 */
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OcServerDirtyTrackerService {

    @NonNull
    private OcServerTickCollectorService tickCollector;

    /** Key "entity:<api id>" or "building:<api id>" to the payload the persistence pass saves. */
    @NonNull
    private Map<@NonNull String, @NonNull Object> dirty = new ConcurrentHashMap<>();

    /** Keys of instances that left the world; the persistence pass deletes those documents. */
    @NonNull
    private Set<@NonNull String> removals = ConcurrentHashMap.newKeySet();

    /** Chunk coordinates (dimension identity + chunk x/y) already tracked. */
    @NonNull
    private Set<@NonNull ChunkKey> subscribedChunks = ConcurrentHashMap.newKeySet();

    /** The entity snapshot of the previous tick per chunk, identity keyed. */
    @NonNull
    private final Map<@NonNull OcEngineChunk, @NonNull List<@NonNull OcEngineEntityInstance>> entitySnapshots = new IdentityHashMap<>();

    /** Per tracked chunk the building subscriptions and their removal mirror. */
    @NonNull
    private final Map<@NonNull OcEngineChunk, @NonNull ChunkTrackers> trackers = new HashMap<>();

    /** Every OccSubscription the tracker owns, closed on shutdown. */
    @NonNull
    private final List<@NonNull OccSubscription> subscriptions = new ArrayList<>();

    /** The DTO converter is the engine service's, injected as the functional surface. */
    @NonNull
    private OcServerEntityConverter converter = new OcServerEntityConverter() {

        @Override
        @NonNull
        public OcApiEntity entity(@NonNull OcEngineEntityInstance instance, long dimensionId) {
            throw new IllegalStateException("converter not wired");
        }

        @Override
        @NonNull
        public OcApiBuilding building(@NonNull OcEngineBuildingInstance instance, long dimensionId) {
            throw new IllegalStateException("converter not wired");
        }
    };

    /**
     * Called by the engine service right after {@code engine.tick()}: tracks every loaded chunk,
     * emitting add/remove change lines for the entity delta and subscribing not-yet-known chunks
     * (first-seen chunks emit their "chunk" frame and back-fill). Runs on the scheduler thread, so
     * never concurrent with a tick.
     */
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

                diffEntities(dimensionId, chunk, fresh);
                trackBuildings(dimensionId, chunk, fresh);
            }
            dimensionId++;
        }
    }

    /** The entity delta of this tick against the previous snapshot, bullets already filtered. */
    private void diffEntities(long dimensionId, @NonNull OcEngineChunk chunk, boolean fresh) {
        var current = OcEngineChunkAccess.entitiesIn(chunk);
        var previous = fresh ? List.<@NonNull OcEngineEntityInstance>of()
                : entitySnapshots.getOrDefault(chunk, List.of());

        var currentIdentity = Collections.newSetFromMap(new IdentityHashMap<>());
        currentIdentity.addAll(current);
        var previousIdentity = Collections.newSetFromMap(new IdentityHashMap<>());
        previousIdentity.addAll(previous);

        for (var entity : current) {
            if (!previousIdentity.contains(entity))
                track(dimensionId, OcServerTickCollectorService.KIND_ADD, entity);
        }
        for (var entity : previous) {
            if (!currentIdentity.contains(entity))
                track(dimensionId, OcServerTickCollectorService.KIND_REMOVE, entity);
        }

        entitySnapshots.put(chunk, List.copyOf(current));
    }

    /** Subscribes a fresh chunk's building list and back-fills the buildings standing in it. */
    private void trackBuildings(long dimensionId, @NonNull OcEngineChunk chunk, boolean fresh) {
        if (!fresh) {
            // Already subscribed: the Occ listeners keep the mirror and dirty set up to date.
            return;
        }

        var chunkTrackers = new ChunkTrackers();

        chunkTrackers.buildingMirror.addAll(buildingsIn(chunk));
        for (var building : buildingsIn(chunk)) {
            track(dimensionId, OcServerTickCollectorService.KIND_ADD, building);
        }

        var buildingList = chunk.getBuildings();
        chunkTrackers.subscriptions.add(buildingList.subscribeOnAdd((index, element) -> {
            chunkTrackers.buildingMirror.add(index.intValue(), element);
            trackCollectionElement(dimensionId, OcServerTickCollectorService.KIND_ADD, element);
        }));
        chunkTrackers.subscriptions.add(buildingList.subscribeOnSet((index, element) -> {
            chunkTrackers.buildingMirror.set(index.intValue(), element);
            trackCollectionElement(dimensionId, OcServerTickCollectorService.KIND_SET, element);
        }));
        chunkTrackers.subscriptions.add(buildingList.subscribeOnRemove(index -> {
            // The remove event carries only the index; the mirror resolves which building left.
            var removed = chunkTrackers.buildingMirror.remove(index.intValue());
            trackCollectionElement(dimensionId, OcServerTickCollectorService.KIND_REMOVE, removed);
        }));

        subscriptions.addAll(chunkTrackers.subscriptions);
        trackers.put(chunk, chunkTrackers);
    }

    private void trackCollectionElement(long dimensionId, @NonNull String kind, @NonNull Object element) {
        if (element instanceof OcEngineBuildingInstance building)
            track(dimensionId, kind, building);
        // Anything else is deliberately dropped; the entity list is diffed, not subscribed.
    }

    private void track(long dimensionId, @NonNull String kind, @NonNull OcEngineEntityInstance entity) {
        var payload = converter.entity(entity, dimensionId);

        if (OcServerTickCollectorService.KIND_REMOVE.equals(kind))
            removals.add("entity:" + payload.getId());
        else
            dirty.put("entity:" + payload.getId(), payload);

        tickCollector.entityChange(dimensionId, payload.getId(), payload.getTypeName(), kind,
                entity.getX(), entity.getY(), entity.getRotation(), payload.getHealth(), payload.getShield());
    }

    private void track(long dimensionId, @NonNull String kind, @NonNull OcEngineBuildingInstance building) {
        var payload = converter.building(building, dimensionId);

        if (OcServerTickCollectorService.KIND_REMOVE.equals(kind))
            removals.add("building:" + payload.getId());
        else
            dirty.put("building:" + payload.getId(), payload);

        tickCollector.buildingChange(dimensionId, payload.getId(), payload.getTypeName(), kind,
                building.getX(), building.getY(), payload.getWidth(), payload.getHeight(),
                payload.getHealth(), payload.getShield());
    }

    /** Removes and returns every dirty payload; called by the periodic persistence pass. */
    @NonNull
    public Map<@NonNull String, @NonNull Object> drainDirty() {
        if (dirty.isEmpty())
            return Map.of();

        var out = new HashMap<String, Object>(dirty);
        dirty.clear();
        return out;
    }

    /** Removes and returns the keys whose documents the persistence pass must delete. */
    @NonNull
    public Set<@NonNull String> drainRemovals() {
        if (removals.isEmpty())
            return Set.of();

        var out = new HashSet<String>(removals);
        removals.clear();
        return out;
    }

    /** Closes every subscription and drops the snapshots; called on shutdown. */
    public void close() {
        for (var subscription : subscriptions) {
            subscription.close();
        }
        subscriptions.clear();
        subscribedChunks.clear();
        trackers.clear();
        entitySnapshots.clear();
    }

    private List<@NonNull OcEngineBuildingInstance> buildingsIn(@NonNull OcEngineChunk chunk) {
        var out = new ArrayList<OcEngineBuildingInstance>();

        for (var element : chunk.getBuildings()) {
            if (element instanceof OcEngineBuildingInstance building)
                out.add(building);
        }

        return out;
    }

    /** Converts one engine instance into the persisted API DTO; implemented by the engine service. */
    public interface OcServerEntityConverter {

        @NonNull
        OcApiEntity entity(@NonNull OcEngineEntityInstance instance, long dimensionId);

        @NonNull
        OcApiBuilding building(@NonNull OcEngineBuildingInstance instance, long dimensionId);
    }

    /** Identity of one tracked chunk: dimension object identity plus chunk coordinates. */
    private static class ChunkKey {

        @NonNull
        private final OcEngineDimension dimension;

        private final long x;

        private final long y;

        ChunkKey(@NonNull OcEngineDimension dimension, long x, long y) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
        }

        /** Dimension identity on purpose: two equal-valued dimensions are still different worlds. */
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

    /** Per chunk: the building subscription handles and the removal mirror. */
    private static class ChunkTrackers {

        @NonNull
        private final List<@NonNull OccSubscription> subscriptions = new ArrayList<>();

        @NonNull
        private final List<@NonNull OcEngineApiBuildingInstance> buildingMirror = new ArrayList<>();
    }

}
