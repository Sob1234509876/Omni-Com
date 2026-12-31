package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.server.api.entity.OcInstanceView;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortal;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDoc;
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
// large numbers every tick. They are never persisted and never ride entity-changed: the entity
// side of the tracking works on OcEngineChunkAccess#entitiesIn(OcEngineChunk), which filters
// them by instanceof before anything else sees them, so no bullet payload ever reaches
// OcServerApiEntity persistence. The engine service pushes them on their own per-tick bullets
// frame instead (pushBulletFrames: the full live set of a dimension, read straight off
// OcEngineChunkAccess#bulletsIn).
//
// Why everything is diffed at the tick boundary. Entities and buildings both diff against a per
// chunk snapshot taken at the end of the previous tick, keyed by api id over the payload value.
// Entities come from entitiesIn: unseen id is an add, a changed payload is a set, a missing id is
// a remove — the value diff is what makes walking units file their id every tick (the old
// identity-only diff never pushed a movement, so clients only saw units move when the next
// chunk view or add happened to refresh them). Buildings come from
// OcEngineChunkAccess#buildingsIn(OcEngineChunk) — since the TileInstance rework the chunk keeps
// no building list at all, buildings stand on tile instances and the grid walk is the only
// enumeration — keyed by building id with a payload value diff: first sight is an add, a changed
// payload (health, shield) is a set, a missing id is a remove. Tile replacement folds into the
// same scan: setTile swaps the cell's instance and silently unstands its building, which the next
// scan sees as a remove; a swap that touches no building changes nothing in the diff and
// therefore pushes no frame.
//
// Placed portals are diffed per dimension the same way (diffPortals) and ride the same dirty map
// under "portal:<api id>" keys: an add or a changed payload (or the periodic resync) files the
// document, a vanished id files its deletion.
//
// Removals are collected into removals as "entity:<id>" / "building:<id>" / "portal:<id>" keys: the persistence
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

    // The per-tick diff's line kinds (dirty/removal reconciliation and the tests).
    private static final String KIND_ADD = "add";
    private static final String KIND_SET = "set";
    private static final String KIND_REMOVE = "remove";

    @NonNull
    private OcServerTickCollectorService tickCollector;

    // Key "entity:<api id>" or "building:<api id>" to the payload the persistence pass saves.
    @NonNull
    private Map<@NonNull String, @NonNull Object> dirty = new ConcurrentHashMap<>();

    // Keys of instances that left the world; the persistence pass deletes those documents.
    @NonNull
    private Set<@NonNull String> removals = ConcurrentHashMap.newKeySet();

    // Api ids whose clients must refresh this cycle — the payload of the entity-changed frame,
    // whose clients pull the full projection by id (the batch endpoint). Two classes of change
    // file an id: detail fields (the four component slots plus health/shield — combat damage is
    // low-frequency account state) and position/facing changes (x/y/rotation/turretRotation
    // against the last reported baseline, quantized). There is no movement frame any more: an
    // absolute row per changed id is the only position channel besides the periodic poll.
    @NonNull
    private final Set<@NonNull Long> detailChangedIds = ConcurrentHashMap.newKeySet();

    // The global baseline (entity api id to [x, y, rotation, turretRotation]) the position/facing
    // change judgement diffs against. Per id across chunks — a cross-chunk mover's new chunk
    // carries no payload history, and its arrival must still be judged against where it was.
    // Entries drop when the id leaves the loaded world; ids that vanish silently (a chunk
    // eviction) keep a stale entry until the id re-mints under a new instance (instance ids
    // never repeat within a process).
    @NonNull
    private final Map<@NonNull Long, Object @NonNull []> lastReportedPositions = new HashMap<>();

    // Api ids (entities and buildings share the id space) whose instances left the world this
    // cycle — the removed list of the entity-changed frame. Independent of the removals set the
    // save pass drains: the frame reports the removal immediately while the Mongo deletion
    // waits for the persistence pass. Overflow beyond the frame cap stays filed (re-reported,
    // idempotent client side).
    @NonNull
    private final Set<@NonNull Long> removedIds = ConcurrentHashMap.newKeySet();

    // Verdicts deferred by one afterTick scan (see afterTick). A "missing id" seen in one
    // chunk's diff is NOT yet a removal: a cross-chunk mover reads as missing in its old chunk
    // and as new in its new one inside the same scan, and the chunk iteration order decides
    // which diff runs first. Removals are therefore only filed here and settled at the end of
    // the scan against every id the scan saw alive — a body alive anywhere is never reported
    // removed (the old code told clients to delete every chunk-crossing unit, and filed its
    // document for deletion when the new chunk happened to be scanned first).
    // The last completed scan's rows per chunk (keyed by scanKey — the loaded chunk lists hand
    // out whatever instance they hold and a reader's loadChunk is not guaranteed to be that same
    // object, so identity would answer "no rows" forever; immutable lists, entity rows then
    // building rows), with
    // the engine tick it was taken at. The 250 ms full-row verification and the batch by-id pull
    // (entityViewsById) read these instead of walking the live chunk lists: a REST read racing
    // the tick thread could return a partial list (a body half removed, an iterator mid resize),
    // and under set semantics a partial answer deletes live units. Published whole at the end of
    // the scan, with the same rows indexed by api id (entities and buildings share the id
    // space); valid only while the engine tick is unchanged, because nothing but a tick mutates
    // the world.
    @NonNull
    private volatile ScanRows scanRows = ScanRows.EMPTY;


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
    // Portals are rare and change only at placement/destination time or when the flow budget
    // crosses a wire step, so the diff almost always answers empty.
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

        @Override
        @NonNull
        public OcServerApiPortalDoc portalDoc(@NonNull OcEnginePortalInstance portal) {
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
        portalResync = ++portalScans % PORTAL_RESYNC_SCANS == 0;
        var currentScan = new Scan();
        var rows = new HashMap<@NonNull String, @NonNull List<@NonNull OcInstanceView>>();
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                var key = new ChunkKey(dimension, chunk.getX(), chunk.getY());
                var fresh = subscribedChunks.add(key);

                if (fresh)
                    tickCollector.chunkLoaded(dimensionId, chunk.getX(), chunk.getY());

                var entityRows = diffEntities(chunk, fresh, currentScan);
                var buildingRows = diffBuildings(chunk, fresh, currentScan);
                var chunkRows = new ArrayList<@NonNull OcInstanceView>(entityRows);
                chunkRows.addAll(buildingRows);
                rows.put(scanKey(dimensionId, chunk.getX(), chunk.getY()), List.copyOf(chunkRows));
            }
            diffPortals(dimension, dimensionId);
            dimensionId++;
        }

        settleRemovals(currentScan);
        var byId = new HashMap<@NonNull Long, @NonNull OcInstanceView>();
        for (var chunkRows : rows.values())
            for (var row : chunkRows)
                byId.put(row instanceof OcServerApiEntity entity ? entity.getId()
                        : ((OcServerApiBuilding) row).getId(), row);
        scanRows = new ScanRows(engine.getTick(), rows, Map.copyOf(byId));

        chunkScanCallback.run();
    }

    // The last scan's entity rows of the chunk, or null when no scan of the current engine tick
    // covers it (the chunk loaded since, or no tick ever ran) — the caller then reads live.
    @Nullable
    public List<@NonNull OcInstanceView> scannedEntityRows(long engineTick, long dimensionId,
            long chunkX, long chunkY) {
        var rows = scanRows;

        if (rows.tick() != engineTick)
            return null;
        return rows.rows().get(scanKey(dimensionId, chunkX, chunkY));
    }

    // The last scan's row of one api id (entity or building), or null when no scan of the
    // current engine tick saw it — the caller then resolves live.
    @Nullable
    public OcInstanceView scannedEntityRow(long engineTick, long apiId) {
        var rows = scanRows;

        if (rows.tick() != engineTick)
            return null;
        return rows.byId().get(apiId);
    }

    private static @NonNull String scanKey(long dimensionId, long chunkX, long chunkY) {
        return dimensionId + ":" + chunkX + ":" + chunkY;
    }

    // Files the scan's deferred removals: an id the scan saw alive somewhere only booked a
    // chunk change (its new chunk's add/set already saved it); an id seen nowhere left the
    // world — document deletion, the frame's removed list.
    private void settleRemovals(@NonNull Scan currentScan) {
        for (var payload : currentScan.goneEntities) {
            if (currentScan.alive.contains(payload.getId()))
                continue;
            fileRemoval("entity:" + payload.getId(), payload.getId());
        }
        for (var payload : currentScan.goneBuildings) {
            if (currentScan.alive.contains(payload.getId()))
                continue;
            fileRemoval("building:" + payload.getId(), payload.getId());
        }
    }

    private void fileRemoval(@NonNull String key, long apiId) {
        dirty.remove(key);
        removals.add(key);
        removedIds.add(apiId);
    }

    // The portal delta of this tick against the previous snapshot, keyed by api id over the
    // dimension's placed portal list (identity/value diff like the buildings: unseen id is an
    // add, a changed payload — the destination link, or the flow budget crossing a wire step —
    // is a set, a vanished id is a remove). The flow rides the quantized wire value, so a budget
    // refilling every tick files a frame per step crossing only. Every PORTAL_RESYNC_SCANS-th
    // scan re-sends every known gate as a set (upsert, idempotent client side): the frame is
    // the placed gates' only flow channel besides the one-shot chunk view, so a dropped frame
    // self-heals within one resync period instead of leaving a stale bar.
    private void diffPortals(@NonNull OcEngineDimension dimension, long dimensionId) {
        var current = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiPortal>();
        boolean resync = portalResync;

        // The wire payload keys the diff; the persistence document (the exact flow budget)
        // rides alongside for whatever the diff files below.
        var docs = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiPortalDoc>();
        for (var portal : dimension.getPortals()) {
            var payload = converter.portal(portal);
            current.put(payload.getId(), payload);
            docs.put(payload.getId(), converter.portalDoc(portal));
        }

        Map<@NonNull Long, @NonNull OcServerApiPortal> previous =
                portalSnapshots.getOrDefault(dimension, Map.of());

        for (var entry : current.entrySet()) {
            var before = previous.get(entry.getKey());

            // Every framed line files the document too (the periodic re-send doubles as the
            // persistence re-save: the wire payload quantizes the flow, so the exact budget
            // reaches the document on every step crossing and once per resync period between).
            if (before == null) {
                trackPortal(KIND_ADD, entry.getValue());
                filePortal(entry.getKey(), docs.get(entry.getKey()));
            } else if (!before.equals(entry.getValue())) {
                trackPortal(KIND_SET, entry.getValue());
                filePortal(entry.getKey(), docs.get(entry.getKey()));
            } else if (resync) {
                trackPortal(KIND_SET, entry.getValue());
                filePortal(entry.getKey(), docs.get(entry.getKey()));
            }
        }
        for (var entry : previous.entrySet()) {
            if (!current.containsKey(entry.getKey())) {
                trackPortal(KIND_REMOVE, entry.getValue());
                // A gate that left the dimension's placed list (demolition) takes its document.
                dirty.remove("portal:" + entry.getKey());
                removals.add("portal:" + entry.getKey());
            }
        }

        portalSnapshots.put(dimension, current);
    }

    // Files one placed gate's document into the dirty map under "portal:<api id>" — the
    // persistence pass saves it (a lifted gate files the matching removal key in diffPortals).
    private void filePortal(long apiId, @NonNull OcServerApiPortalDoc doc) {
        removals.remove("portal:" + apiId);
        dirty.put("portal:" + apiId, doc);
    }

    // Files one portal payload into the push line queue.
    private void trackPortal(@NonNull String kind, @NonNull OcServerApiPortal payload) {
        tickCollector.portalChange(payload.getDimensionId(), payload.getId(), payload.getTypeName(),
                kind, payload.getX(), payload.getY(), payload.getDestinationDimensionId(),
                payload.getDestinationX(), payload.getDestinationY(), payload.getFlow(),
                payload.getMaxFlow());
    }

    // How many scans apart every placed portal is re-sent as a set (the dropped-frame self-heal
    // of the flow channel); one scan per tick, so 20 scans = 2 s at the 100 ms tick rate.
    public static final int PORTAL_RESYNC_SCANS = 20;

    // The scan counter the portal resync judgement runs against (advanced once per afterTick,
    // whatever the dimension count), and the current scan's verdict, read by every dimension's
    // diffPortals.
    private long portalScans;
    private boolean portalResync;

    // The entity delta of this tick against the previous snapshot, bullets already filtered.
    // Keyed by api id over the payload value like the buildings: unseen id is an add, a changed
    // payload is a set — that set is the walking unit's position stream — and a missing id is a
    // remove (framed from the stored payload, so a gone instance is never reconverted). The doc
    // variants ride alongside so the dirty map files the uncapped persistence payloads.
    private List<@NonNull OcServerApiEntity> diffEntities(@NonNull OcEngineChunk chunk,
            boolean fresh, @NonNull Scan currentScan) {
        var current = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiEntity>();
        var docs = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiEntity>();

        for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
            var payload = converter.entity(entity);
            current.put(payload.getId(), payload);
            docs.put(payload.getId(), converter.entityDoc(entity));
        }

        Map<@NonNull Long, @NonNull OcServerApiEntity> previous =
                fresh ? Map.of() : entitySnapshots.getOrDefault(chunk, Map.of());

        currentScan.alive.addAll(current.keySet());

        for (var entry : current.entrySet()) {
            var before = previous.get(entry.getKey());

            if (before == null) {
                track(KIND_ADD, entry.getValue(), docs.get(entry.getKey()));
                firstSeenIds.add(entry.getKey());
                // A fresh entity has no baseline to judge a position change against: clients
                // first see it through the 250 ms full-row verification (or the next tick, if
                // it moves). Its details, however, have never streamed — the id rides the
                // entity-changed frame.
                if (hasDetailSlots(entry.getValue()))
                    detailChangedIds.add(entry.getKey());
            } else if (!before.equals(entry.getValue())) {
                track(KIND_SET, entry.getValue(), docs.get(entry.getKey()));
                // Health/shield reclassified to the detail channel (combat damage is
                // low-frequency account state, pulled per id), alongside the component slots;
                // the position/facing judgement runs against the global baseline below.
                if (detailFieldsChanged(before, entry.getValue())
                        || !java.util.Objects.equals(before.getHealth(), entry.getValue().getHealth())
                        || !java.util.Objects.equals(before.getShield(), entry.getValue().getShield())) {
                    detailChangedIds.add(entry.getKey());
                }
            }
        }
        for (var entry : previous.entrySet()) {
            if (!current.containsKey(entry.getKey()))
                currentScan.goneEntities.add(entry.getValue());
            // The position baseline deliberately SURVIVES a remove: a cross-chunk mover reads
            // as remove (old chunk) plus add (new chunk) in one cycle, and its first scan at
            // the new address must still be judged against the pre-move baseline. A permanently
            // removed id keeps one stale entry until its process ends — bounded, and instance
            // ids never repeat within a process.
        }

        // The position/facing change judgement against the GLOBAL baseline — not the per-chunk
        // snapshot, because a cross-chunk mover's new chunk carries no payload history. Judged
        // at the wire precision (position 3 decimals, facing 4, wrapped to +/-0.5 circles): a
        // quantized-zero change is "no change" — no id, no traffic, so floating point noise on
        // an idle body never reaches the clients. A real change files the id on the
        // entity-changed channel; the client pulls the absolute row (no delta arithmetic).
        for (var entry : current.entrySet()) {
            var payload = entry.getValue();
            var baseline = lastReportedPositions.get(entry.getKey());

            if (baseline == null) {
                lastReportedPositions.put(entry.getKey(), positionBaselineOf(payload));
                continue;
            }
            boolean changed = quantize(payload.getX() - (double) baseline[0], 3) != 0d
                    || quantize(payload.getY() - (double) baseline[1], 3) != 0d
                    || quantizeRotation(payload.getRotation() - (double) baseline[2], 4) != 0d
                    || turretChanged((@Nullable Double) baseline[3], payload.getTurretRotation());
            lastReportedPositions.put(entry.getKey(), positionBaselineOf(payload));
            if (changed)
                detailChangedIds.add(entry.getKey());
        }

        entitySnapshots.put(chunk, current);
        return List.copyOf(current.values());
    }

    // The position baseline of one payload: [x, y, rotation, turretRotation] (null turret).
    private static Object @NonNull [] positionBaselineOf(@NonNull OcServerApiEntity payload) {
        return new Object[]{payload.getX(), payload.getY(), payload.getRotation(),
                payload.getTurretRotation()};
    }

    // Whether the first turret's facing left the wire precision: a null on either side only
    // counts as a change when the other side carries a value.
    private static boolean turretChanged(@Nullable Double before, @Nullable Double after) {
        if (before == null || after == null)
            return before != null || after != null;
        return quantizeRotation(after - before, 4) != 0d;
    }

    // Quantizes a raw delta to the wire precision (decimals): deltas smaller than the smallest
    // nonzero wire increment are zero, so a quantized-zero delta and "no change" are the same
    // judgement.
    private static double quantize(double value, int decimals) {
        double factor = Math.pow(10d, decimals);
        if (Math.abs(value) < 1d / factor) {
            return 0d;
        }
        return Math.round(value * factor) / factor;
    }

    // Rotation deltas wrap to ±0.5 circles before quantizing: a raw difference of -0.8 circles
    // is a +0.2 circle turn across the 0/1 boundary.
    private static double quantizeRotation(double delta, int decimals) {
        double wrapped = delta % 1d;
        if (wrapped > 0.5d) {
            wrapped -= 1d;
        } else if (wrapped < -0.5d) {
            wrapped += 1d;
        }
        return quantize(wrapped, decimals);
    }

    // Whether any of the four component detail slots differs between the two payloads; the
    // mounted portals' quantized flow counts as detail too (a step crossing rides the id
    // channel; the refill itself never does).
    private boolean detailFieldsChanged(@NonNull OcServerApiEntity before,
            @NonNull OcServerApiEntity after) {
        return !java.util.Objects.equals(before.getFactory(), after.getFactory())
                || !java.util.Objects.equals(before.getCarriers(), after.getCarriers())
                || !java.util.Objects.equals(before.getInventories(), after.getInventories())
                || !java.util.Objects.equals(before.getBuilder(), after.getBuilder())
                || !java.util.Objects.equals(before.getPortals(), after.getPortals());
    }

    // Whether the payload carries any component detail at all (a fresh entity with components
    // is a detail change from "nothing known").
    private boolean hasDetailSlots(@NonNull OcServerApiEntity payload) {
        return payload.getFactory() != null
                || payload.getCarriers() != null
                || payload.getInventories() != null
                || payload.getBuilder() != null;
    }

    // The building delta of this tick against the previous scan, keyed by api id. Buildings never
    // move (their anchor tile is fixed for their lifetime), so the payload value comparison
    // decides everything: unseen id is an add, changed payload (health, shield) is a set, vanished
    // id is a remove. A setTile on a standing building shows up as that remove; a swap on an
    // empty cell changes no payload and pushes no frame. The doc variants ride alongside so the
    // dirty map files the uncapped persistence payloads.
    private List<@NonNull OcServerApiBuilding> diffBuildings(@NonNull OcEngineChunk chunk,
            boolean fresh, @NonNull Scan currentScan) {
        var current = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiBuilding>();
        var docs = new LinkedHashMap<@NonNull Long, @NonNull OcServerApiBuilding>();

        for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
            var payload = converter.building(building);
            current.put(payload.getId(), payload);
            docs.put(payload.getId(), converter.buildingDoc(building));
        }

        Map<@NonNull Long, @NonNull OcServerApiBuilding> previous =
                fresh ? Map.of() : buildingSnapshots.getOrDefault(chunk, Map.of());

        currentScan.alive.addAll(current.keySet());

        for (var entry : current.entrySet()) {
            var before = previous.get(entry.getKey());

            if (before == null)
                track(KIND_ADD, entry.getValue(), docs.get(entry.getKey()));
            else if (!before.equals(entry.getValue()))
                track(KIND_SET, entry.getValue(), docs.get(entry.getKey()));

            // Buildings never move, so every change (placement, health, inventory) is
            // detail-class: the id rides the entity-changed frame and clients pull the
            // projection (entityViewById resolves buildings too).
            if (before == null || !before.equals(entry.getValue()))
                detailChangedIds.add(entry.getKey());
        }
        for (var entry : previous.entrySet()) {
            if (!current.containsKey(entry.getKey()))
                currentScan.goneBuildings.add(entry.getValue());
        }

        buildingSnapshots.put(chunk, current);
        return List.copyOf(current.values());
    }

    // Files one entity payload into the dirty map. The remove kind is settled by the scan
    // (settleRemovals) and never reaches here; an add/set clears a pending deletion — the cross
    // chunk mover is alive at its new address and only needs its document saved. The dirty map
    // takes the doc variant (uncapped inventory lists).
    private void track(@NonNull String kind, @NonNull OcServerApiEntity payload,
            @Nullable OcServerApiEntity doc) {
        if (KIND_REMOVE.equals(kind))
            return;
        removals.remove("entity:" + payload.getId());
        dirty.put("entity:" + payload.getId(), doc);
    }

    // Files one building payload into the dirty map; the same per id reconciliation as the
    // entity side, removals settled by the scan like the entities.
    private void track(@NonNull String kind, @NonNull OcServerApiBuilding payload,
            @Nullable OcServerApiBuilding doc) {
        if (KIND_REMOVE.equals(kind))
            return;
        removals.remove("building:" + payload.getId());
        dirty.put("building:" + payload.getId(), doc);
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

    // Takes up to limit api ids whose details or position/facing changed this or an earlier
    // cycle; a spike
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
            log.warn("Entity-changed frame truncated: {} changed ids re-report next cycle",
                    detailChangedIds.size());
        }
        return out;
    }

    // Takes up to limit api ids whose instances left the world this or an earlier cycle; the
    // overflow beyond the cap stays filed and re-reports on the next cycle.
    @NonNull
    public List<@NonNull Long> drainRemovedIds(int limit) {
        var out = new ArrayList<@NonNull Long>();

        var iterator = removedIds.iterator();
        while (out.size() < limit && iterator.hasNext()) {
            out.add(iterator.next());
            iterator.remove();
        }

        if (!removedIds.isEmpty()) {
            log.warn("Entity-changed frame truncated: {} removed ids re-report next cycle",
                    removedIds.size());
        }
        return out;
    }

    // First-seen entity api ids of the current cycle (fresh entities the clients have never
    // heard of): the engine service drains them on the tick thread to register trained units'
    // issuer ownership — the hook the retired entity-update add lines used to own.
    @NonNull
    private final Set<@NonNull Long> firstSeenIds = ConcurrentHashMap.newKeySet();

    // Takes and clears the cycle's first-seen entity ids.
    @NonNull
    public List<@NonNull Long> drainFirstSeenEntityIds() {
        var out = new ArrayList<@NonNull Long>(firstSeenIds);
        firstSeenIds.clear();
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

        @NonNull
        OcServerApiPortalDoc portalDoc(@NonNull OcEnginePortalInstance portal);

        default @NonNull OcServerApiEntity entityDoc(@NonNull OcEngineEntityInstance instance) {
            return entity(instance);
        }

        default @NonNull OcServerApiBuilding buildingDoc(@NonNull OcEngineBuildingInstance building) {
            return building(building);
        }
    }

    // One scan's deferred verdicts: every api id the scan saw alive, and the payloads whose id
    // went missing from a chunk snapshot (settled against the alive set at scan end).
    private static final class Scan {

        private final Set<@NonNull Long> alive = new HashSet<>();
        private final List<@NonNull OcServerApiEntity> goneEntities = new ArrayList<>();
        private final List<@NonNull OcServerApiBuilding> goneBuildings = new ArrayList<>();
    }

    // A completed scan's entity rows with the engine tick they were read at.
    private record ScanRows(long tick,
            @NonNull Map<@NonNull String, @NonNull List<@NonNull OcInstanceView>> rows,
            @NonNull Map<@NonNull Long, @NonNull OcInstanceView> byId) {

        private static final ScanRows EMPTY = new ScanRows(-1L, Map.of(), Map.of());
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
