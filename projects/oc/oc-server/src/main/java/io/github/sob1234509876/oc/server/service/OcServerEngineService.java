package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiProductionOrder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstruction;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstructionMode;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiTrainOrder;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemTag;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineLoadOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineProductionOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.engine.instruction.OcEngineLogisticInstruction;
import io.github.sob1234509876.oc.engine.order.OcEngineActionOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineBoardOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineDebarkOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.engine.order.OcEnginePortalOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineTrainOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineUnloadOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineDeterministicRandom;
import io.github.sob1234509876.oc.engine.sim.OcEnginePathFinder;
import io.github.sob1234509876.oc.engine.sim.OcEngineCombatSystem;
import io.github.sob1234509876.oc.engine.sim.OcEngineOrderProgressSystem;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBullet;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerEntity;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuildingDao;
import io.github.sob1234509876.oc.server.api.entity.OcInstanceView;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntityDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDoc;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDocDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortal;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstruction;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstructionDao;
import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.api.world.OcServerApiDimension;
import io.github.sob1234509876.oc.server.api.world.OcServerApiWorld;
import io.github.sob1234509876.oc.server.api.world.OcServerApiWorldDao;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// The heart of the server: owns the OcEngine and its scheduler threads.
//
// Thread model. One single-thread ScheduledExecutorService runs tickOnce() every tickRateMillis
// (engine.tick() — the engine is engine-thread-only — then the dirty tracker scan, the websocket
// frame push and the forced-save bookkeeping). A second single-thread ScheduledExecutorService
// ("oc-server-save") runs saveOnce() every saveIntervalMillis and does all the persistence IO
// (dirty payloads to Mongo, changed chunk tiles to FTP); the tick thread never touches Mongo or
// FTP, so a slow FTP edge cannot freeze the simulation — a delayed save pass simply consumes a
// bigger snapshot on its next run, and nothing a tick filed is ever dropped. The save thread
// reads only immutable things: the dirty map snapshot (Map.copyOf, never drained — entries stay
// filed until their id leaves the world), the concurrent removal-key set and the loaded-chunk
// snapshot the tick thread re-publishes at every afterTick scan — the dimension's live chunk
// collection is the tick thread's (loaded and evicted inside engine.tick), and iterating it
// from the save thread throws ConcurrentModificationException mid-save. REST threads only touch
// the handoff surface: engine.submit/engine.register/engine.cancelInstruction stage into
// concurrent queues the next tick drains, and reading the observable collections is safe
// everywhere. The two deliberate engine-thread staging points reachable from REST are foreign
// Runnable tasks: player spawn and the FTP-restored tile application (which now also re-stands
// the chunk's persisted entities and buildings from Mongo after the tiles), both scheduled
// through engine.submit so they run at a well defined point.
//
// Data flow. REST command → ownership/payload validation → engine task or instruction via handoff
// queue → engine tick mutates observable collections → dirty tracker listeners serialize payloads
// into the dirty map (Mongo upsert semantics) and change lines into the tick collector → tick end
// groups the lines into entity-update frames and pushes them through the event bus → the save
// pass snapshots the dirty map, drains the removal keys and archives the tiles whose content no
// longer matches.
//
// Frame formats (JSON, pushed per subscribed session):
// - {"event":"entity-update","changes":[{...}],"tick":n} — change line shape documented on
//   OcServerTickCollectorService (entities carry the four component summary slots
//   factory/carrier/inventories/builder, buildings their two factory/inventories slots); truncated
//   to snapshotBatchSize lines per frame, the remainder rides the next tick.
// - {"event":"chunk","dimensionId":n,"x":cx,"y":cy} — first time a chunk is observed.
// - {"event":"portal-update","id":n,"typeName":..,"kind":"add|set|remove","dimensionId":n,
//   "x":tx,"y":ty,"destinationDimensionId":n|null,"destinationX":n|null,"destinationY":n|null} —
//   one frame per placed portal placement/destination change (OcServerApiPortal's field names).
// - {"event":"instruction-update","name":..,"state":"registered"|"cancelled"}.
// - {"event":"snapshot","dimensionId":n,"tick":n,"entities":[OcServerApiEntity...]} — the immediate
//   answer to a subscribe frame (sent by the event bus through the snapshot supplier); the
//   entity list covers the dimension's loaded chunks only.
// - {"event":"order-update","hostKind":..,"hostId":n,"current":{..}|null,"progress":"..",
//   "fraction":..,"state":..,"pending":n} — one frame per order queue whose executing order changed, or
//   whose progress moved on the throttle stride; the frame shape is documented on
//   OcServerOrderFrameService.
// - {"event":"bullets","dimensionId":n,"tick":n,"bullets":[OcServerApiBullet...]} — the full live
//   bullet set of the dimension, once per tick while it has any (plus an empty frame repeated
//   for a short window after the last one dies, so a clearing frame skipped by a busy socket
//   round cannot leave a ghost bullet on the client). Bullets are never persisted and never ride
//   entity-changed or the subscription snapshot.
//
// Id translation. The engine mints instance ids "i<n>" while the API DTOs and commands carry
// numeric ids; the mapping is bijective (strip/prefix "i").
//
// Dimension ids. The API dimension id is the engine dimension's ordinal in the flattened
// dimension list of the default map — stable for the single-map server.
//
// Content. The server ships no game content of its own: the player entity, the warehouse and
// the goods pair are engine built-ins (OcEngine#init registers them), and the rest of the
// entity/building/recipe/item types come from the content plugins the property component lists
// (which enrich the built-ins rather than replace them). The terrain palette is server-owned
// (OcServerTilePaletteService, the codec and chunk view contract), so a server without plugins
// still boots, still simulates terrain, and still hands every player its built-in opening base.
@Slf4j
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerEngineService implements InitializingBean, DisposableBean, OcServerDirtyTrackerService.OcServerEntityConverter {

    // The entity type name every player's unit instantiates from; the type is engine built-in
    // content (registered by init()), so the name delegates to the engine constant. Plugins may
    // enrich the built-in, but the identity is the engine's.
    public static final String PLAYER_ENTITY_KEY = OcEngine.PLAYER_ENTITY_KEY;

    // The creative mode avatar's type name, the engine's second player body (invulnerable,
    // bottomless bag, builder arm, one-hit strike turret). A body standing under this key IS a
    // player's avatar: every avatar recognition in this service accepts both player keys.
    public static final String CREATIVE_PLAYER_ENTITY_KEY = OcEngine.CREATIVE_PLAYER_ENTITY_KEY;

    // The bullets frame: event name, row-list field, the row cap per dimension and how many
    // empty frames a dimension sends after its last bullet died. The frame is the full live set
    // (the client replaces its bullet table with it), so it is sent every tick while bullets
    // exist; the cap keeps a pathological fight from broadcasting a huge payload at 10 Hz (the
    // remaining bullets reappear as the first ones die). The trailing empty frames repeat the
    // clear: a target's death pushes an entity-changed frame in the same tick, and the event bus
    // can skip one of two frames racing for the same session — a single lost empty frame would
    // otherwise leave a frozen ghost bullet on the client until the next subscription.
    public static final String BULLETS_EVENT = "bullets";
    public static final String BULLETS_FIELD = "bullets";
    public static final int BULLET_FRAME_CAP = 512;
    public static final int BULLET_CLEAR_FRAMES = 10;

    // The opening base goods stocked into the built-in warehouse's floor on first spawn.
    public static final long OPENING_ORE_AMOUNT = 50L;
    public static final long OPENING_INGOT_AMOUNT = 20L;

    // The opening base search window around the map origin, in tiles.
    public static final int OPENING_BASE_RADIUS = 1000;

    // The terrain generation scheme version this server builds chunks with (the noise
    // generator's height field, band table and variant mapping). It rides the chunk meta next
    // to the seed, and unloadedChunkView serves only archives matching both — bumping it
    // invalidates every archive of the old scheme at once. Version 1 was the single noise
    // threshold scheme; version 2 is the multi noise height map with sea level bands and
    // variety bits. Version 3 exists because version-2 archives were written through the
    // transposed tile apply for a window: every restore re- mirrored freshly generated
    // ground into the save pass, so the archived fields are diagonal mirrors of the true
    // generator output — consistent per chunk, but seamed against any freshly generated
    // neighbor and tile-gate wrong for builds (grass stamped where the generator puts hill).
    public static final long CHUNK_GENERATION_VERSION = 3L;

    // The per-inventory item entry cap of the entity component summary; more entries truncate
    // the list and set the truncated flag instead of bloating every pushed row.
    public static final int INVENTORY_ITEMS_CAP = 8;

    // The entity-changed frame's id cap per cycle: a spike beyond it stays filed in the tracker
    // and re-reports next cycle (the client pull is idempotent, a late report only delays).
    private static final int DETAIL_CHANGED_FRAME_CAP = 256;

    // The entity-changed frame's id cap and the batch by-id pull's cap are the same number on
    // purpose: one frame's ids always fit one GET /public/oc/entity?ids= request.
    public static final int ENTITY_VIEWS_BATCH_CAP = DETAIL_CHANGED_FRAME_CAP;

    // Expansion budget of the command-time reachability pre-check (MOVE / ATTACK_MOVE). Small
    // on purpose — the check runs synchronously on a REST thread: a sealed goal within a few
    // thousand nodes is provably rejected, anything bigger answers inconclusive and the order
    // is accepted with the movement system's progress windows as the backstop (a false
    // "unreachable" on a long legitimate detour is the worse failure — the planner's own
    // production budget is an order of magnitude larger for exactly that reason).
    private static final int MOVE_PRECHECK_EXPANSIONS = 8192;

    @NonNull
    private OcEngine engine;

    @NonNull
    private OcServerApiWorldDao worldDao;

    @NonNull
    private OcServerApiEntityDao entityDao;

    @NonNull
    private OcServerApiBuildingDao buildingDao;

    @NonNull
    private OcServerApiPortalDocDao portalDao;

    @NonNull
    private OcServerApiInstructionDao instructionDao;

    @NonNull
    private OcServerFtpChunkDao chunkDao;

    @NonNull
    private OcServerTilePaletteService tilePaletteService;

    @NonNull
    private OcServerDirtyTrackerService dirtyTracker;

    @NonNull
    private OcServerTickCollectorService tickCollector;

    @NonNull
    private OcServerOrderFrameService orderFrameService;

    @NonNull
    private OcServerEventBusService eventBusService;

    @NonNull
    private OcServerPropertyComponent ocServerPropertyComponent;

    // Engine instance api id to owning player id; populated at player spawn.
    @NonNull
    private Map<@NonNull Long, @NonNull Long> entityOwners = new ConcurrentHashMap<>();

    // Boarded passenger api id to the carrier host api id while the passenger rides. The scan
    // files a removal key for a boarded body (it left every chunk), which must not cost it its
    // ownership claim: the claim is what lets the player command it again after debark. A truly
    // gone host releases its riders' claims (the engine drops a destroyed vehicle's cargo); a
    // body back in the world drops its stale entry.
    @NonNull
    private Map<@NonNull Long, @NonNull Long> carriedPassengerHosts = new ConcurrentHashMap<>();

    // Inventory component api id to owning player id; populated when a host's claim covers its
    // components (opening base spawn, claim()). The TRANSFER/LOAD/INSTRUCTION_SET source gate
    // validates straight off this map — inventories carry no back reference to a host player,
    // so the claim is registered per component instead of derived per command.
    @NonNull
    private Map<@NonNull Long, @NonNull Long> inventoryOwners = new ConcurrentHashMap<>();

    // Anchor key ("dimensionId:x:y") to the issuing player of a BUILD order that has not stood
    // its building yet. Buildings carry no owner, so the claim is anchored on the site: the tick
    // the building lands there claims its inventories for the builder, and the TRANSFER source
    // gate answers for the smelter or mine the player raised.
    @NonNull
    private final Map<@NonNull String, @NonNull Long> pendingBuildClaims = new ConcurrentHashMap<>();

    // Building api id to owning player id. Buildings without an inventory (a turret post) have
    // no inventory claim to read the owner from, so the owner is tracked per building as well.
    @NonNull
    private final Map<@NonNull Long, @NonNull Long> buildingOwners = new ConcurrentHashMap<>();

    // Live entity api id to the entity document it was restored from. A staged load that runs
    // twice for one chunk must not stand a document's unit twice, and neither instance ids nor
    // tiles can tell the duplicates apart: ids re-mint on every instantiation, and units stack
    // freely (every trained unit spawns on the same few tiles by its factory). The document is
    // the identity: a document with a live restored instance is already restored.
    @NonNull
    private final Map<@NonNull Long, @NonNull Long> restoredEntityDocOf = new ConcurrentHashMap<>();

    // Documents a restore consumed: their instances were re-minted under new ids and get
    // re-saved under those, so the old documents are orphans. Left alone they re-restore on
    // every restart and double the population each time. Deleted one save pass later than the
    // collection (the re-saved replacements exist by then), hence the two generations.
    // The chunks restage at one restore IO per tick.

    // Restore backoff: a chunk whose restore IO failed (FTP down, Mongo down) is retried after
    // a delay that doubles per consecutive failure instead of at full price every few ticks —
    // the old sweep dropped the chunk back into the candidate set on failure, which turned a
    // dead FTP edge into a whole-price retry storm. Success clears the count.
    public static final int RESTORE_BACKOFF_START_TICKS = 10;
    public static final int RESTORE_BACKOFF_MAX_TICKS = 600;

    // How many full-price restore IOs (FTP read plus the Mongo population queries) the engine
    // service may run per tick, shared by the chunk sweep and the grounding site loads. The
    // sweep scans every tick but spends the budget on one chunk; the rest of the queue simply
    // continues next tick instead of staging a whole sweep's worth of IO inside one.
    public static final int RESTORE_IO_BUDGET_PER_TICK = 1;

    // Per-chunk restore failure bookkeeping, keyed "dimensionId:x:y". failures drives the
    // exponential backoff; retryAfterTick is the engine tick the chunk becomes eligible again.
    @NonNull
    private final Map<@NonNull String, @NonNull Integer> chunkRestoreFailures = new ConcurrentHashMap<>();
    @NonNull
    private final Map<@NonNull String, @NonNull Long> chunkRestoreRetryAfterTick = new ConcurrentHashMap<>();

    // The tile indices each loaded chunk was last archived under (weak identity keyed like the
    // restore sets: an evicted chunk instance drops its entry). The save pass encodes every
    // loaded chunk's tiles, keeps only the chunks whose indices differ from the cached archive,
    // and writes those to FTP — a world whose terrain did not change costs zero FTP commands.
    // Diffing server-side at save time is the tile change hook: engine content mutates tiles
    // through OcEngineApiChunk.setTile during ticks (and the generator at chunk creation), so a
    // write-path subscription would need a new engine callback per mutation site, while the
    // diff catches every source at once and 4096-entry array compares are pure memory work.
    @NonNull
    private final Map<@NonNull OcEngineChunk, int @NonNull []> archivedTileIndices =
            Collections.synchronizedMap(new java.util.WeakHashMap<>());

    // Minted (or tile-matched) instance api ids whose document must be forced into the dirty
    // map: a restored body re-saves only on its next change, so a host at rest never writes its
    // replacement document and the document it consumed waits forever — every reload re-mints
    // from the stale document and the population grows one generation per cycle. Filled by the
    // engine-thread staged task (the queue is the handoff, no IO there), drained by the tick
    // thread into the dirty map (the converter is a read-only walk, the map is its own).
    @NonNull
    private final java.util.Queue<@NonNull Long> forcedSaveEntityIds = new java.util.concurrent.ConcurrentLinkedQueue<>();
    @NonNull
    private final java.util.Queue<@NonNull Long> forcedSaveBuildingIds = new java.util.concurrent.ConcurrentLinkedQueue<>();

    // One loaded chunk as the save thread may safely see it: the chunk instance plus its
    // dimension and api id, flattened by the tick thread. OcEngineDimension.getLoadedChunks
    // returns the live LinkedHashMap values view and the chunk loading system mutates it inside
    // engine.tick (loads and LRU evictions), so a persistence pass iterating that view dies
    // with ConcurrentModificationException — the save thread therefore only ever iterates this
    // immutable snapshot. Rebuilt by the tick thread at every afterTick scan (and one tick
    // stale at worst); a chunk evicted mid-pass is walked as its detached self, which still
    // archives its valid tiles.
    private record OcServerLoadedChunk(@NonNull OcEngineDimension dimension, long dimensionId,
            @NonNull OcEngineChunk chunk) {
    }

    @NonNull
    private volatile List<@NonNull OcServerLoadedChunk> loadedChunkSnapshot = List.of();

    // How many more empty bullets frames each dimension sends after its last bullet died. A
    // dimension that still carries bullets resets its countdown; a cleared dimension sends one
    // empty frame per tick for BULLET_CLEAR_FRAMES ticks in total so a skipped clearing frame is
    // repeated. A fresh subscriber starts empty, so its first frame is the full live set. Tick
    // thread only (pushFrames runs at the end of tickOnce).
    @NonNull
    private final Map<@NonNull Long, @NonNull Integer> bulletClearCountdown = new HashMap<>();

    // Tile-archive passes that ran to completion. The save pass is Throwable-hardened — a pass
    // interrupted mid-walk logs and waits for the next interval — so the stress test counts
    // completions rather than exceptions: an interrupted pass simply does not increment.
    @NonNull
    private final java.util.concurrent.atomic.AtomicLong completedTileSavePasses = new java.util.concurrent.atomic.AtomicLong();

    // Rebuilds the save-thread chunk snapshot. Tick/scheduler thread only — the caller is the
    // dirty tracker's afterTick scan callback (or the fixture path's own afterTick call), which
    // runs where the chunk collection cannot be concurrently mutated.
    private void refreshLoadedChunkSnapshot() {
        var snapshot = new ArrayList<OcServerLoadedChunk>();

        for (var dimension : engine.dimensions()) {
            long dimensionId = dimensionIdOf(dimension);

            for (var raw : dimension.getLoadedChunks()) {
                if (raw instanceof OcEngineChunk chunk)
                    snapshot.add(new OcServerLoadedChunk(dimension, dimensionId, chunk));
            }
        }

        loadedChunkSnapshot = List.copyOf(snapshot);
    }

    // The per-process restore bookkeeping, keyed by CHUNK COORDINATES ("dimensionId:x:y") —
    // not by chunk instance and never by document state. OcEngineChunk is a mutable @Data type
    // whose hashCode changes as entities come and go, so an instance-keyed hash set silently
    // lost memberships mid-loop (the pinned origin chunk re-restored and re-minted its whole
    // document set every tick, 31 bodies per tick forever), and "needs restore" must never
    // depend on documents either — documents persist forever by design, a consumed-and-deleted
    // document is the healthy end state of a restore. restoredChunks = the chunk completed a
    // restore in this process; restoreRequestedChunks = staged, awaiting its engine-thread
    // task. Coordinate keys make both judgements immune to instance churn and eviction.
    @NonNull
    private final java.util.Set<@NonNull String> restoreRequestedChunks = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @NonNull
    private final java.util.Set<@NonNull String> restoredChunks = java.util.concurrent.ConcurrentHashMap.newKeySet();

    // Live building api id to the building document it was restored from (the building twin
    // of restoredEntityDocOf).
    @NonNull
    private final Map<@NonNull Long, @NonNull Long> restoredBuildingDocOf = new ConcurrentHashMap<>();

    @NonNull
    private final java.util.Set<@NonNull Long> staleEntityDocs = ConcurrentHashMap.newKeySet();
    @NonNull
    private final java.util.Set<@NonNull Long> staleBuildingDocs = ConcurrentHashMap.newKeySet();
    @NonNull
    private final java.util.Set<@NonNull Long> staleEntityDocsReady = ConcurrentHashMap.newKeySet();
    @NonNull
    private final java.util.Set<@NonNull Long> staleBuildingDocsReady = ConcurrentHashMap.newKeySet();

    // Grounding handshake: player id to base site request, split by whether the site chunk still
    // has to be loaded and restored (requests) or already has been (loaded). The grounding task
    // runs on the engine thread where no IO is allowed, so a task that meets an unloaded site
    // chunk parks itself here; the scheduler thread (the one that also runs the persistence pass)
    // loads and restores the chunk and stages the task again, which then finds the warehouse
    // the last session left standing and reuses it instead of minting a twin with fresh supplies.
    // The request carries the player record's persisted avatar document id: a re-grounding mints
    // a fresh body (the avatar is never instance-restored), and without consuming the persisted
    // document its doc would outlive the body — one orphaned player doc per restart, growing.
    @NonNull
    private final Map<@NonNull Long, @NonNull OcServerGroundingRequest> groundingRequests = new ConcurrentHashMap<>();
    @NonNull
    private final java.util.Set<@NonNull Long> groundingLoaded = ConcurrentHashMap.newKeySet();

    // One parked grounding request: the base site, the stale avatar document id the fresh body
    // consumes (null when the record never persisted one) and the record's creative flag — the
    // fresh body mints as the type the player document names.
    private record OcServerGroundingRequest(@NonNull long @NonNull [] site,
            @Nullable Long avatarDocIdToConsume, boolean creative) {
    }

    // Host api id (entity or building) to the inventory api ids claimed alongside it; the cleanup
    // index that lets a host removal drop its inventories' claims without a world scan. The maps
    // are in-memory only, mirroring the engine instances they describe (a restart resets both).
    @NonNull
    private Map<@NonNull Long, @NonNull List<@NonNull Long>> hostInventories = new ConcurrentHashMap<>();

    // Instruction name to owning player id; in-memory, re-derivable from the persisted docs.
    @NonNull
    private Map<@NonNull String, @NonNull Long> instructionOwners = new ConcurrentHashMap<>();

    // Players with an opening base task already staged, so double calls do not double stage.
    @NonNull
    private Set<@NonNull Long> openingBaseStaging = ConcurrentHashMap.newKeySet();

    private ScheduledExecutorService scheduler;

    // The persistence pass's own thread ("oc-server-save"): the only thread that touches Mongo
    // or FTP after boot. Separate from the tick scheduler on purpose — saveOnce used to share
    // the tick thread, and one FTP pass over every loaded chunk froze the simulation for tens
    // of seconds each save interval.
    private ScheduledExecutorService saveScheduler;

    @Override
    public void afterPropertiesSet() {
        dirtyTracker.setConverter(this);
        // The scan callback publishes the save thread's loaded-chunk snapshot at the end of
        // every afterTick (see the snapshot record): the persistence thread must never iterate
        // the dimension's live chunk collection — that is what a ConcurrentModificationException
        // mid-save was made of.
        dirtyTracker.setChunkScanCallback(this::refreshLoadedChunkSnapshot);

        // The engine bean already ran init() (and installed the content plugins); this call is
        // idempotent and keeps the fixture path (which constructs the service directly) working.
        engine.init();

        // Re-source the palette's surface table onto the live dimension generator's tiles: the
        // plugins enrich those instances after the palette's throwaway-generator copies were
        // made, and restored archives must carry the same tags (buildable) as live ground.
        tilePaletteService.bindLiveTiles(
                engine.dimensions().get(0).getGenerator().getSpawnPalette());

        var world = worldDao.findById(ocServerPropertyComponent.getWorldId())
                .orElse(null);

        if (world == null) {
            world = new OcServerApiWorld();
            world.setId(ocServerPropertyComponent.getWorldId());
            world.setSeed(engine.getSeed());
            world.setCreationTime(System.currentTimeMillis());
            world.setContentVersion(1);
            worldDao.save(world);
            log.info("Created the default world document with seed {}", world.getSeed());
        }

        restoreInstructions();

        // The placed gates are dimension level objects: no chunk restore ever brings them back,
        // so the service stands them up itself — but not here. The content types a gate
        // document names are registered by the engine's init(), and a launcher may install its
        // plugin after the context (hence after this method) finished booting; a restore run now
        // finds no portal type and skips every document. The first tick that sees the portal
        // registry fed runs it instead (restorePortalsWhenTyped), which is also before the
        // tracker's first scan, so the gates are filed as adds either way.
        portalsTyped = false;

        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            var thread = new Thread(runnable, "oc-server-engine");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleAtFixedRate(this::tickOnce, ocServerPropertyComponent.getTickRateMillis(),
                ocServerPropertyComponent.getTickRateMillis(), TimeUnit.MILLISECONDS);

        saveScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            var thread = new Thread(runnable, "oc-server-save");
            thread.setDaemon(true);
            return thread;
        });
        saveScheduler.scheduleAtFixedRate(this::saveOnce, ocServerPropertyComponent.getSaveIntervalMillis(),
                ocServerPropertyComponent.getSaveIntervalMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public void destroy() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }

        // Flush the dirty snapshot through the save thread itself, capped at ten seconds:
        // whatever the last ticks filed must reach Mongo before the context dies, but a hung
        // FTP edge must not block the shutdown forever. The periodic pass stops first, so the
        // final pass cannot interleave with one.
        if (saveScheduler != null) {
            var finalPass = saveScheduler.submit(this::saveOnce);
            saveScheduler.shutdown();
            try {
                finalPass.get(10L, TimeUnit.SECONDS);
            } catch (@NonNull InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (@NonNull Exception e) {
                log.warn("The final save pass did not finish cleanly", e);
            } finally {
                saveScheduler.shutdownNow();
            }
        }

        dirtyTracker.close();
    }

    // One simulation tick plus the push scan; scheduler thread only.
    // Throwable-hardened: ScheduledExecutorService silently cancels every future execution of a
    // periodic task the moment one run throws, so a single unchecked Error escaping anything in
    // the tick used to freeze the whole simulation with zero log output (the staged opening-base
    // spawn died exactly this way and took the ticks, the dirty pushes and the saves with it).
    // Log and keep scheduling instead.
    // The ticks completed over the last second (ticks per second), measured — not the configured
    // rate: a tick that overruns (a restore, a wide A* search) shows here as the number dropping
    // under 10. The timestamps of the recent ticks are kept in a small ring; the count is taken
    // over the window on demand. Written on the tick thread, read by REST threads: a long ring
    // slot written whole is race-free enough for a display figure.
    @NonNull
    private final long[] recentTickNanos = new long[TPS_WINDOW_MAX_TICKS];

    // The window the TPS is counted over, and a ceiling on the ticks it can hold (a tick rate
    // faster than 1 ms is not a thing, so the window never overflows the ring).
    private static final long TPS_WINDOW_NANOS = 1_000_000_000L;
    private static final int TPS_WINDOW_MAX_TICKS = 1024;
    private int recentTickCursor;

    // The measured ticks per second over the last second (0 before the first tick).
    public double getTps() {
        long now = System.nanoTime();
        int counted = 0;

        for (long stamped : recentTickNanos) {
            if (stamped != 0L && now - stamped <= TPS_WINDOW_NANOS)
                counted++;
        }
        return counted;
    }

    private void stampTick() {
        recentTickNanos[recentTickCursor] = System.nanoTime();
        recentTickCursor = (recentTickCursor + 1) % recentTickNanos.length;
    }

    public void tickOnce() {
        try {
            stampTick();
            restorePortalsWhenTyped();
            engine.tick();
            claimBuiltBuildings();
            serveGroundingRequests();
            restoreEngineLoadedChunks();
            dirtyTracker.afterTick(engine);
            releaseClaimsOfTrulyGone();
            flushRestoredSaves();
            orderFrameService.afterTick(engine);
            pushFrames();
        } catch (@NonNull Throwable t) {
            log.error("Engine tick failed; the simulation keeps ticking", t);
        }
    }

    // Releases the ownership claims of a removal key whose host is really gone. Runs on the
    // tick thread right after the scan that filed the keys, because the decision needs a
    // live-world walk (resolveEntity) and the persistence thread must not iterate the engine's
    // collections at all. The claim is in-memory session state — releasing it here instead of
    // at delete time only moves it a save interval earlier; only the document deletion itself
    // still waits for the save pass.
    private void releaseClaimsOfTrulyGone() {
        for (var key : dirtyTracker.getRemovals()) {
            if (key.startsWith("entity:")) {
                long id = Long.parseLong(key.substring("entity:".length()));

                // A removal key is also how a body leaving its chunk books the move (a chunk
                // crossing, a portal). The instance is still alive elsewhere under the same
                // id, so only a body that is really gone gives its claim up — the avatar
                // carries no issuer and could never re-claim, which used to leave the player
                // unable to command their own unit after one portal crossing.
                if (resolveEntity(id) != null) {
                    // Alive in the world again (a chunk crossing, a portal, a debarked rider):
                    // the claim stays, and no stale "aboard" entry survives.
                    carriedPassengerHosts.remove(id);
                    continue;
                }
                // Only a body that itself carries a claim needs the carrier walk: an unowned
                // body (a wild hostile, an orphan) can hold no passenger claim either.
                if (entityOwners.containsKey(id) || hostInventories.containsKey(id)) {
                    var host = carrierHostOf(id);
                    if (host != null) {
                        // A boarded passenger is out of every chunk but still alive inside the
                        // carrier: hold its claim so the player can command it again after
                        // debark. The host's own removal releases it if the vehicle is destroyed
                        // first.
                        carriedPassengerHosts.put(id, host);
                        continue;
                    }
                }
                releaseCarriedPassengers(id);
                releaseClaims(id);
                carriedPassengerHosts.remove(id);
            } else if (key.startsWith("building:")) {
                long id = Long.parseLong(key.substring("building:".length()));
                releaseCarriedPassengers(id);
                releaseClaims(id);
            }
        }
    }

    // The carrier host (api id) a boarded passenger rides inside, or null when the body is not
    // aboard any live carrier. The host stands in a loaded chunk, so walking the loaded chunks
    // finds it; buildings own carriers too and are checked the same way.
    @Nullable
    private Long carrierHostOf(long apiEntityId) {
        var engineId = engineId(apiEntityId);
        return walkLoadedChunks(chunk -> {
            for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                if (carriesPassenger(entity.getCarriers(), engineId))
                    return apiId(entity.getId());
            }
            for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                if (carriesPassenger(building.getCarriers(), engineId))
                    return apiId(building.getId());
            }
            return null;
        });
    }

    private static boolean carriesPassenger(
            @NonNull List<? extends @NonNull OcEngineApiCarrierInstance> carriers,
            @NonNull String engineId) {
        for (var raw : carriers) {
            if (!(raw instanceof OcEngineCarrierInstance carrier))
                continue;
            for (var passenger : carrier.getEntities()) {
                if (engineId.equals(passenger.getId()))
                    return true;
            }
        }
        return false;
    }

    // A host that is truly gone takes its boarded passengers with it (the engine drops a
    // destroyed vehicle's cargo), so their claims go too — recursively, for a truck carried by
    // a truck. A rider that already came back into the world keeps its claim and only loses its
    // stale entry.
    private void releaseCarriedPassengers(long hostApiId) {
        var riders = new ArrayList<Long>();
        var stale = new ArrayList<Long>();

        for (var entry : carriedPassengerHosts.entrySet()) {
            if (entry.getValue().longValue() != hostApiId)
                continue;
            if (resolveEntity(entry.getKey()) == null)
                riders.add(entry.getKey());
            else
                stale.add(entry.getKey());
        }
        for (long rider : stale)
            carriedPassengerHosts.remove(rider);
        for (long rider : riders) {
            carriedPassengerHosts.remove(rider);
            releaseClaims(rider);
            releaseCarriedPassengers(rider);
        }
    }

    // Drains the forced-save queues into the dirty map (see the queues: ConcurrentLinkedQueue,
    // lossless — entries enter only at restore/consumption registration, so the volume is
    // small). Tick thread, because the conversion walks the live world. The injected payload
    // stays filed in the never-drained dirty map, so every save pass snapshots it until Mongo
    // holds the document — a save thread that runs late, or any number of passes in between,
    // cannot lose it, which is what makes the consumed-document deletion safe to rely on.
    private void flushRestoredSaves() {
        Long apiId;

        while ((apiId = forcedSaveEntityIds.poll()) != null) {
            var instance = resolveEntity(apiId);

            if (instance != null)
                dirtyTracker.getDirty().put("entity:" + apiId, entityDoc(instance));
        }

        while ((apiId = forcedSaveBuildingIds.poll()) != null) {
            var building = resolveBuilding(apiId);

            if (building != null)
                dirtyTracker.getDirty().put("building:" + apiId, buildingDoc(building));
        }
    }

    // One persistence pass; save thread only (the tick thread never reaches Mongo or FTP, and
    // this thread never walks the engine's collections — the live chunk view and the entity
    // lists belong to the tick thread, and iterating them from here is exactly what a
    // ConcurrentModificationException mid-save was made of). Throwable-hardened for the same
    // reason as tickOnce: a failed pass must not silently cancel every future save.
    public void saveOnce() {
        try {
            // Removals first: an entity that moved between chunks this tick is deleted from its old
            // chunk bookkeeping and then re-saved through the dirty payload of its new one. The
            // ownership claims the removal releases are decided on the tick thread
            // (releaseClaimsOfTrulyGone) — the deletion itself stays here. The drain is per
            // element through the concurrent set's own iterator, so a key filed while this pass
            // runs is never swallowed and is deleted on the next one.
            for (var key : dirtyTracker.drainRemovals()) {
                if (key.startsWith("entity:")) {
                    long id = Long.parseLong(key.substring("entity:".length()));
                    entityDao.deleteById(id);
                } else if (key.startsWith("building:")) {
                    long id = Long.parseLong(key.substring("building:".length()));
                    buildingDao.deleteById(id);
                } else if (key.startsWith("portal:")) {
                    long id = Long.parseLong(key.substring("portal:".length()));
                    portalDao.deleteById(id);
                }
            }

            // The dirty map is the tick thread's container and is never drained: this pass
            // reads it as an immutable snapshot (Map.copyOf over the concurrent map) and
            // re-saves idempotently. Every entry stays filed until its id leaves the world (the
            // tracker's own reconciliation drops it), so a pass that runs late — or a run of
            // late passes — still carries and writes what any earlier tick filed; the cost is
            // one map copy per pass and re-saves of unchanged entries.
            saveDocs(Map.copyOf(dirtyTracker.getDirty()));

            // Orphaned documents of a restore go once their replacements are on disk: a restored
            // body only re-saves under its re-minted id once it changes, so a document whose
            // replacement has not been written yet stays (otherwise the next restart would
            // restore a garrison that lost every unit that stood still).
            deleteReplacedDocs(staleEntityDocsReady, restoredEntityDocOf, entityDao);
            deleteReplacedDocs(staleBuildingDocsReady, restoredBuildingDocOf, buildingDao);
            deleteReplacedDocs(stalePortalDocsReady, restoredPortalDocOf, portalDao);
            stalePortalDocsReady.addAll(stalePortalDocs);
            stalePortalDocs.clear();
            staleEntityDocsReady.addAll(staleEntityDocs);
            staleBuildingDocsReady.addAll(staleBuildingDocs);
            staleEntityDocs.clear();
            staleBuildingDocs.clear();

            saveDirtyChunkTiles();
        } catch (@NonNull Throwable t) {
            log.error("Periodic save failed; the next pass retries", t);
        }
    }

    // The Mongo half of the snapshot: upsert every dirty document under its key's namespace.
    private void saveDocs(@NonNull Map<@NonNull String, @NonNull Object> docs) {
        for (var entry : docs.entrySet()) {
            if (entry.getKey().startsWith("entity:"))
                entityDao.save((OcServerApiEntity) entry.getValue());
            else if (entry.getKey().startsWith("building:"))
                buildingDao.save((OcServerApiBuilding) entry.getValue());
            else if (entry.getKey().startsWith("portal:"))
                portalDao.save((OcServerApiPortalDoc) entry.getValue());
        }
    }

    // The FTP half of the save pass: only the chunks whose tiles no longer match the last
    // archive, walked off the tick thread's immutable chunk snapshot (never the live view).
    // The indices diff doubles as the tile change detector (see archivedTileIndices), so an
    // untouched world sends zero FTP commands per pass — the old loop re-wrote every loaded
    // chunk's archive each interval, roughly eight serial FTP commands each, which was the
    // save freeze's second half.
    private void saveDirtyChunkTiles() {
        var tileNames = tilePaletteService.getTileNames();

        for (var loaded : loadedChunkSnapshot) {
            var chunk = loaded.chunk();
            var indices = OcServerChunkCodec.indicesOf(tileTypesOf(chunk), tileNames);
            var archived = archivedTileIndices.get(chunk);

            if (archived != null && Arrays.equals(archived, indices))
                continue;

            chunkDao.save(chunkMeta(loaded.dimensionId(), chunk.getX(), chunk.getY()),
                    OcServerChunkCodec.encode(OcEngineApiChunk.DEFAULT_WIDTH,
                            OcEngineApiChunk.DEFAULT_HEIGHT, indices));
            archivedTileIndices.put(chunk, indices);
        }

        completedTileSavePasses.incrementAndGet();
    }

    private void pushFrames() {
        // Trained units carry the issuing player on the instance (no spawn task claims them):
        // their first sight registers the ownership every command requires. The hook lived on
        // the retired entity-update add lines; the first-seen ids own it now.
        for (var id : dirtyTracker.drainFirstSeenEntityIds()) {
            var instance = resolveEntity(id);
            if (instance == null || instance.getIssuedBy() == null
                    || entityOwners.containsKey(id)) {
                continue;
            }
            try {
                claim(id, Long.parseLong(instance.getIssuedBy()));
            } catch (@NonNull NumberFormatException ignored) {
                // A foreign issuer string is not a player id; the unit stays unclaimed.
            }
        }

        // The entity-changed frame: every id whose clients must re-pull the full row — detail
        // changes (the component slots plus health/shield) AND position/facing changes (there
        // is no movement frame any more: the client pulls the absolute rows in one batch per
        // frame, see entityViewsById) — plus the cycle's removals. Broadcast; each list
        // empty-omitted, the frame only sent when either carries ids. Caps live in the
        // tracker's drains: a spike truncates and the overflow re-reports next cycle (the
        // client pull is idempotent).
        var detailChangedIds = dirtyTracker.drainDetailChangedEntityIds(DETAIL_CHANGED_FRAME_CAP);
        var removedIds = dirtyTracker.drainRemovedIds(DETAIL_CHANGED_FRAME_CAP);
        if (!detailChangedIds.isEmpty() || !removedIds.isEmpty()) {
            var frame = new LinkedHashMap<String, Object>();
            frame.put("event", "entity-changed");
            frame.put("ids", detailChangedIds);
            frame.put("removed", removedIds);
            eventBusService.push(List.of(), frame);
        }

        pushBulletFrames();

        for (var frame : tickCollector.drainBroadcastFrames()) {
            eventBusService.push(List.of(), frame);
        }

        // The order-update frames: one frame per changed/throttled queue, each routed to its own
        // dimension's subscribers.
        for (var orderFrame : orderFrameService.drainFrames()) {
            eventBusService.push(List.of(orderFrame.dimensionId()), orderFrame.frame());
        }
    }

    // The bullets frame: every live bullet of each dimension that has any, as the full set once
    // per tick and routed to that dimension's subscribers. Bullets spawn and die in the hundreds
    // and are never persisted, so they get their own volatile stream instead of being diffed into
    // entity-changed; the client replaces its bullet table with each frame and dead-reckons
    // between ticks from the row's speed and rotation.
    private void pushBulletFrames() {
        var live = new LinkedHashMap<@NonNull Long, List<@NonNull OcServerApiBullet>>();

        for (var dimension : engine.dimensions()) {
            long dimensionId = dimensionIdOf(dimension);
            List<OcServerApiBullet> rows = null;

            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                for (var bullet : OcEngineChunkAccess.bulletsIn(chunk)) {
                    if (rows == null)
                        rows = new ArrayList<>();

                    if (rows.size() < BULLET_FRAME_CAP)
                        rows.add(bulletRow(dimensionId, bullet));
                }
            }

            if (rows != null)
                live.put(dimensionId, rows);
        }

        var dimensions = new LinkedHashSet<@NonNull Long>(live.keySet());
        dimensions.addAll(bulletClearCountdown.keySet());

        for (var dimensionId : dimensions) {
            var frame = new LinkedHashMap<String, Object>();
            frame.put("event", BULLETS_EVENT);
            frame.put("dimensionId", dimensionId);
            frame.put("tick", engine.getTick());
            frame.put(BULLETS_FIELD, live.getOrDefault(dimensionId, List.of()));
            eventBusService.push(List.of(dimensionId), frame);
        }

        // A dimension with live bullets arms the clear countdown for when they die; a dimension
        // that just went empty keeps sending one empty frame per tick until the countdown runs
        // out (BULLET_CLEAR_FRAMES empties in total, this tick included).
        var nextCountdown = new HashMap<@NonNull Long, @NonNull Integer>();
        for (var dimensionId : dimensions) {
            int remaining = live.containsKey(dimensionId)
                    ? BULLET_CLEAR_FRAMES
                    : bulletClearCountdown.getOrDefault(dimensionId, BULLET_CLEAR_FRAMES) - 1;
            if (remaining > 0)
                nextCountdown.put(dimensionId, remaining);
        }
        bulletClearCountdown.clear();
        bulletClearCountdown.putAll(nextCountdown);
    }

    // One live bullet row: absolute tick state at the wire precision (position 3 decimals,
    // rotation 4) plus the type's speed, the client's dead-reckoning step. The team is the
    // shooter camp stamped at fire time.
    @NonNull
    private OcServerApiBullet bulletRow(long dimensionId,
            @NonNull OcEngineBulletInstance bullet) {
        var row = new OcServerApiBullet();
        row.setId(apiId(bullet.getId()));
        row.setTypeName(bullet.getType().getNameKey());
        row.setDimensionId(dimensionId);
        row.setX(wireRound(bullet.getX(), 3));
        row.setY(wireRound(bullet.getY(), 3));
        row.setRotation(wireRound(bullet.getRotation(), 4));
        row.setSpeed(wireRound(bullet.getType().getSpeed(), 3));
        row.setTeam(bullet.getTeam().getNameKey());
        return row;
    }

    private static double wireRound(double value, int decimals) {
        double factor = Math.pow(10d, decimals);
        return Math.round(value * factor) / factor;
    }

    private void restoreInstructions() {
        for (var doc : instructionDao.findAll()) {
            try {
                engine.register(restoreInstruction(doc));
                log.info("Restored the persisted instruction '{}'", doc.getName());
            } catch (@NonNull RuntimeException e) {
                // The engine instances the instruction references come back through the chunk load
                // restore, which runs per chunk when its tiles arrive — at boot nothing is loaded
                // yet, so an instruction whose inventories sit in an unloaded chunk is skipped
                // here and re-registered by its owner with INSTRUCTION_SET.
                log.warn("Skipped the persisted instruction '{}' ({}): {}", doc.getName(),
                        doc.getSourceInventoryId(), e.getMessage());
            }
        }
    }

    // Translates a persisted instruction document back into a standing engine instruction.
    @NonNull
    public OcEngineLogisticInstruction restoreInstruction(@NonNull OcServerApiInstruction doc) {
        var source = resolveInventory(doc.getSourceInventoryId());
        var target = resolveInventory(doc.getTargetInventoryId());

        if (source == null || target == null)
            throw new IllegalStateException("the instruction's inventories are not loaded");

        // The full lifecycle constructor keeps the persisted loops/intervalTicks alive across the
        // restart; pre-lifecycle documents default to 0/0 (unlimited, unthrottled).
        var instruction = new OcEngineLogisticInstruction(doc.getName(), (OcEngineInventoryInstance) source,
                (OcEngineInventoryInstance) target,
                OcGggBigIntegerNumber.of(new BigInteger(doc.getAmount())),
                OcEngineApiInstructionMode.fromJson(doc.getMode()),
                doc.getLoops(), doc.getIntervalTicks());

        for (var tagName : doc.getItemWhiteList()) {
            instruction.getEntityWhiteList().add(resolveItemTag(tagName));
        }
        for (var tagName : doc.getItemBlackList()) {
            instruction.getEntityBlackList().add(resolveItemTag(tagName));
        }

        return instruction;
    }

    // ---------- placed portal persistence ----------

    // Live gate api id to the portal document it was restored from (the portal twin of
    // restoredEntityDocOf): instance ids re-mint on every restart, so the restored gate saves
    // under its fresh id and the consumed document is deleted one save pass later — the same
    // two-generation chain the entities use (stalePortalDocs waits one pass behind
    // stalePortalDocsReady).
    @NonNull
    private final Map<@NonNull Long, @NonNull Long> restoredPortalDocOf = new ConcurrentHashMap<>();

    @NonNull
    private final java.util.Set<@NonNull Long> stalePortalDocs = ConcurrentHashMap.newKeySet();

    @NonNull
    private final java.util.Set<@NonNull Long> stalePortalDocsReady = ConcurrentHashMap.newKeySet();

    // False from boot until the first tick finds a registered portal type: that tick stands the
    // persisted gates up (once). Every gate type the documents can name is content, so an
    // empty registry means the plugin is not in yet, not that there is nothing to restore.
    private volatile boolean portalsTyped;

    private void restorePortalsWhenTyped() {
        if (portalsTyped || engine.registryOf(OcEngineApiPortal.class).isEmpty()) {
            return;
        }

        portalsTyped = true;
        restorePortals();
    }

    // Stands every persisted gate back up, then repairs the gate sites that completed into
    // nothing. Runs once, on the tick thread, after the content types are registered. One
    // malformed document never blocks the rest.
    private void restorePortals() {
        for (var doc : portalDao.findAllByOrderByIdAsc()) {
            try {
                restorePortal(doc);
            } catch (@NonNull RuntimeException e) {
                log.warn("Skipped the persisted portal {} ({}): {}", doc.getId(), doc.getTypeName(),
                        e.getMessage());
            }
        }

        var repaired = repairGateSites();
        if (repaired > 0)
            log.info("Re-minted {} gate(s) whose completed gate site had lost its portal", repaired);
    }

    // Stands one portal document back up as a placed gate: type by registry name, anchor tile,
    // destination link and the exact flow budget. Idempotent — a gate already standing on the
    // document's anchor tile IS that document's body (a twice run restore, or a document saved
    // under a re-minted id), and nothing is stood twice. The site rule is deliberately not
    // applied (OcEngineInstances#restorePortal): the standing gate is the record. An unpaired
    // document (no destination) goes back into the engine's pairing queue, so the next built
    // gate pairs with it like it would have before the restart. Returns the gate, or null when
    // a gate already stood there.
    @Nullable
    public OcEnginePortalInstance restorePortal(@NonNull OcServerApiPortalDoc doc) {
        var registered = engine.registryOf(OcEngineApiPortal.class).get(doc.getTypeName());

        if (!(registered instanceof OcEnginePortal type))
            throw new IllegalStateException("the portal type is not registered");

        var dimension = requireDimension(doc.getDimensionId());
        for (var placed : dimension.getPortals()) {
            var location = placed.getLocation();
            if (location != null && location.getX() == doc.getX() && location.getY() == doc.getY())
                return null;
        }

        var instance = OcEngineInstances.restorePortal(engine, dimension, type, doc.getX(), doc.getY());
        instance.setFlow(naturalQuantity(doc.getFlow()));
        var dimensionId = doc.getDestinationDimensionId();
        if (dimensionId != null && doc.getDestinationX() != null && doc.getDestinationY() != null) {
            instance.setDestination(new OcEngineLocation(requireDimension(dimensionId),
                    doc.getDestinationX(), doc.getDestinationY()));
        }

        long apiId = apiId(instance.getId());
        // The id counter restarts with the process, so the re-minted id can equal the document's
        // own: then the document already IS the replacement and there is nothing to consume.
        if (apiId != doc.getId()) {
            restoredPortalDocOf.put(apiId, doc.getId());
            stalePortalDocs.add(doc.getId());
        }
        if (instance.getDestination() == null)
            engine.getOrderProgressSystem().awaitPeer(instance);
        // The replacement document is filed at once: the tracker's scan files the gate as an
        // add anyway, this keeps the chain closed even if the first scan runs late.
        dirtyTracker.getDirty().put("portal:" + apiId, portalDoc(instance));
        log.info("Restored the persisted portal {} ({}) at ({}, {}) in dimension {}",
                apiId, doc.getTypeName(), doc.getX(), doc.getY(), doc.getDimensionId());
        return instance;
    }

    // The gate sites that completed into nothing. A gate build order ends by lifting its site
    // body and spawning the gate — an in-memory object no document used to carry — so a server
    // restart lost the gate while a body of the gate-site TYPE could stay behind as a plain
    // building (a site that was under construction at the stop restores complete, and the
    // refusal branch promotes the body on purpose). Every standing building whose type is a
    // portal-site recipe's output and whose footprint no gate covers is such a leftover: the
    // body is lifted, the gate is re-minted on its anchor through the regular placement rule,
    // the building document goes and the gate waits for a peer. Runs once at boot (the boot
    // thread); returns how many gates were re-minted.
    public int repairGateSites() {
        var siteTypes = new LinkedHashMap<@NonNull String, @NonNull OcEnginePortal>();
        for (var candidate : engine.registryOf(OcEngineApiBuildRecipe.class).values()) {
            if (candidate instanceof OcEngineBuildRecipe recipe && recipe.isPortalSite()
                    && recipe.getPortalType() != null) {
                siteTypes.put(recipe.getOutput().getNameKey(), recipe.getPortalType());
            }
        }
        if (siteTypes.isEmpty())
            return 0;

        int repaired = 0;
        for (var doc : buildingDao.findAll()) {
            var portalType = siteTypes.get(doc.getTypeName());
            if (portalType == null)
                continue;
            try {
                if (repairGateSite(doc, portalType))
                    repaired++;
            } catch (@NonNull RuntimeException e) {
                log.warn("Left the gate site {} at ({}, {}) as a building: {}", doc.getId(),
                        doc.getX(), doc.getY(), e.getMessage());
            }
        }
        return repaired;
    }

    // One leftover gate site: false when a gate already covers the footprint (nothing to do) or
    // the placement rule still refuses the ground (the body is put back and stays a building).
    private boolean repairGateSite(@NonNull OcServerApiBuilding doc,
            @NonNull OcEnginePortal portalType) {
        var dimension = requireDimension(doc.getDimensionId());
        for (var placed : dimension.getPortals()) {
            var location = placed.getLocation();
            if (location != null && location.getDimension() == dimension
                    && Math.abs(location.getX() - doc.getX()) < OcEngineInstances.PORTAL_FOOTPRINT
                    && Math.abs(location.getY() - doc.getY()) < OcEngineInstances.PORTAL_FOOTPRINT)
                return false;
        }

        // Lift the site body first: its tiles are impassable while it stands and the gate's
        // placement rule would refuse its own ground.
        var chunk = dimension.loadChunk(Math.floorDiv(doc.getX(), OcEngineChunk.DEFAULT_WIDTH),
                Math.floorDiv(doc.getY(), OcEngineChunk.DEFAULT_HEIGHT));
        OcEngineBuildingInstance body = null;
        for (var building : List.copyOf(OcEngineChunkAccess.buildingsIn(chunk))) {
            if (building != body && building.getType().getNameKey().equals(doc.getTypeName())
                    && building.getLocation().getX() == doc.getX()
                    && building.getLocation().getY() == doc.getY()) {
                body = building;
                chunk.removeBuilding(building);
            }
        }

        OcEnginePortalInstance gate;
        try {
            gate = OcEngineInstances.spawnPortal(engine, dimension, portalType, doc.getX(), doc.getY());
        } catch (@NonNull IllegalStateException refused) {
            if (body != null)
                chunk.placeBuilding(body);
            return false;
        }

        if (body != null)
            releaseClaims(apiId(body.getId()));
        buildingDao.deleteById(doc.getId());
        engine.getOrderProgressSystem().awaitPeer(gate);
        dirtyTracker.getDirty().put("portal:" + apiId(gate.getId()), portalDoc(gate));
        log.info("Re-minted the gate at ({}, {}) in dimension {} from the completed gate site {}",
                doc.getX(), doc.getY(), doc.getDimensionId(), doc.getId());
        return true;
    }

    // ---------- chunk instance restore ----------

    // The engine thread body of a chunk load, run after the staged tile application: translates
    // the chunk's persisted documents back into live instances, the same document to engine
    // shape restoreInstructions uses for the instruction registry. A reloaded chunk (eviction,
    // restart) keeps its entities and buildings this way; the docs were queried on the view's
    // REST thread and are detached DTOs, so nothing here races a tick.
    //
    // Restore semantics. Restored: type (by registry name), position (anchor/precise),
    // rotation, health, shield and the full inventory contents of every inventory component.
    // Not restored: ownership claims (server side session state, lost on restart by existing
    // semantics), order queues, component runtime state (factory progress, portal destinations,
    // boarded passengers) — the documents carry none of it, matching what the dirty tracker
    // saves. An instance always stands where its document says even if the served tiles
    // disagree (a stale archive was regenerated over the site): placeBuilding and spawn are
    // placement primitives without a ground check, and the next save pass re-archives the
    // tiles the restored world actually stands on. A document that names an unregistered type
    // (content plugin removed, plugin load order changed) or a malformed quantity is skipped
    // with a warning, one bad document never blocks the rest.
    // Restores the chunk's persisted population and returns [entities, buildings, skippedDocs]
    // for the caller's completion mark and summary log.
    private int @NonNull [] restoreChunkInstances(@NonNull OcEngineDimension dimension,
            @NonNull OcEngineChunk chunk,
            @NonNull List<@NonNull OcServerApiEntity> entityDocs,
            @NonNull List<@NonNull OcServerApiBuilding> buildingDocs) {
        int restoredEntities = 0;
        int restoredBuildings = 0;
        int skippedDocs = 0;
        for (var doc : entityDocs) {
            try {
                restoreEntity(dimension, chunk, doc);
                restoredEntities++;
            } catch (@NonNull RuntimeException e) {
                skippedDocs++;
                log.warn("Skipped the persisted entity {} ({}): {}", doc.getId(), doc.getTypeName(),
                        e.getMessage());
            }
        }

        for (var doc : buildingDocs) {
            try {
                restoreBuilding(dimension, chunk, doc);
                restoredBuildings++;
            } catch (@NonNull RuntimeException e) {
                skippedDocs++;
                log.warn("Skipped the persisted building {} ({}): {}", doc.getId(),
                        doc.getTypeName(), e.getMessage());
            }
        }

        return new int[]{restoredEntities, restoredBuildings, skippedDocs};
    }

    // Re-spawns one entity document. The player avatar is skipped: its body is the player supply
    // path's responsibility (stageOpeningBase re-grounds the player), so restoring the document
    // would twin the body. The creative avatar document is skipped the same way — a creative body
    // is also a player avatar, and the re-grounding mints whatever type the player document's
    // creative flag names, consuming the stale doc (deleting it) once the fresh body's own
    // document exists. An already present instance with the same id, or the same type on the
    // same tile (a twice staged load, or a previous reload's instance under a re-minted id) is
    // skipped too — component ids re-mint on every instantiation, so the tile is the stable
    // correspondence.
    private void restoreEntity(@NonNull OcEngineDimension dimension, @NonNull OcEngineChunk chunk,
            @NonNull OcServerApiEntity doc) {
        if (isAvatarTypeName(doc.getTypeName()))
            return;

        var registered = engine.registryOf(OcEngineApiEntity.class).get(doc.getTypeName());

        if (!(registered instanceof OcEngineEntity type))
            throw new IllegalStateException("the entity type is not registered");

        long tileX = (long) Math.floor(doc.getX());
        long tileY = (long) Math.floor(doc.getY());

        // A live instance carrying the document's own id, type and tile IS that document's body:
        // the chunk coordinate query is bounds inclusive, so a body standing on a chunk's edge
        // tile is handed to the neighbor chunk's restore too, and minting from the doc again
        // twins it — two live bodies, and both re-save, which is how the population doubled.
        // Skip without consuming: the doc is current, there is nothing to delete.
        var standing = resolveEntity(doc.getId());

        if (standing != null && standing.getType().getNameKey().equals(doc.getTypeName())
                && (long) Math.floor(standing.getLocation().getX()) == tileX
                && (long) Math.floor(standing.getLocation().getY()) == tileY) {
            return;
        }

        // Document identity, not tile identity: units stack on their factory's spawn tiles, and
        // the former same type same tile rule kept exactly one of a stack and silently dropped
        // the rest on every restart. BUT a pending consumption whose minted body is DEAD must
        // not block the restore: the body can die (chunk eviction, server stop) before its
        // replacement document lands, leaving the registration pending forever — every reload
        // then skipped the doc silently and the entity was gone from the world while its stale
        // document sat in Mongo (the reported data-loss regression). Registrations whose
        // instance is still live keep the dedupe; dead ones are cleared and the document
        // restores a fresh body.
        var liveRegistration = false;
        var deadRegistrations = new ArrayList<Long>();
        for (var registration : restoredEntityDocOf.entrySet()) {
            if (registration.getValue() != doc.getId())
                continue;
            if (resolveEntity(registration.getKey()) != null) {
                liveRegistration = true;
            } else {
                deadRegistrations.add(registration.getKey());
            }
        }
        if (liveRegistration)
            return;
        restoredEntityDocOf.values().removeIf(value -> value == doc.getId());

        var instance = OcEngineInstances.spawn(engine, type, dimension, tileX, tileY);
        instance.setRotation(doc.getRotation());
        instance.setHealth(naturalQuantity(doc.getHealth()));
        instance.setShield(naturalQuantity(doc.getShield()));
        restoreInventories(doc.getInventories(), instance.getInventories());
        // The consumption registers only AFTER the body is fully stood (rotation, health,
        // inventories): a throw mid-restore leaves the document unconsumed, so the save pass
        // never deletes the only record of a body that failed to come back whole.
        restoredEntityDocOf.put(apiId(instance.getId()), doc.getId());
        staleEntityDocs.add(doc.getId());
        // The minted body must land its own document promptly: it only re-saves on its next
        // change, so a body at rest never writes its replacement and the consumed document
        // waits forever (every reload then re-mints from the stale doc). The forced save is
        // what actually closes the consumption chain.
        forcedSaveEntityIds.add(apiId(instance.getId()));
        // The document carries the precise position (the spawn helper snaps to the tile centre);
        // the floored tile above already anchored the instance in this chunk.
        instance.setLocation(new OcEnginePreciseLocation(dimension, doc.getX(), doc.getY()));

        // The persisted claim follows the document onto the re-minted id (component and
        // instance ids are one engine wide sequence, so they never survive a restart).
        if (doc.getOwnerId() != null && !entityOwners.containsKey(apiId(instance.getId())))
            claim(apiId(instance.getId()), doc.getOwnerId());
    }

    // Re-stands one building document on its anchor tile, following the build flow's placement
    // sequence (location first, then the chunk write). Same skip rules as restoreEntity, tile
    // keyed by the anchor coordinates — buildings never move, so the anchor is exact.
    private void restoreBuilding(@NonNull OcEngineDimension dimension,
            @NonNull OcEngineChunk chunk, @NonNull OcServerApiBuilding doc) {
        var registered = engine.registryOf(OcEngineApiBuilding.class).get(doc.getTypeName());

        if (!(registered instanceof OcEngineBuilding type))
            throw new IllegalStateException("the building type is not registered");

        for (var existing : OcEngineChunkAccess.buildingsIn(chunk)) {
            var location = existing.getLocation();

            if (apiId(existing.getId()) == doc.getId()
                    || (existing.getType().getNameKey().equals(doc.getTypeName())
                    && location.getX() == doc.getX() && location.getY() == doc.getY())) {
                claimRestoredBuilding(existing, doc);
                // Restart semantics: a document saved mid-construction restores complete — no
                // builder survives the restart to keep building, and the paid materials are
                // already sunk into the standing body.
                existing.setBuilding(false);
                // A twin document under another id (the tile rule kept one of a pair): the
                // live building is this document's replacement.
                if (apiId(existing.getId()) != doc.getId()) {
                    restoredBuildingDocOf.put(apiId(existing.getId()), doc.getId());
                    staleBuildingDocs.add(doc.getId());
                    // A standing building never changes its payload on its own (a turret post
                    // fires without touching health or floors), so its replacement document is
                    // never written and the consumed doc waits forever — force the save.
                    forcedSaveBuildingIds.add(apiId(existing.getId()));
                }

                return;
            }
        }

        var instance = OcEngineInstances.instantiate(engine, type);
        instance.setLocation(new OcEngineLocation(dimension, doc.getX(), doc.getY()));
        chunk.placeBuilding(instance);
        instance.setHealth(naturalQuantity(doc.getHealth()));
        instance.setShield(naturalQuantity(doc.getShield()));
        restoreInventories(doc.getInventories(), instance.getInventories());
        claimRestoredBuilding(instance, doc);
        // Restart semantics: a mid-construction document restores complete (see above).
        instance.setBuilding(false);
        restoredBuildingDocOf.put(apiId(instance.getId()), doc.getId());
        staleBuildingDocs.add(doc.getId());
        forcedSaveBuildingIds.add(apiId(instance.getId()));
    }

    // Re-registers the ownership claim a building document carries. Component ids re-mint on
    // every instantiation, so the live inventories are claimed under the persisted owner; a
    // document without an owner (or a building whose floors are already claimed by a live
    // build claim) claims nothing.
    private void claimRestoredBuilding(@NonNull OcEngineBuildingInstance building,
            @NonNull OcServerApiBuilding doc) {
        if (doc.getOwnerId() == null || buildingOwner(building) != null)
            return;

        claimBuilding(apiId(building.getId()), doc.getOwnerId(), building);
    }

    // Fills the live inventory components from the document's inventory list, index aligned:
    // component ids re-mint on every instantiation, so the list order — the type's component
    // order, which the converter preserves — is the only stable correspondence. Unknown item
    // names resolve through the registry's placeholder convention (match by name), and a stack
    // beyond the type's capacity stores partially (the access helper's free space rule), both
    // logged rather than fatal so a content change cannot block a floor's neighbors.
    private void restoreInventories(@Nullable List<OcServerApiEntity.Inventory> docs,
            @NonNull List<? extends @NonNull OcEngineApiInventoryInstance> inventories) {
        if (docs == null)
            return;

        int shared = Math.min(docs.size(), inventories.size());

        for (int i = 0; i < shared; i++) {
            var inventory = (OcEngineInventoryInstance) inventories.get(i);

            for (var entry : docs.get(i).getItems()) {
                var wanted = naturalQuantity(entry.getAmount());
                var stored = OcEngineInventoryAccess.put(inventory, resolveItem(entry.getName()),
                        wanted);

                if (stored.compareTo(wanted) < 0)
                    log.warn("Restored {}/{} of {} into the inventory of {} {}: the type's "
                                    + "capacity cannot hold the persisted stock", stored, wanted,
                            entry.getName(), docs.get(i).getId(), inventory.getId());
            }
        }
    }

    // The exact quantity a document's decimal string carries; a malformed or negative value
    // fails the document's restore (the caller logs and skips) instead of spawning a half
    // restored instance at type default values.
    @NonNull
    private OcGggBigIntegerNumber naturalQuantity(@NonNull String decimal) {
        BigInteger value;

        try {
            value = new BigInteger(decimal);
        } catch (@NonNull NumberFormatException e) {
            throw new IllegalStateException("quantity '" + decimal + "' is not a natural number");
        }

        if (value.signum() < 0)
            throw new IllegalStateException("quantity '" + decimal + "' is not a natural number");

        return OcGggBigIntegerNumber.of(value);
    }

    // Validates and translates one command, then hands it to the engine: the order family commands
    // (move, attack move, attack, train, produce, build, load, unload, action, board, debark) are
    // offered straight onto the target instance's order queue — no engine-thread staging needed,
    // the queues are the concurrent-safe handoff surface. TRANSFER and PORTAL keep their staged
    // tasks, the two instruction types keep the instruction registry path. Thread safe: only the
    // handoff surface, the order queues and concurrent maps are touched. Returns the staged engine
    // object — the offered order, the task or the instruction (null for a cancellation) — so
    // callers and tests can see exactly what entered the engine. Throws OcServerCommandRejected
    // with the HTTP status the controller answers with.
    public Object submitCommand(@NonNull OcServerApiCommand command) {
        var issuer = String.valueOf(command.getPlayerId());

        var staged = switch (command.getType()) {
            case MOVE_GROUP -> submitGroupMove(command);
            case MOVE -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var destination = requireDestination(command.getDimensionId(), command.getX(), command.getY());
                requirePassableDestination(destination);
                requireReachableDestination(entity, destination);

                // Tile anchored destination (the movement system steers to the tile centre): the
                // double payload floors into the OcEngineLocation tile. The player's move has no
                // timeout — the engine's stall budget terminates a walk that cannot close
                // distance, and an impassable goal tile is refused here at command time.
                yield (Object) place(entity, new OcEngineMoveOrder(issuer, destination),
                        append(command));
            }
            case ATTACK_MOVE -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var destination = requireDestination(command.getDimensionId(), command.getX(), command.getY());
                requirePassableDestination(destination);
                requireReachableDestination(entity, destination);

                // Fight-on-the-way walk; the 600 tick budget is the engine's default so a stalled
                // engagement cannot wedge the queue forever.
                yield (Object) place(entity, new OcEngineAttackMoveOrder(issuer, destination),
                        append(command));
            }
            case ATTACK -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var dimension = requireDimension(command.getDimensionId());
                var x = requireNumber(command.getX(), "x");
                var y = requireNumber(command.getY(), "y");

                var target = resolveTarget(dimension, x, y);

                if (target == null)
                    throw OcServerCommandRejected.notFound("no target at (" + x + ", " + y + ")");

                // The chase order carries the target instance (entity or building); the combat
                // system completes it when the target dies (or the default 600 tick budget runs
                // out).
                yield (Object) place(entity, new OcEngineAttackOrder(issuer, target),
                        append(command));
            }
            case BOARD -> {
                // The boarding entity marches; the carrier component names the vehicle to ride in.
                // Ownership applies to the boarding entity only — boarding a visible carrier of
                // another host is a legal (engine-filtered) move, so the carrier itself is only
                // resolved and typed here.
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var carrier = requireComponent(command.getComponentId(), OcEngineCarrierInstance.class,
                        "carrier");

                // A vehicle cannot carry its own host: it would leave the world inside itself
                // (no chunk, no other vehicle to debark it) and never come back. The client
                // drops the carrier's own entity from the rider list; this is the authoritative
                // refusal for any other caller.
                if (carrier.getOwner() == entity)
                    throw OcServerCommandRejected.badRequest(
                            "entity i" + command.getEntityId() + " cannot board its own carrier");

                yield (Object) offer(entity.getOrderQueue(), new OcEngineBoardOrder(issuer, carrier));
            }
            case DEBARK -> {
                // The passengers live in the carrier's vehicle, so the order lands on the vehicle
                // entity's queue; ownership rides the vehicle. Buildings own carrier components too
                // but carry no mixed queue of their own, so their carriers cannot debark here.
                var carrier = requireComponent(command.getComponentId(), OcEngineCarrierInstance.class,
                        "carrier");
                var owner = carrier.getOwner();

                if (!(owner instanceof OcEngineEntityInstance vehicle))
                    throw OcServerCommandRejected.notFound("the carrier's vehicle is not loaded");

                requireOwnedInstance(vehicle, command.getPlayerId());
                yield (Object) offer(vehicle.getOrderQueue(), new OcEngineDebarkOrder(issuer));
            }
            case TRAIN -> {
                var factory = requireComponent(command.getComponentId(), OcEngineFactoryInstance.class, "factory");
                requireOwnedOwner(factory.getOwner(), command.getPlayerId());
                var recipe = requireEntityRecipe(command.getRecipeName());
                requireRecipeUser(factory.getType(), recipe.getRecipeUsers(), recipe.getNameKey());
                var rally = optionalRally(command);

                // The training materials must already sit in the factory owner's input pack: the
                // advance simply waits while the pack cannot cover the recipe, which used to leave
                // an unfunded train order stuck at 0% forever with no feedback. Refused here under
                // the shared 400 contract, like PRODUCE and BUILD.
                requireOperableHost(factory.getOwner());
                var input = requireOwnerInventory(factory.getOwner(), true, "factory input");
                requireCoveredInputs(input, recipe.getInput(), OcEngineAmounts.ONE, recipe.getNameKey(),
                        " the training materials must sit in the factory owner's input pack - transfer"
                                + " them there first");

                // One training recipe per order; total work defaults to one work unit (the engine's
                // default) unless content overrides training times. The order carries the recipe, so
                // the frame layer can name the trained unit through recipe.getUnit().
                yield (Object) offer(factory.getOrderQueue(), new OcEngineTrainOrder(issuer, recipe, rally));
            }
            case PRODUCE -> {
                var factory = requireComponent(command.getComponentId(), OcEngineFactoryInstance.class, "factory");
                requireOwnedOwner(factory.getOwner(), command.getPlayerId());
                requireOperableHost(factory.getOwner());
                var recipe = requireRecipe(command.getRecipeName());
                requireRecipeUser(factory.getType(), recipe.getRecipeUsers(), recipe.getNameKey());
                var amount = requireNatural(command.getAmount());
                var output = requireOwnerInventory(factory.getOwner(), false, "factory output");
                var input = requireOwnerInventory(factory.getOwner(), true, "factory input");

                // The whole job must be payable at command time: the engine's production advance
                // simply stops when the inputs stop covering the next batch, which used to leave
                // the order sitting in the queue with zero feedback. Refusing here turns that
                // silent stall into the shared 400 contract.
                requireCoveredInputs(input, recipe.getInput(), amount, recipe.getNameKey());

                yield (Object) offer(factory.getOrderQueue(),
                        new OcEngineProductionOrder(issuer, recipe, amount, output, input));
            }
            case BUILD -> {
                var builder = requireComponent(command.getComponentId(), OcEngineBuilderInstance.class, "builder");
                requireOwnedOwner(builder.getOwner(), command.getPlayerId());
                var recipe = requireBuildRecipe(command.getRecipeName());
                var dimension = requireDimension(command.getDimensionId());
                var x = requireTile(command.getX(), "x");
                var y = requireTile(command.getY(), "y");
                var output = requireOwnerInventory(builder.getOwner(), false, "builder output");
                var input = requireOwnerInventory(builder.getOwner(), true, "builder input");

                // The order anchors the input/output packs (the owner's buses) and the build
                // location; the builder consumes the recipe inputs from the input pack once. The
                // inputs must be payable at command time: the engine's build advance stops before
                // paying while the pack cannot cover the recipe, which used to leave the order
                // sitting in the queue with zero feedback — the shared 400 contract replaces it.
                requireCoveredInputs(input, recipe.getInput(), OcEngineAmounts.ONE, recipe.getNameKey(),
                        " the build materials must sit in the builder's own input pack - transfer"
                                + " them there first");

                // The site gate, the same verdict the order progress system applies on the
                // order's first tick: ground the output cannot stand on, or a footprint that
                // overlaps a standing body. Without it the order entered the queue and was
                // dropped silently one tick later — the "build does nothing" report. Refused
                // here under the shared 400 contract; unloaded ground stays unrestricted (the
                // engine resolves it when the chunk loads).
                var site = new OcEngineLocation(dimension, x, y);
                var blocked = OcEngineOrderProgressSystem.siteBlockReason(engine, recipe, site);

                if (blocked != null)
                    throw OcServerCommandRejected.badRequest("cannot build " + recipe.getNameKey()
                            + " at (" + x + ", " + y + "): " + blocked);

                // The site anchor waits for the building: the claim lands the tick it stands here.
                pendingBuildClaims.put(buildClaimKey(command.getDimensionId(), x, y), command.getPlayerId());

                yield (Object) offer(builder.getOrderQueue(), new OcEngineBuildOrder(issuer, recipe,
                        site, output, input));
            }
            case LOAD -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var source = requireOwnedInventory(command.getSourceInventoryId(), command.getPlayerId());
                requireOperableHost(ownerOf(source));
                var pack = requireEntityPack(entity);
                var location = requireOwnerLocation(source, "source inventory");

                // Pickup at the source host: goods flow from the location's output bus packs (the
                // order's source pack is the fallback anchor) into the carrier's first pack.
                yield (Object) offer(entity.getOrderQueue(),
                        new OcEngineLoadOrder(issuer, location, (OcEngineInventoryInstance) source, pack));
            }
            case UNLOAD -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var target = requireInventory(command.getTargetInventoryId());
                requireOperableHost(ownerOf(target));
                var pack = requireEntityPack(entity);
                var location = requireOwnerLocation(target, "target inventory");

                // Delivery at the target host: the carrier's first non-empty pack flows into the
                // location's input bus packs (the order's target pack is the fallback anchor).
                yield (Object) offer(entity.getOrderQueue(),
                        new OcEngineUnloadOrder(issuer, location, pack, (OcEngineInventoryInstance) target));
            }
            case ACTION -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var action = requireAction(entity, command.getActionName());

                yield (Object) offer(entity.getOrderQueue(), new OcEngineActionOrder(issuer, action));
            }
            case TRANSFER -> {
                var source = requireOwnedInventory(command.getSourceInventoryId(), command.getPlayerId());
                var target = requireInventory(command.getTargetInventoryId());
                requireOperableHost(ownerOf(source));
                requireOperableHost(ownerOf(target));
                var item = resolveItem(requireText(command.getRecipeName(), "recipeName"));
                var amount = requireNatural(command.getAmount());

                // The transfer instruction flow keeps its staged task path (retired task family
                // deliberately excludes it).
                yield (Object) new OcEngineTransferTask(issuer, engine.getTick(),
                        (OcEngineInventoryInstance) source, (OcEngineInventoryInstance) target,
                        OcEngineItemStack.of(item, amount));
            }
            case PORTAL -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var portal = requireComponent(command.getComponentId(), OcEnginePortalInstance.class, "portal");

                yield (Object) new OcEnginePortalTask(issuer, engine.getTick(), portal, entity);
            }
            case ENTER_PORTAL -> submitPortalEntry(command);
            case INSTRUCTION_SET -> submitInstruction(command);
            case INSTRUCTION_CANCEL -> {
                cancelInstruction(command);
                yield null;
            }
            case PAUSE_ORDERS -> {
                var queue = resolveQueue(command.getEntityId(), command.getComponentId(),
                        command.getPlayerId());
                queue.pause();
                yield queue;
            }
            case RESUME_ORDERS -> {
                var queue = resolveQueue(command.getEntityId(), command.getComponentId(),
                        command.getPlayerId());
                queue.resume();
                yield queue;
            }
            case CANCEL_ORDERS -> {
                var queue = resolveQueue(command.getEntityId(), command.getComponentId(),
                        command.getPlayerId());
                cancelQueue(queue);
                yield queue;
            }
        };

        if (staged instanceof OcEngineApiTask task)
            engine.submit(task);
        else if (staged instanceof OcEngineApiInstruction instruction)
            engine.register(instruction);

        return staged;
    }

    // Queues a movement-class order with the discipline the command asked for: appended like
    // every other order, or — the default, a plain right click — preemptive (the executor's
    // current and pending movement-class orders make way, everything else stays, see
    // OcEngineOrderQueue#interrupt).
    private <O extends OcEngineApiOrder> O place(@NonNull OcEngineEntityInstance entity,
            @NonNull O order, boolean append) {
        var queue = OcEngineOrderQueue.engine(entity.getOrderQueue());

        if (append)
            queue.offer(order);
        else
            queue.interrupt(order);
        return order;
    }

    // The command's append slot: true only when the payload says so.
    private static boolean append(@NonNull OcServerApiCommand command) {
        return Boolean.TRUE.equals(command.getAppend());
    }

    // The MOVE_GROUP translation: every listed entity of the player gets its own formation slot
    // around the clicked point (OcServerFormationService — the classic RTS box formation, so a
    // group walks across open ground in its shape and stands in a tidy grid on arrival instead
    // of every unit piling onto the clicked tile). Validated up front like a single MOVE — the
    // clicked tile is walkable and every entity can walk to its slot — and placed with the same
    // append / interrupt discipline. attackMove true builds ATTACK_MOVE orders (fight on the
    // way). Returns the offered orders; nothing is queued when any entity is refused.
    @NonNull
    private List<@NonNull OcEngineApiOrder> submitGroupMove(@NonNull OcServerApiCommand command) {
        var ids = command.getEntityIds();
        if (ids == null || ids.isEmpty())
            throw OcServerCommandRejected.badRequest("entityIds is required");

        var dimension = requireDimension(command.getDimensionId());
        var destination = requireDestination(command.getDimensionId(), command.getX(), command.getY());
        requirePassableDestination(destination);
        boolean attackMove = Boolean.TRUE.equals(command.getAttackMove());

        var entities = new ArrayList<@NonNull OcEngineEntityInstance>();
        var positions = new ArrayList<double[]>();
        for (Long id : new java.util.LinkedHashSet<>(ids)) {
            var entity = requireOwnedEntity(id, command.getPlayerId());
            if (entity.getLocation().getDimension() != dimension)
                throw OcServerCommandRejected.badRequest("entity i" + id + " is not in dimension "
                        + command.getDimensionId());
            entities.add(entity);
            positions.add(new double[]{entity.getLocation().getX(), entity.getLocation().getY(),
                    entity.getType().getRadius()});
        }

        var passability = engine.passability(dimension);
        var slots = OcServerFormationService.slots(positions, destination.getX(), destination.getY(),
                passability);
        var targets = new ArrayList<@NonNull OcEngineLocation>();
        for (int index = 0; index < entities.size(); index++) {
            var target = reachableSlot(entities.get(index), dimension, passability, slots.get(index),
                    destination);
            if (target == null)
                throw OcServerCommandRejected.badRequest("no reachable formation slot for entity i"
                        + apiId(entities.get(index).getId()));
            targets.add(target);
        }

        var issuer = String.valueOf(command.getPlayerId());
        var orders = new ArrayList<@NonNull OcEngineApiOrder>();
        for (int index = 0; index < entities.size(); index++) {
            OcEngineApiOrder order = attackMove
                    ? new OcEngineAttackMoveOrder(issuer, targets.get(index))
                    : new OcEngineMoveOrder(issuer, targets.get(index));
            orders.add(place(entities.get(index), order, append(command)));
        }
        return orders;
    }

    // The formation slot tile an entity can actually walk to: the slot itself when the walk
    // probe does not call the region sealed, else the clicked destination, else a free tile
    // around the slot. Null when every candidate is sealed off (the command is then refused
    // whole). The probe is the same one single MOVE uses, so a slot is judged by exactly the
    // planner that will plan its route.
    @Nullable
    private OcEngineLocation reachableSlot(@NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineDimension dimension,
            @NonNull OcEnginePathFinder.OcEnginePassability passability, @NonNull long[] slot,
            @NonNull OcEngineLocation destination) {
        var candidates = new ArrayList<long[]>();
        candidates.add(slot);
        candidates.add(new long[]{destination.getX(), destination.getY()});
        for (int radius = 1; radius <= 2; radius++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) == radius) {
                        candidates.add(new long[]{slot[0] + dx, slot[1] + dy});
                    }
                }
            }
        }
        int startX = (int) Math.floor(entity.getLocation().getX());
        int startY = (int) Math.floor(entity.getLocation().getY());
        for (long[] tile : candidates) {
            int tileX = (int) tile[0];
            int tileY = (int) tile[1];
            if (!passability.passable(tileX, tileY)) {
                continue;
            }
            var verdict = new OcEnginePathFinder(passability).probeReachability(startX, startY,
                    tileX, tileY, MOVE_PRECHECK_EXPANSIONS);
            if (verdict != OcEnginePathFinder.OcEngineReachability.SEALED_WITHIN_BUDGET) {
                return new OcEngineLocation(dimension, tile[0], tile[1]);
            }
        }
        return null;
    }

    // The ENTER_PORTAL translation: every listed entity of the player gets one portal order —
    // walk up to the gate, then go through it. Each entity targets a free tile of the ring
    // around the gate's footprint: the nearest one fewest entities of this batch hold so far,
    // so a group spreads over the ring instead of piling onto one tile. A sealed gate (no free
    // ring tile) still produces the orders; they fail on their first tick with the "failed"
    // state, which the client reads off the order frame. Returns the offered orders.
    @NonNull
    private List<@NonNull OcEnginePortalOrder> submitPortalEntry(@NonNull OcServerApiCommand command) {
        var issuer = String.valueOf(command.getPlayerId());
        // portalId is the client's name for the gate slot, componentId the generic one; either
        // names the gate (see OcServerApiCommand#portalId).
        var gateSlot = command.getPortalId() != null ? command.getPortalId() : command.getComponentId();
        var portal = requireComponent(gateSlot, OcEnginePortalInstance.class, "portal");
        var footprint = portalFootprint(portal);
        var dimension = requireDimension(footprint[4]);
        var ring = OcEngineCombatSystem.ringTiles(engine.passability(dimension),
                footprint[0], footprint[1], (int) footprint[2], (int) footprint[3]);
        var use = new int[ring.size()];

        var ids = command.getEntityIds();
        if (ids == null || ids.isEmpty())
            throw OcServerCommandRejected.badRequest("entityIds is required");

        var entities = new ArrayList<@NonNull OcEngineEntityInstance>();
        for (Long id : new java.util.LinkedHashSet<>(ids))
            entities.add(requireOwnedEntity(id, command.getPlayerId()));

        var orders = new ArrayList<@NonNull OcEnginePortalOrder>();
        for (var entity : entities) {
            OcEngineLocation target = null;
            int best = -1;
            // The pick order: fewest holders first, then the tile centre distance, then the
            // ring order — all deterministic.
            for (int i = 0; i < ring.size(); i++) {
                if (best < 0 || use[i] < use[best]
                        || (use[i] == use[best]
                                && tileDistance(ring, entity, i) < tileDistance(ring, entity, best))) {
                    best = i;
                }
            }
            if (best >= 0) {
                use[best]++;
                target = new OcEngineLocation(dimension, ring.get(best)[0], ring.get(best)[1]);
            }
            orders.add(place(entity, new OcEnginePortalOrder(issuer, portal, target),
                    append(command)));
        }
        return orders;
    }

    // The squared distance from the entity to a ring tile's centre.
    private static double tileDistance(@NonNull List<int @NonNull []> ring,
            @NonNull OcEngineEntityInstance entity, int index) {
        double dx = ring.get(index)[0] + 0.5d - entity.getLocation().getX();
        double dy = ring.get(index)[1] + 0.5d - entity.getLocation().getY();
        return dx * dx + dy * dy;
    }

    // The footprint a walker approaches for a portal, as {anchorX, anchorY, width, height,
    // dimensionId}: a placed gate's own 2x2 patch at its anchor; a mounted component's host
    // footprint (the entity's tile, or the building's rectangle).
    private long @NonNull [] portalFootprint(@NonNull OcEnginePortalInstance portal) {
        var location = portal.getLocation();
        if (location != null)
            return new long[]{location.getX(), location.getY(), OcEngineInstances.PORTAL_FOOTPRINT,
                    OcEngineInstances.PORTAL_FOOTPRINT,
                    dimensionIdOf((OcEngineDimension) location.getDimension())};

        var host = portalHost(portal);
        if (host instanceof OcEngineEntityInstance entity) {
            var at = entity.getLocation();
            return new long[]{(long) Math.floor(at.getX()), (long) Math.floor(at.getY()), 1, 1,
                    dimensionIdOf((OcEngineDimension) at.getDimension())};
        }
        if (host instanceof OcEngineBuildingInstance building)
            return new long[]{building.getLocation().getX(), building.getLocation().getY(),
                    building.getType().getWidth(), building.getType().getHeight(),
                    dimensionIdOf((OcEngineDimension) building.getLocation().getDimension())};

        throw OcServerCommandRejected.badRequest("the portal has no host in the loaded world");
    }

    // The entity or building a mounted portal component hangs off; null for a component no
    // loaded host carries (a placed gate never gets here — it answers through its location).
    @Nullable
    private Object portalHost(@NonNull OcEnginePortalInstance portal) {
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getPortals().contains(portal))
                        return entity;
                }

                for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    if (building.getPortals().contains(portal))
                        return building;
                }
            }
        }
        return null;
    }

    // Offers one order onto a queue and returns it (the fluent form keeps the translation arms
    // one-liners). Offering is the whole handoff — the order progress system picks the queue up on
    // the next tick.

    private <O extends OcEngineApiOrder> O offer(@NonNull OcEngineApiOrderQueue<OcEngineApiOrder> queue,
            @NonNull O order) {
        queue.offer(order);
        return order;
    }

    // The floored tile destination of a MOVE/ATTACK_MOVE command.
    @NonNull
    private OcEngineLocation requireDestination(Long dimensionId, Double x, Double y) {
        var dimension = requireDimension(dimensionId);
        return new OcEngineLocation(dimension, (long) Math.floor(requireNumber(x, "x")),
                (long) Math.floor(requireNumber(y, "y")));
    }

    // The command-time ground check for the walk family, against the engine's shared passability
    // view (the same water/rock view the opening base search and the planner use): a destination
    // tile the walker can never stand on would be planned-then-dropped on the order's first
    // tick, so it is refused here with the shared 400 contract instead of entering the queue.
    private void requirePassableDestination(@NonNull OcEngineLocation destination) {
        if (destination.getDimension() instanceof OcEngineDimension dimension
                && !engine.passability(dimension).passable(
                        (int) destination.getX(), (int) destination.getY())) {
            throw OcServerCommandRejected.badRequest("Destination tile is impassable");
        }
    }

    // The command-time reachability pre-check for the walk family: a budgeted A* probe from the
    // entity's tile to the goal tile. Chosen over a plain flood because the probe reuses the
    // planner's own search (identical passability and diagonal rules, so a rejected goal is
    // rejected by exactly the mechanism that would have planned the doomed route), and over the
    // full production budget because it runs synchronously on a REST thread. The verdict is
    // three-valued by design: a sealed verdict means the probe exhausted the goal's whole
    // connected region — provable unreachability, refused here with the shared 400 contract so
    // the client shows the failure instead of queueing a route that can never complete (and
    // wedging the serial queue behind it); REACHABLE passes; INCONCLUSIVE (budget out, the
    // region continues beyond the window — every long legitimate detour lands here) also passes,
    // because a false rejection is the worse failure and the movement system's absolute progress
    // window terminates a genuinely doomed walk within 1200 ticks anyway.
    private void requireReachableDestination(@NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineLocation destination) {
        if (!(destination.getDimension() instanceof OcEngineDimension dimension)
                || destination.getDimension() != entity.getLocation().getDimension()) {
            return;
        }
        var verdict = new OcEnginePathFinder(engine.passability(dimension)).probeReachability(
                (int) Math.floor(entity.getLocation().getX()),
                (int) Math.floor(entity.getLocation().getY()),
                (int) destination.getX(), (int) destination.getY(),
                MOVE_PRECHECK_EXPANSIONS);

        if (verdict == OcEnginePathFinder.OcEngineReachability.SEALED_WITHIN_BUDGET) {
            throw OcServerCommandRejected.badRequest(
                    "Destination is unreachable: the region around it is sealed off");
        }
    }

    // The optional TRAIN rally point; all three slots must travel together.
    private OcEngineLocation optionalRally(@NonNull OcServerApiCommand command) {
        if (command.getRallyX() == null && command.getRallyY() == null
                && command.getRallyDimensionId() == null)
            return null;

        if (command.getRallyX() == null || command.getRallyY() == null
                || command.getRallyDimensionId() == null)
            throw OcServerCommandRejected.badRequest("rallyDimensionId, rallyX and rallyY travel together");

        var dimension = requireDimension(command.getRallyDimensionId());
        return new OcEngineLocation(dimension, (long) Math.floor(command.getRallyX()),
                (long) Math.floor(command.getRallyY()));
    }

    // The training recipe by registry name; TRAIN's recipe slot. The recipe carries the inputs and
    // the trained unit type (getRecipe().getUnit()), so the command names the recipe, not the unit.
    @NonNull
    private OcEngineEntityRecipe requireEntityRecipe(String recipeName) {
        var name = requireText(recipeName, "recipeName");
        var recipe = engine.registryOf(OcEngineApiEntityRecipe.class).get(name);

        if (recipe instanceof OcEngineEntityRecipe concrete)
            return concrete;

        throw OcServerCommandRejected.notFound("entity recipe '" + name + "' not found");
    }

    // The named action mounted on the entity's type; ACTION's action slot.
    @NonNull
    private OcEngineApiAction requireAction(@NonNull OcEngineEntityInstance entity, String actionName) {
        var name = requireText(actionName, "actionName");

        for (OcEngineApiAction action : entity.getType().getActions()) {
            if (action.getNameKey().equals(name))
                return action;
        }

        throw OcServerCommandRejected.notFound("action '" + name + "' is not mounted on entity "
                + apiId(entity.getId()));
    }

    // The owner's anchored pack: the first inventory with the matching bus flag, falling back to
    // the plain first inventory — the same preference the engine's own offer helpers use. The
    // input flag picks the input bus (the consuming side), !input the output bus.
    @NonNull
    private OcEngineInventoryInstance requireOwnerInventory(Object owner, boolean input,
            @NonNull String label) {
        OcEngineApiInventoryInstance first = null;

        for (OcEngineApiInventoryInstance inventory : inventoriesOf(owner)) {
            if (first == null)
                first = inventory;
            boolean bus = input ? inventory.getType().isInputBus() : inventory.getType().isOutputBus();
            if (bus)
                return (OcEngineInventoryInstance) inventory;
        }

        if (first == null)
            throw OcServerCommandRejected.badRequest("the owner of the " + label + " pack has no inventory");

        return (OcEngineInventoryInstance) first;
    }

    // The owner entity or building's inventory list; a foreign owner shape has none.
    @NonNull
    private Iterable<@NonNull OcEngineApiInventoryInstance> inventoriesOf(@Nullable Object owner) {
        if (owner instanceof OcEngineEntityInstance entity)
            return entity.getInventories();
        if (owner instanceof OcEngineBuildingInstance building)
            return building.getInventories();
        return List.of();
    }

    // The command-time input gate of PRODUCE/BUILD: the order progress system's coversInputs
    // semantics (same per-stack hasAtLeast comparison, batches times over), evaluated against the
    // anchored input pack before the order is offered. Without it an under-stocked order would
    // enter the queue and stall with zero feedback — the production advance skips every tick the
    // inputs cannot cover and the build advance never pays — so this check is the only feedback
    // the command API gives. The rejection lists every short stack as "item x<shortfall>" under
    // the shared 400 contract.
    private void requireCoveredInputs(@NonNull OcEngineInventoryInstance input,
            @NonNull Iterable<OcEngineApiItemStack> inputs,
            @NonNull OcGggIntegerNumber batches, @NonNull String recipeKey) {
        requireCoveredInputs(input, inputs, batches, recipeKey, "");
    }

    // The same gate with a trailing hint on the refusal (BUILD names the pack the materials
    // must sit in; the player's goods usually wait in a warehouse, not on the builder).
    private void requireCoveredInputs(@NonNull OcEngineInventoryInstance input,
            @NonNull Iterable<OcEngineApiItemStack> inputs,
            @NonNull OcGggIntegerNumber batches, @NonNull String recipeKey,
            @NonNull String hint) {
        var missing = new ArrayList<String>();

        for (OcEngineApiItemStack stack : inputs) {
            var needed = OcEngineAmounts.natural(stack.getAmount()).multiply(batches);
            var available = OcEngineInventoryAccess.amountOf(input, stack.getType().getNameKey());
            var shortfall = OcEngineAmounts.subtractClamped(needed, available);

            if (shortfall.isZero())
                continue;
            // A beyond-scale requirement (a googology amount against a real stock) has no exact
            // twin to render; the bare item name still names the offender.
            missing.add(stack.getType().getNameKey() + shortfall.asBigIntegerNumber()
                    .map(exact -> " x" + exact.getBigInteger())
                    .orElse(""));
        }

        if (!missing.isEmpty())
            throw OcServerCommandRejected.badRequest("insufficient inputs for " + recipeKey
                    + ": " + String.join(", ", missing) + hint);
    }

    // The carrier's anchor pack (first inventory); the goods side of LOAD/UNLOAD.
    @NonNull
    private OcEngineInventoryInstance requireEntityPack(@NonNull OcEngineEntityInstance entity) {
        if (entity.getInventories().isEmpty())
            throw OcServerCommandRejected.badRequest("entity " + apiId(entity.getId()) + " has no inventory");

        return (OcEngineInventoryInstance) entity.getInventories().get(0);
    }

    // The tile of the host owning the inventory: the LOAD/UNLOAD location anchor.
    @NonNull
    private OcEngineLocation requireOwnerLocation(@NonNull OcEngineApiInventoryInstance inventory,
            @NonNull String label) {
        var owner = ownerOf(inventory);

        if (owner instanceof OcEngineEntityInstance entity) {
            var location = entity.getLocation();
            return new OcEngineLocation(location.getDimension(),
                    (long) Math.floor(location.getX()), (long) Math.floor(location.getY()));
        }
        if (owner instanceof OcEngineBuildingInstance building) {
            var location = building.getLocation();
            return new OcEngineLocation(location.getDimension(),
                    location.getX(), location.getY());
        }

        throw OcServerCommandRejected.notFound("the " + label + " has no loaded owner");
    }

    // The order queue snapshot for the GET /private/oc/orders endpoint: the live current order,
    // progress and pending summaries of one owned entity's mixed queue.
    @NonNull
    public Map<@NonNull String, @NonNull Object> orderSnapshot(long playerId, long entityId) {
        return orderSnapshot(playerId, entityId, null);
    }

    // The same snapshot for a component queue: with componentId the queue is that factory or
    // builder arm's (the host id, entity or building, must name the arm's owner); without it the
    // entity host's own mixed queue. A building host has no queue of its own, so a building id
    // without an arm is refused under the shared 400 contract. Same shape as the entity host's.
    @NonNull
    public Map<@NonNull String, @NonNull Object> orderSnapshot(long playerId, long entityId,
            @Nullable Long componentId) {
        return orderFrameService.snapshot(resolveQueue(entityId, componentId, playerId));
    }

    // The queue the queue commands (PAUSE/RESUME/CANCEL_ORDERS) and the orders snapshot act on:
    // with componentId the factory or builder arm's queue, without it the entity host's own
    // mixed queue. The host id names the arm's owner when both travel — a mismatch is refused
    // rather than guessed.
    @NonNull
    private OcEngineOrderQueue<OcEngineApiOrder> resolveQueue(@Nullable Long hostId,
            @Nullable Long componentId, long playerId) {
        if (componentId == null) {
            if (resolveBuilding(hostId) != null)
                throw OcServerCommandRejected.badRequest("a building host has no queue of its own:"
                        + " name its factory or builder arm's componentId");

            var entity = requireOwnedEntity(hostId, playerId);
            return OcEngineOrderQueue.engine(entity.getOrderQueue());
        }

        var component = resolveComponent(componentId);
        Object owner;
        OcEngineApiOrderQueue<OcEngineApiOrder> queue;

        if (component instanceof OcEngineFactoryInstance factory) {
            owner = factory.getOwner();
            queue = factory.getOrderQueue();
        } else if (component instanceof OcEngineBuilderInstance builder) {
            owner = builder.getOwner();
            queue = builder.getOrderQueue();
        } else {
            throw OcServerCommandRejected.badRequest("component i" + componentId
                    + " is not a factory or a builder arm");
        }

        long ownerApiId;
        if (owner instanceof OcEngineEntityInstance entity) {
            ownerApiId = apiId(entity.getId());
            requireOwnedInstance(entity, playerId);
        } else if (owner instanceof OcEngineBuildingInstance building) {
            // Buildings carry no owner table: every player may act on a building's components.
            ownerApiId = apiId(building.getId());
        } else {
            throw OcServerCommandRejected.notFound("the component i" + componentId
                    + " has no loaded owner");
        }

        if (hostId != null && hostId != ownerApiId)
            throw OcServerCommandRejected.badRequest("component i" + componentId
                    + " does not hang off the host i" + hostId);

        return OcEngineOrderQueue.engine(queue);
    }

    // cancel-orders on one queue: the whole queue goes (current dropped, pending cleared). A
    // started build order refunds its consumed inputs and demolishes its site body (cancel =
    // demolish + refund); a production order needs no refund — its payment is atomic per batch.
    private void cancelQueue(@NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        demolishStartedBuild(queue.getCurrent().get().orElse(null));

        // The API face carries no cancel contract (see OcEngineApiOrderQueue): cancel with the
        // plain primitives — drop the executing order and reset its progress.
        queue.getCurrent().set(null);
        queue.getProgress().set(OcEngineAmounts.ZERO);
        queue.clear();
    }

    // The started build order's cancellation: the paid materials go back to the builder's input
    // pack and the site body leaves the world. No-op for every other current order.
    private void demolishStartedBuild(@Nullable OcEngineApiOrder current) {
        if (!(current instanceof OcEngineBuildOrder build) || !build.isStarted()
                || build.getBuilding() == null)
            return;

        for (var stack : build.getRecipe().getInput()) {
            OcEngineInventoryAccess.put(build.getInput(), resolveItem(stack.getType().getNameKey()),
                    OcEngineAmounts.natural(stack.getAmount()));
        }
        var ghost = build.getBuilding();
        if (ghost.getChunk() != null) {
            ghost.getChunk().removeBuilding(ghost);
        }
    }

    // The player entity snapshot for the GET /private/oc/player/entity endpoint: id, dimension
    // name and precise coordinates of the player's own unit — the client's jump-to-player
    // camera data. The persisted entityId is the primary source; a null (flag saved, entity id
    // not persisted yet) falls back to the in-memory owner map, so a lost write self-heals.
    // Missing instance (not spawned yet, dead, or not in a loaded chunk after a restart)
    // answers the shared 404 contract.
    @NonNull
    public OcServerApiPlayerEntity playerEntityView(long playerId, @Nullable Long entityId) {
        // The live owner claim first (a persisted id can be stale after a restart); the record's
        // id only answers while no avatar of this player is in the world.
        Long resolved = ownedEntityIdOf(playerId);

        if (resolved == null)
            resolved = entityId;

        if (resolved == null)
            throw OcServerCommandRejected.notFound("Player entity not found");

        var instance = resolveEntity(resolved);

        if (instance == null)
            throw OcServerCommandRejected.notFound("Player entity not found");

        var location = instance.getLocation();
        var dto = new OcServerApiPlayerEntity();
        dto.setEntityId(resolved);
        dto.setDimension(location.getDimension().getNameKey());
        dto.setX(location.getX());
        dto.setY(location.getY());
        return dto;
    }

    private OcEngineLogisticInstruction submitInstruction(@NonNull OcServerApiCommand command) {
        var name = requireText(command.getInstructionName(), "instructionName");
        var source = requireOwnedInventory(command.getSourceInventoryId(), command.getPlayerId());
        var target = requireInventory(command.getTargetInventoryId());
        var amount = requireNatural(command.getAmount());
        var mode = parseMode(command.getInstructionMode());

        if (command.getLoops() < 0 || command.getIntervalTicks() < 0)
            throw OcServerCommandRejected.badRequest("loops and intervalTicks must not be negative");

        var existingOwner = instructionOwners.get(name);

        if (engine.getInstructions().containsKey(name) && existingOwner != null
                && existingOwner != command.getPlayerId())
            throw OcServerCommandRejected.forbidden("instruction '" + name + "' belongs to another player");

        // The full lifecycle constructor: the command's loops/intervalTicks travel into the engine
        // instruction and the persisted document, so a restart restores the same throttling.
        var instruction = new OcEngineLogisticInstruction(name, (OcEngineInventoryInstance) source,
                (OcEngineInventoryInstance) target, amount, mode,
                command.getLoops(), command.getIntervalTicks());

        for (var tagName : orEmpty(command.getItemTags())) {
            instruction.getEntityWhiteList().add(resolveItemTag(tagName));
        }

        var doc = new OcServerApiInstruction();
        doc.setName(name);
        doc.setMode(mode.json());
        doc.setSourceInventoryId(apiId(source.getId()));
        doc.setTargetInventoryId(apiId(target.getId()));
        doc.setItemWhiteList(orEmpty(command.getItemTags()));
        doc.setItemBlackList(List.of());
        doc.setAmount(decimal(amount));
        doc.setLoops(command.getLoops());
        doc.setIntervalTicks(command.getIntervalTicks());
        instructionDao.save(doc);
        instructionOwners.put(name, command.getPlayerId());
        tickCollector.instructionChanged(name, "registered");
        return instruction;
    }

    // cancel-orders: the whole queue goes (current dropped, pending cleared). Refund and
    // demolition semantics per order family: a started build order refunds its consumed inputs
    // to the builder's input pack and demolishes the site body (cancel = demolish + refund); a
    // production order needs no refund — its payment is atomic per batch (inputs consumed in
    // the same tick the batch's outputs land), so an in-flight order carries no separated
    // materials; pending orders never started and simply clear.
    private void cancelEntityOrders(@NonNull OcEngineEntityInstance entity) {
        cancelQueue(OcEngineOrderQueue.engine(entity.getOrderQueue()));
    }

    private void cancelInstruction(@NonNull OcServerApiCommand command) {
        var name = requireText(command.getInstructionName(), "instructionName");

        if (!engine.getInstructions().containsKey(name))
            throw OcServerCommandRejected.notFound("instruction '" + name + "' is not registered");

        // Map.get is nullable even with a @NonNull value type; the owner is resolved (possibly
        // from the persisted instruction) before the permission check below.
        @Nullable Long owner = instructionOwners.get(name);

        if (owner == null) {
            // Restart lost the in-memory owner: fall back to the persisted source inventory's owner.
            var doc = instructionDao.findById(name).orElse(null);
            var sourceOwner = doc == null ? null : ownerOf(resolveInventory(doc.getSourceInventoryId()));
            owner = sourceOwner instanceof OcEngineEntityInstance sourceEntity
                    ? entityOwners.get(apiId(sourceEntity.getId()))
                    : null;
        }

        if (owner == null || owner != command.getPlayerId())
            throw OcServerCommandRejected.forbidden("instruction '" + name + "' belongs to another player");

        engine.cancelInstruction(name);
        instructionDao.deleteById(name);
        instructionOwners.remove(name);
        tickCollector.instructionChanged(name, "cancelled");
    }

    // ---------- opening base spawn ----------

    // Stages the opening base spawn for the player (engine thread, next tick): one built-in
    // player entity, one built-in 2x2 warehouse stocked with the opening goods, placed at a
    // deterministic walkable site inside the ±OPENING_BASE_RADIUS window around the origin of
    // the surface dimension. Called from OcServerPlayerService#currentPlayer right after the
    // player record was flipped to baseSpawned, so this is a once-per-player handoff; the
    // in-memory staging set absorbs the double calls the persistence window allows, and the
    // task re-checks hasAvatar so a re-staged task after a lost flag still spawns nothing twice.
    // Idempotency note: the flag is persisted AFTER staging (not before) on purpose — a crash
    // between stage and save costs nothing (no document was written for the base yet, and the
    // avatar body itself is never instance-restored), while the reverse order could permanently
    // lock a player out of a base on a server that crashed mid staging.
    public void stageOpeningBase(@NonNull OcServerApiPlayer player) {
        // Re-stage unless a base verifiably exists: the persisted flag alone cannot be trusted,
        // because a spawn that died on a non-RuntimeException used to leave baseSpawned=true with
        // no live entity. "Verifiably" means the claimed id resolves to a live instance — after a
        // restart the engine holds no instances until their chunks load (and the avatar body is
        // never instance-restored), so the persisted id is stale evidence and the player gets a
        // fresh base on the deterministic site. The in-task hasAvatar guard still rules out
        // double spawns, and the staging set absorbs the double calls the persistence window
        // allows.
        var claimedId = player.getEntityId() != null
                ? player.getEntityId()
                : ownedEntityIdOf(player.getId());

        // The live check reads the type too: instance ids are one engine wide sequence shared
        // with every component and bullet, so they re-mint differently after a restart and a
        // persisted avatar id can land on somebody else's restored tank. Only a live player body
        // counts as "the base is still there". The body TYPE reconciles to the record's creative
        // flag here (this hook runs on every private call, so a hand-edit of the flag reaches the
        // world within a tick): a live avatar of the wanted type answers as is, a live avatar of
        // the other type stages the swap — the base itself needs nothing. The LIVE ownership
        // claim outranks the record's id: an avatar swap lifts the old body while the record
        // still names it, and the reconciliation must see the new body through the claim, not
        // miss it behind the stale id.
        var liveClaimId = ownedAvatarIdOf(player.getId());

        if (liveClaimId == null)
            liveClaimId = claimedId;

        if (player.isBaseSpawned() && liveClaimId != null) {
            var claimed = resolveEntity(liveClaimId);

            if (claimed != null && isAvatarTypeName(claimed.getType().getNameKey())) {
                if (avatarTypeMatches(claimed.getType().getNameKey(), player.isCreative()))
                    return;
                stageAvatarReconciliation(player.getId(), player.isCreative());
                return;
            }
        }

        if (!openingBaseStaging.add(player.getId()))
            return;

        try {
            engine.submit(stagedTask(() -> {
                try {
                    // A finished attempt (minted, absorbed or rebound) drops the mint lock; a
                    // parked one keeps holding it, so login entries arriving while the grounding
                    // handshake is still walking cannot stage a second spawn.
                    if (spawnOpeningBase(player.getId(), player.getEntityId(), player.isCreative()))
                        openingBaseStaging.remove(player.getId());
                    else
                        openingBaseStaging.add(player.getId());
                } catch (@NonNull Throwable t) {
                    openingBaseStaging.remove(player.getId());
                    // Throwable, not RuntimeException: the escaped Error variant of a failure here
                    // is what killed the engine's tick loop before this was hardened.
                    log.error("Opening base spawn failed for player {}", player.getId(), t);
                }
            }));
        } catch (@NonNull RuntimeException e) {
            openingBaseStaging.remove(player.getId());
            throw e;
        }
    }

    // The engine thread body: pick the site, spawn the player entity and claim it, then stand
    // the warehouse and fill its stock floor. Always the surface dimension (flattened index 0,
    // the one init() creates) — content-added dimensions such as hell never receive bases.
    // avatarDocIdToConsume is the player record's persisted avatar document: the fresh body
    // replaces it (the avatar is never instance-restored), so the stale doc is registered as
    // consumed here — the save pass deletes it once the fresh body's own document exists. The
    // creative flag is the player document's hand-edited switch: the body mints as the creative
    // type when it is set, so a player who logs in already stands in the mode the record names.
    private boolean spawnOpeningBase(long playerId, @Nullable Long avatarDocIdToConsume,
            boolean creative) {
        if (hasAvatar(playerId))
            return true;

        // Gate (a): the body the record names may already be live with its claim lost (a record
        // deleted and re-created while the world kept running, a handoff interrupted between the
        // claim write and the record save) — rebind it instead of minting a twin beside it. Only
        // an unclaimed body or one already claimed by this very player is adopted; a foreign
        // claim stays foreign and the spawn proceeds on its own site. The adopted body's TYPE is
        // deliberately not checked against the flag here: this gate is about identity, and the
        // next staging's gate (a) reconciles a type mismatch.
        if (avatarDocIdToConsume != null) {
            var recorded = resolveEntity(avatarDocIdToConsume);
            var recordedOwner = recorded == null ? null : entityOwners.get(avatarDocIdToConsume);

            if (recorded != null && isAvatarTypeName(recorded.getType().getNameKey())
                    && (recordedOwner == null || recordedOwner == playerId)) {
                if (recordedOwner == null)
                    claim(avatarDocIdToConsume, playerId);
                return true;
            }
        }

        var dimension = engine.dimensions().get(0);
        long[] site = openingBaseSite(dimension, playerId);
        long siteChunkX = Math.floorDiv(site[0], OcEngineApiChunk.DEFAULT_WIDTH);
        long siteChunkY = Math.floorDiv(site[1], OcEngineApiChunk.DEFAULT_HEIGHT);

        // First pass on an unloaded site chunk: park, the scheduler thread loads and restores it.
        // False keeps the caller's mint lock held — a login entry that arrives while the
        // handshake is still walking must not stage a second spawn.
        if (!dimension.isLoadedChunk(siteChunkX, siteChunkY) && !groundingLoaded.remove(playerId)) {
            groundingRequests.put(playerId, new OcServerGroundingRequest(site,
                    avatarDocIdToConsume, creative));
            return false;
        }

        var entityType = (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class)
                .get(avatarTypeKey(creative));
        long[] playerTile = playerTileNear(dimension, site);
        var instance = OcEngineInstances.spawn(engine, entityType, dimension,
                playerTile[0], playerTile[1]);
        entityOwners.put(apiId(instance.getId()), playerId);
        claimInventories(apiId(instance.getId()), playerId, instance.getInventories());

        // Consume the stale avatar document the record persisted: without this, every restart
        // plus re-grounding leaves the old player doc behind and the player population grows.
        if (avatarDocIdToConsume != null) {
            restoredEntityDocOf.put(apiId(instance.getId()), avatarDocIdToConsume);
            staleEntityDocs.add(avatarDocIdToConsume);
        }
        // The fresh body's own document must exist for that delete to fire, even if it never
        // moves (same forced-save rule as every restored host).
        forcedSaveEntityIds.add(apiId(instance.getId()));

        var warehouseType = (OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class)
                .get(OcEngine.WAREHOUSE_BUILDING_KEY);
        // The site is deterministic, so a re-grounding after a restart finds the warehouse the
        // last session left standing there: reuse it rather than stacking a twin on the tile.
        // Only a freshly raised warehouse gets the opening supplies (a refill on every restart
        // would mint goods).
        var warehouse = warehouseAt(dimension, site);

        if (warehouse == null) {
            warehouse = OcEngineInstances.instantiate(engine, warehouseType);
            // The build flow's placement sequence: location first, then the chunk write that
            // stands the instance on its anchor tile.
            warehouse.setLocation(new OcEngineLocation(dimension, site[0], site[1]));
            dimension.loadChunk(siteChunkX, siteChunkY).placeBuilding(warehouse);
            stockOpeningSupplies(warehouse);
        }
        // The warehouse floor is claimed for the base's owner: the stock is the player's opening
        // estate, and the inventory gates (TRANSFER/LOAD/INSTRUCTION_SET sources) validate
        // through the inventory claim.
        claimBuilding(apiId(warehouse.getId()), playerId, warehouse);

        log.info("Spawned the opening base for player {} at ({}, {}): player entity {}, "
                        + "warehouse {} with supplies", playerId, site[0], site[1],
                instance.getId(), warehouse.getId());
        return true;
    }

    // The warehouse already standing on the base site's anchor tile, or null when the tile is
    // free. The tile, not the id: restored buildings carry re-minted ids.
    @Nullable
    private OcEngineBuildingInstance warehouseAt(@NonNull OcEngineDimension dimension, long @NonNull [] site) {
        var chunk = dimension.loadChunk(Math.floorDiv(site[0], OcEngineApiChunk.DEFAULT_WIDTH),
                Math.floorDiv(site[1], OcEngineApiChunk.DEFAULT_HEIGHT));

        for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
            var location = building.getLocation();

            if (building.getType().getNameKey().equals(OcEngine.WAREHOUSE_BUILDING_KEY)
                    && location.getX() == site[0] && location.getY() == site[1])
                return building;
        }

        return null;
    }

    // The deterministic site search: a scatter over the ±OPENING_BASE_RADIUS window seeded with
    // the world seed and the player id, so the same world hands the same player the same home
    // on every replay (the OcEngineDeterministicRandom.forStream convention). A site needs the
    // walkable 2x2 warehouse footprint plus one adjacent free tile for the player body. If the
    // window somehow yields nothing, the search widens instead of failing; the final spiral
    // always lands because the noise generator pins the origin area to open ground.
    @NonNull
    private long[] openingBaseSite(@NonNull OcEngineDimension dimension, long playerId) {
        var passability = engine.passability(dimension);
        var random = OcEngineDeterministicRandom.forStream(engine.getSeed(),
                "opening-base-" + playerId);

        for (int attempt = 0; attempt < 4096; attempt++) {
            long x = random.nextInt(-OPENING_BASE_RADIUS, OPENING_BASE_RADIUS + 1);
            long y = random.nextInt(-OPENING_BASE_RADIUS, OPENING_BASE_RADIUS + 1);
            if (sitePassable(passability, x, y)) {
                return new long[] {x, y};
            }
        }

        // Relax, do not fail: doubled windows with a thinner budget each.
        for (int radius : new int[] {2000, 4000, 8000}) {
            for (int attempt = 0; attempt < 512; attempt++) {
                long x = random.nextInt(-radius, radius + 1);
                long y = random.nextInt(-radius, radius + 1);
                if (sitePassable(passability, x, y)) {
                    return new long[] {x, y};
                }
            }
        }

        // Last resort: ring by ring outward from the origin (Chebyshev rings keep the scan
        // deterministic and local).
        for (int radius = 0; radius <= 32; radius++) {
            for (long x = -radius; x <= radius; x++) {
                for (long y = -radius; y <= radius; y++) {
                    if (Math.max(Math.abs(x), Math.abs(y)) != radius)
                        continue;
                    if (sitePassable(passability, x, y)) {
                        return new long[] {x, y};
                    }
                }
            }
        }

        throw new IllegalStateException(
                "no walkable opening base site found for player " + playerId);
    }

    // Whether the 2x2 warehouse footprint plus one adjacent player tile are all walkable
    // (water and rock blocked — the engine's shared passability view).
    private boolean sitePassable(@NonNull OcEnginePathFinder.OcEnginePassability passability,
            long x, long y) {
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                if (!passability.passable((int) (x + dx), (int) (y + dy)))
                    return false;
            }
        }
        return playerTileNear(passability, x, y) != null;
    }

    // The first passable tile next to the warehouse footprint, in fixed scan order; null when
    // every candidate is blocked (the site is then rejected in the search).
    private long[] playerTileNear(@NonNull OcEngineDimension dimension, @NonNull long[] site) {
        return playerTileNear(engine.passability(dimension), site[0], site[1]);
    }

    private long[] playerTileNear(@NonNull OcEnginePathFinder.OcEnginePassability passability,
            long x, long y) {
        long[][] candidates = {{x - 1, y}, {x, y - 1}, {x + 2, y}, {x, y + 2}};
        for (long[] candidate : candidates) {
            if (passability.passable((int) candidate[0], (int) candidate[1])) {
                return candidate;
            }
        }
        return null;
    }

    // The opening goods into the warehouse's stock floor: the engine built-in ore/ingot pair.
    // The built-in warehouse carries exactly one inventory, so index 0 is the floor.
    private void stockOpeningSupplies(@NonNull OcEngineBuildingInstance warehouse) {
        var ore = (OcEngineItem) engine.registryOf(OcEngineApiItem.class)
                .get(OcEngine.IRON_ORE_ITEM_KEY);
        var ingot = (OcEngineItem) engine.registryOf(OcEngineApiItem.class)
                .get(OcEngine.IRON_INGOT_ITEM_KEY);
        var stock = (OcEngineInventoryInstance) warehouse.getInventories().get(0);
        OcEngineInventoryAccess.put(stock, ore, OcEngineAmounts.natural(OPENING_ORE_AMOUNT));
        OcEngineInventoryAccess.put(stock, ingot, OcEngineAmounts.natural(OPENING_INGOT_AMOUNT));
    }

    // The api id of the player's own body, or null. Only the avatar answers: the owner map
    // holds the player's trained units too, and naming one of those as "the player entity"
    // would point the camera and the record at a tank.
    public Long ownedEntityIdOf(long playerId) {
        return ownedAvatarIdOf(playerId);
    }

    // Deletes the consumed documents whose replacement document exists, and drops those from
    // the set; the rest stay for a later pass. The replacement is looked up through the
    // instances the document was restored into: their api ids are the new documents' ids.
    // Reloads re-mint under fresh ids, so several registrations can point at one consumed doc
    // and a dead registration (its instance evicted before ever saving) must not block the
    // delete behind a first-match break — every entry gets its shot, the doc goes once any
    // replacement is on disk, and the whole entry family is dropped with it.
    private <T> void deleteReplacedDocs(@NonNull java.util.Set<@NonNull Long> stale,
            @NonNull java.util.Map<@NonNull Long, @NonNull Long> restoredDocOf,
            @NonNull org.springframework.data.repository.CrudRepository<T, Long> dao) {
        var gone = new ArrayList<Long>();

        for (long docId : stale) {
            Long viable = null;

            for (var entry : restoredDocOf.entrySet()) {
                // The box compare is the id compare: both sides are Longs of the same value.
                if (entry.getValue() != docId)
                    continue;

                if (dao.findById(entry.getKey()).isPresent()) {
                    viable = entry.getKey();
                    break;
                }
            }

            if (viable != null) {
                dao.deleteById(docId);
                restoredDocOf.values().removeIf(value -> value == docId);
                gone.add(docId);
            }
        }

        gone.forEach(stale::remove);
    }

    // Wraps one foreign runnable (player spawn, FTP tile application) into the engine task form:
    // OcEngineApiTask gained the explicit cancel, so a bare lambda no longer qualifies. The
    // staging work is one shot and nothing to cancel.
    @NonNull
    private OcEngineApiTask stagedTask(@NonNull Runnable body) {
        return new OcEngineApiTask() {

            @Override
            public void run() {
                body.run();
            }

            @Override
            public void cancel() {
                // One-shot staged work: by the time a cancel could arrive it has already run.
            }
        };
    }

    // Whether the player's own body is in the world. Only a claimed entity of a player type
    // counts: a restored garrison (every trained unit is claimed for its player too) must not
    // pass for the avatar, or a re-grounded player would never get a body back.
    private boolean hasAvatar(long playerId) {
        return ownedAvatarIdOf(playerId) != null;
    }

    // The api id of the player's claimed avatar body, or null.
    @Nullable
    private Long ownedAvatarIdOf(long playerId) {
        for (var entry : entityOwners.entrySet()) {
            if (entry.getValue() == playerId && isPlayerBody(entry.getKey()))
                return entry.getKey();
        }

        return null;
    }

    private boolean isPlayerBody(long entityId) {
        var instance = resolveEntity(entityId);

        return instance != null && isAvatarTypeName(instance.getType().getNameKey());
    }

    // Whether the type name is one of the two player body types (the normal avatar and the
    // creative mode body). Every avatar recognition runs through here: a creative body is as
    // much the player's avatar as the normal one, so ownership tracking, the grounding gates and
    // the record's entity id follow it the same way.
    private static boolean isAvatarTypeName(@Nullable String typeName) {
        return PLAYER_ENTITY_KEY.equals(typeName)
                || CREATIVE_PLAYER_ENTITY_KEY.equals(typeName);
    }

    // Loads and restores requested grounding site chunks (IO, tick thread), then stages the
    // grounding task again — at most one full-price site load per tick (the shared restore IO
    // budget), and a failed load parks the request back with the chunk restore backoff instead
    // of dropping it (a dropped request used to leave the player permanently baseless until
    // they re-asked).
    private void serveGroundingRequests() {
        if (groundingRequests.isEmpty())
            return;

        var dimension = engine.dimensions().get(0);
        var budget = RESTORE_IO_BUDGET_PER_TICK;

        for (var request : groundingRequests.entrySet()) {
            if (!groundingRequests.remove(request.getKey(), request.getValue()))
                continue;

            long playerId = request.getKey();
            long[] site = request.getValue().site();
            long siteChunkX = Math.floorDiv(site[0], OcEngineApiChunk.DEFAULT_WIDTH);
            long siteChunkY = Math.floorDiv(site[1], OcEngineApiChunk.DEFAULT_HEIGHT);
            var chunkKey = chunkRestoreKey(0, siteChunkX, siteChunkY);

            if (engine.getTick() < chunkRestoreRetryAfterTick.getOrDefault(chunkKey, 0L)) {
                // Still inside the failure backoff: nothing was spent, the request just waits.
                groundingRequests.putIfAbsent(playerId, request.getValue());
                continue;
            }

            boolean staged = false;

            try {
                ensureChunkLoaded(dimension, 0, siteChunkX, siteChunkY);
                chunkRestoreFailures.remove(chunkKey);
                chunkRestoreRetryAfterTick.remove(chunkKey);
                groundingLoaded.add(playerId);
                openingBaseStaging.add(playerId);
                engine.submit(stagedTask(() -> {
                    try {
                        if (spawnOpeningBase(playerId, request.getValue().avatarDocIdToConsume(),
                                request.getValue().creative()))
                            openingBaseStaging.remove(playerId);
                        else
                            openingBaseStaging.add(playerId);
                    } catch (@NonNull Throwable t) {
                        openingBaseStaging.remove(playerId);
                        log.error("Opening base spawn failed for player {}", playerId, t);
                    }
                }));
                staged = true;
            } catch (@NonNull RuntimeException e) {
                int failures = chunkRestoreFailures.merge(chunkKey, 1, Integer::sum);
                chunkRestoreRetryAfterTick.put(chunkKey, engine.getTick() + restoreBackoffTicks(failures));
                // putIfAbsent: a fresher site request staged meanwhile wins over the re-park.
                groundingRequests.putIfAbsent(playerId, request.getValue());
                log.error("Opening base site load failed for player {}; it retries in {} ticks",
                        playerId, restoreBackoffTicks(failures), e);
            } finally {
                if (!staged)
                    groundingLoaded.remove(playerId);
            }

            if (--budget <= 0)
                return;
        }
    }

    // The backoff delay for a chunk's nth consecutive restore IO failure: 10 ticks doubling to
    // the 600 tick cap. The shift saturates at 6 so pathological failure counts cannot overflow
    // before the cap clamps.
    private static long restoreBackoffTicks(int failures) {
        return Math.min(RESTORE_BACKOFF_START_TICKS * (1L << Math.min(failures - 1, 6)),
                RESTORE_BACKOFF_MAX_TICKS);
    }

    @NonNull
    private static String chunkRestoreKey(long dimensionId, long chunkX, long chunkY) {
        return dimensionId + ":" + chunkX + ":" + chunkY;
    }

    @NonNull
    private static String buildClaimKey(long dimensionId, long x, long y) {
        return dimensionId + ":" + x + ":" + y;
    }

    // Claims the inventories of every building that stood on a pending BUILD site this tick.
    // Dropped orders (forbidden ground, a dead builder) leave their key behind until the site is
    // built on or the server restarts; the map is keyed by site, so a rebuild simply overwrites.
    private void claimBuiltBuildings() {
        for (var entry : pendingBuildClaims.entrySet()) {
            var parts = entry.getKey().split(":");
            long dimensionId = Long.parseLong(parts[0]);
            long x = Long.parseLong(parts[1]);
            long y = Long.parseLong(parts[2]);

            // The dimension id is the index into the engine's dimension list (requireDimension).
            if (dimensionId < 0 || dimensionId >= engine.dimensions().size())
                continue;

            var dimension = engine.dimensions().get((int) dimensionId);
            long chunkX = Math.floorDiv(x, OcEngineApiChunk.DEFAULT_WIDTH);
            long chunkY = Math.floorDiv(y, OcEngineApiChunk.DEFAULT_HEIGHT);

            if (!dimension.isLoadedChunk(chunkX, chunkY))
                continue;

            for (var building : OcEngineChunkAccess.buildingsIn(dimension.loadChunk(chunkX, chunkY))) {
                var location = building.getLocation();

                if ((long) Math.floor(location.getX()) == x && (long) Math.floor(location.getY()) == y) {
                    claimBuilding(apiId(building.getId()), entry.getValue(), building);
                    pendingBuildClaims.remove(entry.getKey());
                    break;
                }
            }
        }
    }

    // Rebinds a live player body the record names but whose ownership claim was lost: the body
    // stays the account's and its commands work again, instead of the next login minting a
    // second body beside it. A body that is not live or is not a player type is ignored — the
    // caller's staging decides whether a fresh spawn is due.
    public void reclaimRecordedBody(long playerId, long recordedEntityId) {
        if (entityOwners.containsKey(recordedEntityId))
            return;

        var instance = resolveEntity(recordedEntityId);

        if (instance != null && isAvatarTypeName(instance.getType().getNameKey()))
            claim(recordedEntityId, playerId);
    }

    // Registers an instance claim; used by the player spawn task and available to tests. The
    // entity's inventory components ride along (the inventory gates validate through
    // inventoryOwners); an instance that has already left the world claims as a bare entity.
    public void claim(long apiEntityId, long playerId) {
        entityOwners.put(apiEntityId, playerId);
        var instance = resolveEntity(apiEntityId);
        if (instance != null)
            claimInventories(apiEntityId, playerId, instance.getInventories());
    }

    // Registers one claim per inventory component of a host, and records the component ids under
    // the host's id so the host's removal can release them. Call again to re-claim (a re-spawn
    // replaces the host's inventory set wholesale).
    private void claimInventories(long hostApiId, long playerId,
            @NonNull List<? extends @NonNull OcEngineApiInventoryInstance> inventories) {
        var claimed = new ArrayList<Long>();
        for (var inventory : inventories) {
            long inventoryId = apiId(inventory.getId());
            inventoryOwners.put(inventoryId, playerId);
            claimed.add(inventoryId);
        }
        hostInventories.put(hostApiId, claimed);
    }

    // Drops a host's ownership claims: the entity claim and, through the cleanup index, every
    // inventory claim the host carried. Mirrors the dirty tracker's removal keys — this is the
    // death/removal hook for both owner maps.
    private void releaseClaims(long hostApiId) {
        entityOwners.remove(hostApiId);
        var claimed = hostInventories.remove(hostApiId);

        if (claimed == null)
            return;

        for (long inventoryId : claimed) {
            inventoryOwners.remove(inventoryId);
        }
    }

    // ---------- creative mode ----------
    //
    // The creative mode surface the OcServerCreativeService drives. There is no endpoint that
    // switches creative mode: the switch is the player document's hand-edited creative boolean
    // (OcServerApiPlayer#creative), and the server's job is to bring the world in line with it.
    // Every mutating creative body below therefore first reconciles the caller's live avatar
    // type to the flag the record carried (reconcileAvatarType), then re-checks the gate on the
    // engine thread — the REST side's checks are only fast paths. The mutations run on the
    // engine thread inside the next tick's task drain, the same hand-off every command uses.
    // Kill keeps the whole service side: the target resolves on the request thread exactly like
    // ATTACK, the service stages reconcile + combat kill itself.

    // Stages a foreign runnable on the engine thread through the same staged-task hand-off the
    // player spawn uses (engine.submit; the task system runs it after chunk loading in the next
    // tick). The creative endpoints hand a result-bearing body across and wait bounded on the
    // REST thread — no second scheduler, the wait rides the existing tick.
    public void submitStaged(@NonNull Runnable body) {
        engine.submit(stagedTask(body));
    }

    // REST-thread read: whether the caller's live avatar body carries the creative type. The
    // body's type IS the effective state; the record's flag is the switch this read does not
    // apply (the staged bodies do).
    public boolean isCreativeAvatar(long playerId) {
        var instance = liveAvatarOf(playerId);

        return instance != null
                && CREATIVE_PLAYER_ENTITY_KEY.equals(instance.getType().getNameKey());
    }

    // The attack-style target resolution for the creative kill: the same nearest-entity /
    // footprint sweep a case ATTACK runs at command time, over the requested dimension.
    @Nullable
    public OcEngineApiInstanceAncestor<?> targetAt(long dimensionId, double x, double y) {
        return resolveTarget(requireDimension(dimensionId), x, y);
    }

    // The avatar type reconciliation — the internal mechanism behind the database switch.
    // Answers the live avatar's api id after bringing it in line with wantCreative: a live
    // avatar of the other type is swapped (creativeSwapAvatar), no live avatar is a no-op (the
    // grounding mints the wanted type on its own), a matching avatar answers unchanged. Engine
    // thread only.
    public long reconcileAvatarType(long playerId, boolean wantCreative) {
        var instance = liveAvatarOf(playerId);

        if (instance == null)
            return -1L;

        if (avatarTypeMatches(instance.getType().getNameKey(), wantCreative))
            return apiId(instance.getId());

        return creativeSwapAvatar(playerId, wantCreative);
    }

    // Stages the avatar type reconciliation for the grounding path: the gate (a) caller already
    // established a live avatar of the wrong type. Idempotent — a repeat staging after the swap
    // ran finds matching types and touches nothing — so the per-call staging while the swap
    // waits for its tick stages at most a handful of no-op tasks.
    private void stageAvatarReconciliation(long playerId, boolean wantCreative) {
        engine.submit(stagedTask(() -> {
            try {
                reconcileAvatarType(playerId, wantCreative);
            } catch (@NonNull Throwable t) {
                log.error("Avatar reconciliation failed for player {}", playerId, t);
            }
        }));
    }

    // The avatar swap behind the reconciliation: lifts the current body out of the world (the
    // chunk drop a combat death does — the dirty tracker's removal key then deletes its
    // document) and spawns the other player type at the same tile, claiming it so the NEW body
    // is the avatar from then on. Refuses without a live body (a claimed body whose chunk was
    // evicted does not resolve). Returns the new body's api id. The player record follows
    // through ownedEntityIdOf (currentPlayer saves it), the replacement body's document files
    // with the next tick scan like any first-seen entity.
    public long creativeSwapAvatar(long playerId, boolean toCreative) {
        var instance = liveAvatarOf(playerId);

        if (instance == null)
            throw OcServerCommandRejected.notFound(
                    "the player has no live avatar body (the chunk may be unloaded)");

        var currentKey = instance.getType().getNameKey();
        var targetKey = avatarTypeKey(toCreative);

        // Already in the requested state: nothing to swap, the body answers as is.
        if (currentKey.equals(targetKey))
            return apiId(instance.getId());

        var location = instance.getLocation();
        var dimension = (OcEngineDimension) location.getDimension();
        long tileX = (long) Math.floor(location.getX());
        long tileY = (long) Math.floor(location.getY());
        long liftedId = apiId(instance.getId());

        // Lift first, spawn second: the replacement takes the tile while the old body's claims
        // go with it (the chunk drop books the removal key through the next scan).
        var chunk = instance.getChunk();

        if (chunk != null) {
            chunk.getEntities().remove(instance);
            instance.setChunk(null);
        }
        releaseClaims(liftedId);

        var type = (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class).get(targetKey);
        var replacement = OcEngineInstances.spawn(engine, type, dimension, tileX, tileY);
        // The precise position rides over (the spawn helper snaps to the tile centre; the old
        // body may have stood mid-tile after a walk — restoreEntity proves this pattern).
        replacement.setLocation(new OcEnginePreciseLocation(dimension, location.getX(),
                location.getY()));
        claim(apiId(replacement.getId()), playerId);

        log.info("Swapped the avatar of player {} from {} {} to {} {} on the tick thread",
                playerId, currentKey, liftedId, targetKey, apiId(replacement.getId()));
        return apiId(replacement.getId());
    }

    // The creative give: merges up to amount of the item into the avatar's first inventory (the
    // access helper saturates at the type's capacity and reports what actually fit) and answers
    // the resulting total of that item.
    @NonNull
    public Map<@NonNull String, @NonNull Object> creativeGive(long playerId, boolean wantCreative,
            @NonNull OcEngineItem item, @NonNull OcGggIntegerNumber amount) {
        reconcileAvatarType(playerId, wantCreative);
        requireCreativeAvatar(playerId);

        var instance = liveAvatarOf(playerId);

        if (instance == null || instance.getInventories().isEmpty())
            throw OcServerCommandRejected.badRequest("the avatar carries no inventory");

        var inventory = (OcEngineInventoryInstance) instance.getInventories().get(0);
        OcEngineInventoryAccess.put(inventory, item, amount);
        var total = OcEngineInventoryAccess.amountOf(inventory, item.getNameKey());

        var out = new LinkedHashMap<String, Object>();
        out.put("entityId", apiId(instance.getId()));
        out.put("inventoryId", apiId(inventory.getId()));
        out.put("itemName", item.getNameKey());
        out.put("amount", decimal(total));
        return out;
    }

    // The creative build: instant placement of a finished building without materials or a
    // builder order, gated by the same site verdict a BUILD command gets at command time. The
    // ownership rides the same site-claim bookkeeping a finished build receives: the key is
    // filed here and the next scan's claimBuiltBuildings claims the standing building (its
    // inventories included) for the caller. The chunk must be loaded — the unloaded ground is
    // unrestricted inside the site verdict, so without this gate a "free" verdict would prove
    // nothing.
    @NonNull
    public Map<@NonNull String, @NonNull Object> creativeBuild(long playerId,
            boolean wantCreative, @NonNull OcEngineBuilding type, long dimensionId,
            long x, long y) {
        reconcileAvatarType(playerId, wantCreative);
        requireCreativeAvatar(playerId);

        var dimension = requireDimension(dimensionId);
        long chunkX = Math.floorDiv(x, OcEngineApiChunk.DEFAULT_WIDTH);
        long chunkY = Math.floorDiv(y, OcEngineApiChunk.DEFAULT_HEIGHT);

        if (!dimension.isLoadedChunk(chunkX, chunkY))
            throw OcServerCommandRejected.badRequest("the chunk at (" + chunkX + ", " + chunkY
                    + ") is not loaded");

        var site = new OcEngineLocation(dimension, x, y);
        var blocked = siteBlockReason(type, site);

        if (blocked != null)
            throw OcServerCommandRejected.badRequest("cannot build " + type.getNameKey()
                    + " at (" + x + ", " + y + "): " + blocked);

        var building = OcEngineInstances.placeBuilding(engine, type, dimension, x, y);
        pendingBuildClaims.put(buildClaimKey(dimensionId, x, y), playerId);

        var out = new LinkedHashMap<String, Object>();
        out.put("id", apiId(building.getId()));
        out.put("x", x);
        out.put("y", y);
        return out;
    }

    // The creative spawn: count bodies of the type near the tile, each owned by the caller with
    // its inventories claimed. The exact tile first, then Chebyshev rings outward up to
    // CREATIVE_SPAWN_RADIUS; impassable tiles are skipped (the bodies stand where units can
    // stand, each tile used once) and the answer lists what actually placed — passable ground
    // short of count answers short, like give answering what fit.
    @NonNull
    public List<@NonNull Long> creativeSpawn(long playerId, boolean wantCreative,
            @NonNull OcEngineEntity type, long dimensionId, long x, long y, int count) {
        reconcileAvatarType(playerId, wantCreative);
        requireCreativeAvatar(playerId);

        var dimension = requireDimension(dimensionId);
        var passability = engine.passability(dimension);
        var ids = new ArrayList<Long>(count);

        for (int radius = 0; radius <= CREATIVE_SPAWN_RADIUS && ids.size() < count; radius++) {
            for (long dy = -radius; dy <= radius && ids.size() < count; dy++) {
                for (long dx = -radius; dx <= radius && ids.size() < count; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != radius)
                        continue;
                    if (!passability.passable((int) (x + dx), (int) (y + dy)))
                        continue;

                    var instance = OcEngineInstances.spawn(engine, type, dimension,
                            x + dx, y + dy);
                    claim(apiId(instance.getId()), playerId);
                    ids.add(apiId(instance.getId()));
                }
            }
        }

        return ids;
    }

    // The live avatar instance of the player, or null — the owner map's claim only counts while
    // the body actually stands in a loaded chunk (isPlayerBody resolves live).
    @Nullable
    private OcEngineEntityInstance liveAvatarOf(long playerId) {
        var avatarId = ownedAvatarIdOf(playerId);
        return avatarId == null ? null : resolveEntity(avatarId);
    }

    // The creative gate the mutating bodies re-check on the engine thread (after the
    // reconciliation): the caller's live avatar must carry the creative type.
    private void requireCreativeAvatar(long playerId) {
        var instance = liveAvatarOf(playerId);

        if (instance == null
                || !CREATIVE_PLAYER_ENTITY_KEY.equals(instance.getType().getNameKey()))
            throw OcServerCommandRejected.badRequest("creative mode is off");
    }

    // Whether a type name is the avatar type the wanted flag names.
    private static boolean avatarTypeMatches(@Nullable String typeName, boolean creative) {
        return avatarTypeKey(creative).equals(typeName);
    }

    // The avatar type key the wanted flag names: the creative body in creative mode, the normal
    // player body otherwise.
    @NonNull
    private static String avatarTypeKey(boolean creative) {
        return creative ? CREATIVE_PLAYER_ENTITY_KEY : PLAYER_ENTITY_KEY;
    }

    // The creative build's site verdict, identical to BUILD's: the engine gate reads a build
    // recipe's output building, so the probe wraps the type in a throwaway recipe — nothing is
    // registered, the recipe lives for the one call.
    @Nullable
    private String siteBlockReason(@NonNull OcEngineBuilding type,
            @NonNull OcEngineLocation site) {
        var probe = new OcEngineBuildRecipe("oc.server.creative.site-probe",
                "oc.server.creative.site-probe.description", 0L, type);
        return OcEngineOrderProgressSystem.siteBlockReason(engine, probe, site);
    }

    // How far the creative spawn search spreads from the requested tile, in tiles (ring radius).
    private static final int CREATIVE_SPAWN_RADIUS = 8;

    // ---------- world / chunk reads ----------

    // The bootstrap payload: the world document plus every dimension as its DTO, with the engine
    // and first map names so the client can label the session it joined (engineName is the
    // engine instance's own name, mapName the name of the map a new player lands on).
    @NonNull
    public Map<@NonNull String, @NonNull Object> bootstrap() {
        var dimensions = new ArrayList<OcServerApiDimension>();
        long id = 0;

        for (OcEngineDimension dimension : engine.dimensions()) {
            var dto = new OcServerApiDimension();
            dto.setId(id);
            dto.setName(dimension.getNameKey());
            dto.setSeed(dimension.getGenerator().getSeed());
            dimensions.add(dto);
            id++;
        }

        var out = new LinkedHashMap<String, Object>();
        out.put("engineName", engine.getNameKey());
        out.put("mapName", engine.getMaps().iterator().next().getNameKey());
        out.put("world", worldDao.findById(ocServerPropertyComponent.getWorldId()).orElse(null));
        out.put("dimensions", dimensions);
        return out;
    }

    // The chunk view for the read endpoint. An already loaded chunk answers live from the engine;
    // an unloaded one answers from the FTP archive (or the deterministic noise preview when nothing
    // is archived, which is then written back to FTP) and hands the tiles to the engine thread so
    // the next tick works on the same data.
    @NonNull
    public OcServerChunkView chunkView(long dimensionId, long chunkX, long chunkY) {
        var dimension = requireDimension(dimensionId);

        if (!dimension.isLoadedChunk(chunkX, chunkY))
            return unloadedChunkView(dimension, dimensionId, chunkX, chunkY);

        var chunk = dimension.loadChunk(chunkX, chunkY);

        var view = baseChunkView(dimension, dimensionId, chunkX, chunkY, chunk.getCreationDate());
        view.setIndices(List.of(box(OcServerChunkCodec.indicesOf(tileTypesOf(chunk),
                tilePaletteService.getTileNames()))));
        // The renders carry the dimension's palette recolor: hell chunks answer with the hell
        // colors, everything else with the surface colors — indices and names stay shared.
        view.setRenders(rendersOf(tilePaletteService.tileTableFor(dimension.getNameKey())));
        view.setEntities(entitiesOf(dimensionId, chunk));
        view.setBuildings(buildingsOf(dimensionId, chunk));
        view.setPortals(portalsOf(dimension, dimensionId, chunk.getX(), chunk.getY()));
        return view;
    }

    // The live entity list of the chunk that contains the world tile coordinate (x, y): the
    // chunk coordinates are floorDiv(x, width) / floorDiv(y, height) of the tile position, so
    // the GET /public/oc/entities caller passes camera- or player-style tile coordinates, not
    // chunk coordinates (the /public/oc/chunk endpoint keeps chunk coordinates). An unloaded
    // chunk is loaded on demand (archive or noise preview) and answers empty — its entities,
    // if any, arrive through the websocket frames once the next tick observes the chunk.
    @NonNull
    public List<@NonNull OcInstanceView> entitiesOfChunk(long dimensionId, long x, long y) {
        var chunkX = Math.floorDiv(x, OcEngineApiChunk.DEFAULT_WIDTH);
        var chunkY = Math.floorDiv(y, OcEngineApiChunk.DEFAULT_HEIGHT);
        var dimension = requireDimension(dimensionId);

        if (!dimension.isLoadedChunk(chunkX, chunkY)) {
            ensureChunkLoaded(dimension, dimensionId, chunkX, chunkY);
            return List.of();
        }

        var chunk = dimension.loadChunk(chunkX, chunkY);

        // Set semantics for the periodic verification: the answer is the complete id set of
        // the chunk — entity rows followed by building rows (the same OcInstanceView shape the
        // by-id pull answers for a building; ids share one space, a building row carries
        // width/height), so a destroyed building leaves the set exactly like a killed unit.
        // It must be one consistent read. The tick thread's last scan is exactly
        // that (taken after a whole tick, published whole) and is served whenever it is as
        // fresh as the world — a live walk here would race the tick thread's removals. Only a
        // chunk no scan of the current tick covers is read live.
        var scanned = dirtyTracker.scannedEntityRows(engine.getTick(), dimensionId, chunkX, chunkY);

        if (scanned != null)
            return scanned;
        var live = new ArrayList<@NonNull OcInstanceView>(entitiesOf(dimensionId, chunk));
        live.addAll(buildingsOf(dimensionId, chunk));
        return live;
    }

    // Every entity of one dimension's loaded chunks as DTOs (bullets filtered out by the chunk
    // access helper), the subscription snapshot's content. Loaded chunks only by definition:
    // entities are live instances anchored in chunk lists, so an unloaded chunk's former
    // population is a known absence — it comes back through persistence if and when the chunk
    // loads.
    @NonNull
    public List<@NonNull OcServerApiEntity> entitiesOfDimension(long dimensionId) {
        var dimension = requireDimension(dimensionId);
        var out = new ArrayList<@NonNull OcServerApiEntity>();

        for (var raw : dimension.getLoadedChunks()) {
            if (!(raw instanceof OcEngineChunk chunk))
                continue;

            out.addAll(entitiesOf(dimensionId, chunk));
        }

        return out;
    }

    // The subscription snapshot the event bus serves on a subscribe frame: the current engine
    // tick plus entitiesOfDimension's list. The bus reaches this through the supplier function
    // wired at assembly, so the bus does not hold this service (its tick push runs the other
    // way, and a direct reference would be a construction cycle).
    @NonNull
    public OcServerEventBusService.OcServerDimensionSnapshot snapshotOfDimension(long dimensionId) {
        return new OcServerEventBusService.OcServerDimensionSnapshot(engine.getTick(),
                entitiesOfDimension(dimensionId));
    }

    // The per-entity full projection behind GET /public/oc/entity?id= (the single-id form; the
    // entity-changed channel pulls through the batch form entityViewsById): the same wire shape
    // an entity-update row used to carry, WITH the
    // four component detail slots. Resolves across
    // every loaded dimension of every map (a detail pull has no dimension context); the shared
    // 404 contract answers when the id is not live in the loaded world (the client drops the
    // fetch silently — the remove frames own deletion).
    @NonNull
    public OcInstanceView entityViewById(long entityId) {
        var instance = resolveEntity(entityId);

        if (instance != null)
            return entity(instance);

        // The id space is shared with buildings: the entity-changed frame carries building ids
        // (placement, damage, inventory changes) and the by-id pull must answer them too, or
        // the client could never learn a newly raised building outside a chunk refetch.
        var building = resolveBuilding(entityId);

        if (building != null)
            return building(building);

        throw OcServerCommandRejected.notFound("Entity " + entityId + " not found");
    }

    // The batch form behind GET /public/oc/entity?ids=a,b,c — the entity-changed channel's
    // pull side (a frame carries up to a few hundred moving or wounded ids; one request per id
    // would be a request storm). At most ENTITY_VIEWS_BATCH_CAP ids, answered as one row list
    // of the same OcInstanceView shape the single-id form answers. Every row is the tick
    // thread's last whole scan — the same snapshot the periodic verification serves, taken
    // after a whole tick and published whole, never a half-updated live read — so a frame's ids
    // always resolve to a state at least as fresh as the change that reported them; only an id
    // no scan of the current tick covers (spawned since) resolves live. Ids not live in the
    // loaded world are omitted from the answer, not 404s: one gone body in a batch must not
    // fail the other rows (the remove frames own deletion, the client drops misses silently).
    @NonNull
    public List<@NonNull OcInstanceView> entityViewsById(@NonNull List<@NonNull Long> entityIds) {
        if (entityIds.size() > ENTITY_VIEWS_BATCH_CAP)
            throw OcServerCommandRejected.badRequest(
                    "At most " + ENTITY_VIEWS_BATCH_CAP + " ids per entity batch");

        var tick = engine.getTick();
        var out = new ArrayList<@NonNull OcInstanceView>(entityIds.size());

        for (var entityId : entityIds) {
            var scanned = dirtyTracker.scannedEntityRow(tick, entityId);

            if (scanned != null) {
                out.add(scanned);
                continue;
            }
            try {
                out.add(entityViewById(entityId));
            } catch (@NonNull OcServerCommandRejected notLive) {
                // Not live in the loaded world: omitted, the rest of the batch still answers.
            }
        }
        return out;
    }

    // Restores the population of every chunk the engine loaded on its own. The engine pins
    // and loads chunks without the load-and-restore path (the origin chunk of every dimension,
    // the neighbors of a walking body), so after a restart those chunks stood empty while
    // their units and buildings waited in Mongo — the whole hell fortress, as it happens,
    // which lives in the pinned origin chunk. Runs on the tick thread, at one full-price
    // restore IO per tick: the candidate scan itself is cheap map bookkeeping, and the queued
    // chunks simply continue next tick instead of staging a whole sweep's worth of FTP+Mongo
    // reads inside one tick. A failed chunk keeps its queue place but backs off exponentially
    // (RESTORE_BACKOFF_START_TICKS doubling to RESTORE_BACKOFF_MAX_TICKS) — the old sweep
    // dropped it straight back into the candidate set, which turned a dead FTP edge into a
    // whole-price retry storm every few ticks.
    private void restoreEngineLoadedChunks() {
        var budget = RESTORE_IO_BUDGET_PER_TICK;

        for (var dimension : engine.dimensions()) {
            long dimensionId = dimensionIdOf(dimension);

            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }

                var key = chunkRestoreKey(dimensionId, chunk.getX(), chunk.getY());

                // Membership only — never document state: documents persist forever, and a
                // consumed-and-deleted document is the healthy end state of a restore.
                if (restoredChunks.contains(key) || restoreRequestedChunks.contains(key)) {
                    continue;
                }

                if (engine.getTick() < chunkRestoreRetryAfterTick.getOrDefault(key, 0L))
                    continue;

                try {
                    ensureChunkLoaded(dimension, dimensionId, chunk.getX(), chunk.getY());
                    chunkRestoreFailures.remove(key);
                    chunkRestoreRetryAfterTick.remove(key);
                } catch (@NonNull RuntimeException e) {
                    int failures = chunkRestoreFailures.merge(key, 1, Integer::sum);
                    chunkRestoreRetryAfterTick.put(key, engine.getTick() + restoreBackoffTicks(failures));
                    log.error("Chunk restore staging failed for {} ({}, {}); it retries in {} ticks",
                            dimensionId, chunk.getX(), chunk.getY(), restoreBackoffTicks(failures), e);
                }

                if (--budget <= 0)
                    return;
            }
        }
    }

    private void ensureChunkLoaded(@NonNull OcEngineDimension dimension, long dimensionId, long chunkX, long chunkY) {
        unloadedChunkView(dimension, dimensionId, chunkX, chunkY);
    }

    @NonNull
    private OcServerChunkView unloadedChunkView(@NonNull OcEngineDimension dimension, long dimensionId, long chunkX, long chunkY) {
        var meta = chunkMeta(dimensionId, chunkX, chunkY);
        var saved = chunkDao.find(meta);
        // Coordinate restore key: staged/complete membership lives across calls (the sweep and
        // racing REST views share it). The chunk is UNLOADED here, so a complete-mark is stale
        // (eviction dropped the bodies) and is cleared for a fresh restore this visit.
        var restoreKey = chunkRestoreKey(dimensionId, chunkX, chunkY);
        restoredChunks.remove(restoreKey);
        var inFlight = restoreRequestedChunks.contains(restoreKey);

        int[] indices;
        // 种子与代数校验：存档的世界种子与当前世界种子不同 = 旧世界的陈旧地形；存档的生成
        // 方案代数与当前方案不同 = 旧方案的陈旧地形（方案重写改变了高度场、分带与变体映
        // 射，同种子也会硬缝）。两者都按无存档处理（重新生成并以当前元数据覆盖存档），
        // 否则新旧世界/新旧方案的区块会在交界处硬缝拼接。
        if (saved.isPresent() && saved.get().seed() == engine.getSeed()
                && saved.get().generation() == CHUNK_GENERATION_VERSION) {
            indices = OcServerChunkCodec.decode(OcEngineApiChunk.DEFAULT_WIDTH,
                    OcEngineApiChunk.DEFAULT_HEIGHT, saved.get().tiles());
        } else {
            // Noise generation is pure (no engine state touched), so the REST thread may preview it;
            // the engine thread applies the same tiles again through the staging task below.
            var generated = dimension.getGenerator().generate(dimension, chunkX, chunkY);
            indices = OcServerChunkCodec.indicesOf(tileTypesOf(generated), tilePaletteService.getTileNames());
            chunkDao.save(meta, OcServerChunkCodec.encode(OcEngineApiChunk.DEFAULT_WIDTH,
                    OcEngineApiChunk.DEFAULT_HEIGHT, indices));
        }

        var tilesToApply = indices;
        // The chunk's persisted population, queried on this REST thread and handed to the staged
        // task as detached documents: after the tiles are applied the task re-stands them as live
        // instances, so a reloaded chunk (eviction, restart) keeps its entities and buildings.
        // Tile application first, restore second — setTile replaces the cell's tile instance and
        // would silently unstand a building placed before it.
        var originX = chunkX * OcEngineApiChunk.DEFAULT_WIDTH;
        var originY = chunkY * OcEngineApiChunk.DEFAULT_HEIGHT;
        var entityDocs = entityDao.findByDimensionIdAndXBetweenAndYBetween(dimensionId, originX,
                originX + OcEngineApiChunk.DEFAULT_WIDTH, originY,
                originY + OcEngineApiChunk.DEFAULT_HEIGHT);
        var buildingDocs = buildingDao.findByDimensionIdAndXBetweenAndYBetween(dimensionId, originX,
                originX + OcEngineApiChunk.DEFAULT_WIDTH, originY,
                originY + OcEngineApiChunk.DEFAULT_HEIGHT);

        // In-flight guard: another caller already staged this chunk's load — its task applies
        // the tiles and restores the population; this call answers the FTP view only (no Mongo
        // queries, no second task, no duplicate restore summaries).
        if (inFlight) {
            var view = baseChunkView(dimension, dimensionId, chunkX, chunkY, dimension.getTime());
            view.setIndices(List.of(box(indices)));
            view.setRenders(rendersOf(tilePaletteService.tileTableFor(dimension.getNameKey())));
            view.setPortals(portalsOf(dimension, dimensionId, chunkX, chunkY));
            return view;
        }

        engine.submit(stagedTask(() -> {
            // A chunk two racing REST views staged loads runs this body twice; the second run
            // must not replay the archive over the first run's ground — setTile replaces the
            // cell's tile instance and would silently unstand the buildings the first run just
            // restored. Tile application only when this task's load is the one creating the
            // chunk; the restore dedupes its instances either way. On any failure the staging
            // key is released (the outer catch rethrows after clearing) so the sweep can
            // re-stage the restore instead of the chunk staying stuck in flight forever.
            try {
                var fresh = !dimension.isLoadedChunk(chunkX, chunkY);
                var chunk = dimension.loadChunk(chunkX, chunkY);

                if (fresh) {
                    var tiles = OcServerChunkCodec.tilesOf(tilesToApply, tilePaletteService.getTileTable());
                    // Row major decode, matching the codec's contract (index = y * width + x, the
                    // same order indicesOf and tileTypesOf use): column i % width first, row i /
                    // width second. The previous transposed order silently mirrored every restored
                    // chunk across its diagonal — the client kept drawing the archive grid correctly
                    // while the engine world walked on different terrain.
                    for (int i = 0; i < tiles.size(); i++) {
                        chunk.setTile(i % OcEngineApiChunk.DEFAULT_WIDTH,
                                i / OcEngineApiChunk.DEFAULT_WIDTH, tiles.get(i));
                    }
                }
                // The restore bookkeeping is coordinate-keyed and the completion mark lands BEFORE
                // the summary log: the mark is what stops the sweep from re-staging this chunk, so
                // a log emitted before the mark would read like an in-flight loop after a crash
                // freeze (exactly the misreading the previous incident produced).
                var counts = restoreChunkInstances(dimension, chunk, entityDocs, buildingDocs);
                restoredChunks.add(restoreKey);
                restoreRequestedChunks.remove(restoreKey);
                // The view a client fetched before this restore ran carries no population: the
                // ready frame tells it to fetch again now that the chunk really holds its units
                // and buildings.
                tickCollector.chunkLoaded(dimensionId, chunkX, chunkY);
                log.info("Restored chunk ({}, {}) in dimension {}: {} entities, {} buildings, {} docs skipped",
                        chunkX, chunkY, dimensionId, counts[0], counts[1], counts[2]);
            } catch (@NonNull RuntimeException e) {
                // Release both keys so the sweep re-stages the restore next tick instead of
                // the chunk staying stuck in flight forever.
                restoreRequestedChunks.remove(restoreKey);
                restoredChunks.remove(restoreKey);
                throw e;
            }
        }));

        var view = baseChunkView(dimension, dimensionId, chunkX, chunkY, dimension.getTime());
        view.setIndices(List.of(box(indices)));
        // The archive only stores indices, so the renders rebuild straight from the tile table;
        // the table pins the same fixed colors the generator uses, which keeps both paths
        // identical. The hell recolor applies by dimension name, exactly like the live path.
        view.setRenders(rendersOf(tilePaletteService.tileTableFor(dimension.getNameKey())));
        // A chunk may be unloaded while one of its portals still stands (portals live on the
        // dimension and survive eviction), so the preview answers the same portal sweep.
        view.setPortals(portalsOf(dimension, dimensionId, chunkX, chunkY));
        return view;
    }

    // One single color render instruction per tile table entry, index aligned with the palette: the
    // instruction describes the tile type's look, the position rides the codec indices grid, and
    // the client instantiates per cell from the palette position. The render call passes a null
    // payload because tile rendering is type level and ignores the payload. The cast is the tile
    // render contract: tiles emit single color instructions, anything else is a broken render and
    // fails loudly here.
    @NonNull
    private List<@NonNull OcEngineApiSingleColorRenderInstruction> rendersOf(
            @NonNull List<@NonNull ? extends @NonNull OcEngineApiTile> tiles) {
        var out = new ArrayList<@NonNull OcEngineApiSingleColorRenderInstruction>(tiles.size());

        for (var tile : tiles) {
            out.add((OcEngineApiSingleColorRenderInstruction) tile.getRender().getInstruction(null));
        }

        return out;
    }

    @NonNull
    private OcServerChunkView baseChunkView(@NonNull OcEngineDimension dimension, long dimensionId,
            long chunkX, long chunkY, long creationDate) {
        var view = new OcServerChunkView();
        view.setDimensionId(dimensionId);
        view.setX(chunkX);
        view.setY(chunkY);
        view.setCreationDate(creationDate);
        view.setPalette(tilePaletteService.getTileNames());
        view.setPaletteTags(paletteTagsOf(dimension));
        view.setRenders(List.of());
        view.setEntities(List.of());
        view.setBuildings(List.of());
        return view;
    }

    // The tile-tag projection of a dimension's terrain palette: one list of tag name keys per
    // codec palette entry, in the same order (empty list when the tile type carries no tag).
    // Read off the dimension's live generator palette rather than the cached tile table: the
    // plugins stamp land/buildable/water onto the generator's own tile instances, and the hell
    // dimension has its own generator whose tiles must answer exactly like the surface's. The
    // spawn palette and the tile table share the codec order, so any size/name drift is a
    // programming error and fails loudly instead of serving misaligned tags.
    @NonNull
    private List<@NonNull List<@NonNull String>> paletteTagsOf(
            @NonNull OcEngineDimension dimension) {
        var names = tilePaletteService.getTileNames();
        var spawnPalette = dimension.getGenerator().getSpawnPalette();
        if (spawnPalette.size() != names.size()) {
            throw new IllegalStateException("spawn palette size " + spawnPalette.size()
                    + " does not match the codec table " + names.size());
        }
        var out = new ArrayList<@NonNull List<@NonNull String>>(spawnPalette.size());
        for (int i = 0; i < spawnPalette.size(); i++) {
            var tile = spawnPalette.get(i);
            if (!tile.getNameKey().equals(names.get(i))) {
                throw new IllegalStateException("spawn palette entry " + i + " is '"
                        + tile.getNameKey() + "' but the codec table expects '"
                        + names.get(i) + "'");
            }
            var tags = new ArrayList<@NonNull String>();
            for (var tag : tile.getTags()) {
                tags.add(tag.getNameKey());
            }
            out.add(List.copyOf(tags));
        }
        return out;
    }

    // The chunk's tile types as the flat row major array the codec maps: one entry per cell, read
    // off the live tile instances (getTileInstance(x, y).getType()). The archive stores the indices
    // this produces, so an FTP-restored chunk replays exactly the tiles that were saved.
    @NonNull
    private OcEngineApiTile[] tileTypesOf(@NonNull OcEngineChunk chunk) {
        var out = new OcEngineApiTile[OcEngineApiChunk.DEFAULT_WIDTH * OcEngineApiChunk.DEFAULT_HEIGHT];

        for (int tileY = 0; tileY < OcEngineApiChunk.DEFAULT_HEIGHT; tileY++) {
            for (int tileX = 0; tileX < OcEngineApiChunk.DEFAULT_WIDTH; tileX++) {
                out[tileY * OcEngineApiChunk.DEFAULT_WIDTH + tileX] =
                        chunk.getTileInstance(tileX, tileY).getType();
            }
        }

        return out;
    }

    @NonNull
    private List<@NonNull OcServerApiEntity> entitiesOf(long dimensionId, @NonNull OcEngineChunk chunk) {
        var out = new ArrayList<OcServerApiEntity>();

        for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
            out.add(entity(entity));
        }

        return out;
    }

    @NonNull
    private List<@NonNull OcServerApiBuilding> buildingsOf(long dimensionId, @NonNull OcEngineChunk chunk) {
        var out = new ArrayList<OcServerApiBuilding>();

        for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
            out.add(building(building));
        }

        return out;
    }

    // The placed portals of the dimension whose anchor tile falls into the chunk bounds, in
    // placement order. Portals stand on tiles like buildings but live on the dimension's placed
    // portal list (spawnPortal registers them there), so the anchor bounds decide membership —
    // this is what puts a gate into the chunk view of both the live and the archived path.
    @NonNull
    private List<@NonNull OcServerApiPortal> portalsOf(@NonNull OcEngineDimension dimension,
            long dimensionId, long chunkX, long chunkY) {
        var out = new ArrayList<OcServerApiPortal>();
        long originX = chunkX * OcEngineApiChunk.DEFAULT_WIDTH;
        long originY = chunkY * OcEngineApiChunk.DEFAULT_HEIGHT;

        for (var portal : dimension.getPortals()) {
            var location = portal.getLocation();
            if (location == null)
                continue;
            long x = location.getX();
            long y = location.getY();
            if (x >= originX && x < originX + OcEngineApiChunk.DEFAULT_WIDTH
                    && y >= originY && y < originY + OcEngineApiChunk.DEFAULT_HEIGHT) {
                out.add(portal(portal));
            }
        }

        return out;
    }

    // ---------- command translation helpers ----------

    @NonNull
    private OcEngineEntityInstance requireOwnedEntity(Long entityId, long playerId) {
        if (entityId == null)
            throw OcServerCommandRejected.badRequest("entityId is required");

        var entity = resolveEntity(entityId);

        if (entity == null)
            throw OcServerCommandRejected.notFound("entity i" + entityId + " not found");

        requireOwnedInstance(entity, playerId);
        return entity;
    }

    private void requireOwnedInstance(@NonNull OcEngineEntityInstance entity, long playerId) {
        var owner = entityOwners.get(apiId(entity.getId()));

        if (owner == null || owner != playerId)
            throw OcServerCommandRejected.forbidden("entity i" + apiId(entity.getId()) + " does not belong to player " + playerId);
    }

    private void requireOwnedOwner(Object owner, long playerId) {
        if (owner instanceof OcEngineEntityInstance entity)
            requireOwnedInstance(entity, playerId);
        // Buildings carry no owner yet; every player may act on a building's components.
    }

    @NonNull
    private <C> C requireComponent(Long componentId, @NonNull Class<C> expected, @NonNull String label) {
        if (componentId == null)
            throw OcServerCommandRejected.badRequest(label + " componentId is required");

        var component = resolveComponent(componentId);

        if (!expected.isInstance(component))
            throw OcServerCommandRejected.badRequest("component i" + componentId + " is not a " + label);

        return expected.cast(component);
    }

    @NonNull
    private OcEngineApiInventoryInstance requireInventory(Long inventoryId) {
        if (inventoryId == null)
            throw OcServerCommandRejected.badRequest("an inventory id is required");

        var inventory = resolveInventory(inventoryId);

        if (inventory == null)
            throw OcServerCommandRejected.notFound("inventory i" + inventoryId + " not found");

        return inventory;
    }

    // The source inventory gate of TRANSFER/LOAD/INSTRUCTION_SET: the inventory must carry an
    // inventory claim for the issuing player. Claims are registered when a host is claimed
    // (opening base spawn, claim()) and released when the host leaves the world, so an unclaimed
    // inventory — a foreign base's floor, a host that was never claimed — belongs to nobody and
    // answers the shared 403 contract.
    @NonNull
    private OcEngineApiInventoryInstance requireOwnedInventory(Long inventoryId, long playerId) {
        var inventory = requireInventory(inventoryId);

        var owner = inventoryOwners.get(apiId(inventory.getId()));

        if (owner == null || owner != playerId)
            throw OcServerCommandRejected.forbidden("inventory i" + apiId(inventory.getId())
                    + " does not belong to player " + playerId);

        return inventory;
    }

    // The construction-site gate for command translations: a host body still under
    // construction (the isBuilding ghost) refuses every operation — its production queues are
    // stalled, its floors are unpaid for and destruction is the only interaction it accepts.
    private void requireOperableHost(@Nullable Object owner) {
        if (owner instanceof OcEngineBuildingInstance building && building.isBuilding()) {
            throw OcServerCommandRejected.badRequest("Building is under construction");
        }
    }

    // The attack target: the nearest loaded entity within contact range of the position, falling
    // back to the building whose footprint covers the position (an OcEngineAttackOrder accepts
    // both — the chase follows the entity's live position or the building's footprint anchor).
    // Buildings carry no owner table, so a building under the cursor may be attacked by anyone;
    // the ownership check only ever applied to the attacking entity itself.
    private OcEngineApiInstanceAncestor<?> resolveTarget(
            @NonNull OcEngineDimension dimension, double x, double y) {
        OcEngineEntityInstance nearest = null;
        double nearestDistance = 1.5d;

        for (var raw : dimension.getLoadedChunks()) {
            if (!(raw instanceof OcEngineChunk chunk))
                continue;

            for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                var location = entity.getLocation();
                var distance = Math.hypot(location.getX() - x, location.getY() - y);

                if (distance <= nearestDistance) {
                    nearest = entity;
                    nearestDistance = distance;
                }
            }
        }

        if (nearest != null)
            return nearest;

        // No entity in range: the footprint sweep. The floored command tile must land inside the
        // building's width × height rectangle anchored at its top left corner.
        long tileX = (long) Math.floor(x);
        long tileY = (long) Math.floor(y);
        var seen = Collections.newSetFromMap(new IdentityHashMap<>());

        for (var raw : dimension.getLoadedChunks()) {
            if (!(raw instanceof OcEngineChunk chunk))
                continue;

            for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                if (!seen.add(building))
                    continue;

                var location = building.getLocation();
                long width = building.getType().getWidth();
                long height = building.getType().getHeight();

                if (tileX >= location.getX() && tileX < location.getX() + width
                        && tileY >= location.getY() && tileY < location.getY() + height)
                    return building;
            }
        }

        return null;
    }

    // ---------- instance resolution (loaded chunk traversal) ----------

    // ---------- instance resolution (loaded chunk traversal) ----------
    //
    // Every REST-thread lookup of a live instance goes through walkLoadedChunks: the chunk list
    // is the tick thread's published snapshot (immutable, replaced whole each tick — the same one
    // the save pass reads), never the live dimension collection, and a chunk's own lists are
    // still mutated by the tick, so a ConcurrentModificationException under the walk restarts it.
    // The lookups are read-only and idempotent, so restarting is always safe. Before this the
    // entity lookup alone retried; the building and component lookups walked the live tables and
    // answered 500 whenever a request landed while a chunk loaded or a body crossed a border
    // (forty of them in one play session, every one from resolveBuilding).

    // A recipe that names its users may only run on them: TRAIN and PRODUCE refuse a factory
    // type the recipe does not list (the client hides those recipes too, this is the server
    // side of the same rule). A recipe naming no users at all is open — older content and the
    // lean test content lean on it.
    private static void requireRecipeUser(@NonNull OcEngineApiFactory factoryType,
            @NonNull Iterable<? extends @NonNull OcEngineApiTypeAncestor> users,
            @NonNull String recipeKey) {
        boolean declared = false;
        for (var user : users) {
            declared = true;
            if (user.getNameKey().equals(factoryType.getNameKey()))
                return;
        }
        if (declared)
            throw OcServerCommandRejected.badRequest("recipe " + recipeKey
                    + " cannot run on factory " + factoryType.getNameKey());
    }

    private static final int RESOLVE_ATTEMPTS = 8;

    // Runs the visitor over every loaded chunk; restarts the whole walk when the tick thread
    // changes a list under it. Returns the visitor's non-null result, or null when nothing matched.
    //
    // The published snapshot is one tick old at most, and a chunk it lists may have been evicted
    // and re-loaded since (a portal crossing, a restore): its chunk OBJECT is then stale. So the
    // snapshot only supplies the coordinates, and every chunk is re-read from its dimension — a
    // listed chunk that is no longer loaded is skipped (never loaded back), a chunk loaded since
    // the snapshot is picked up by the live-collection fallback only when the snapshot is empty;
    // the next tick publishes it.
    @Nullable
    private <T> T walkLoadedChunks(@NonNull java.util.function.Function<@NonNull OcEngineChunk, @Nullable T> visitor) {
        for (int attempt = 0; attempt < RESOLVE_ATTEMPTS; attempt++) {
            try {
                return walkLoadedChunksOnce(visitor);
            } catch (java.util.ConcurrentModificationException raced) {
                Thread.onSpinWait();
            }
        }
        return walkLoadedChunksOnce(visitor);
    }

    @Nullable
    private <T> T walkLoadedChunksOnce(
            @NonNull java.util.function.Function<@NonNull OcEngineChunk, @Nullable T> visitor) {
        var snapshot = loadedChunkSnapshot;

        // Before the first tick (a fresh service, or a fixture that never ticks) no snapshot is
        // published yet: the live chunk collection is the only source, so it is walked directly —
        // the restart above covers a concurrent change just the same.
        if (snapshot.isEmpty()) {
            for (var dimension : engine.dimensions()) {
                for (var raw : dimension.getLoadedChunks()) {
                    if (!(raw instanceof OcEngineChunk chunk))
                        continue;

                    var found = visitor.apply(chunk);
                    if (found != null)
                        return found;
                }
            }
            return null;
        }

        for (var loaded : snapshot) {
            var listed = loaded.chunk();

            if (!loaded.dimension().isLoadedChunk(listed.getX(), listed.getY()))
                continue;

            var found = visitor.apply(loaded.dimension().loadChunk(listed.getX(), listed.getY()));
            if (found != null)
                return found;
        }
        return null;
    }

    // The live entity instance with the api id, or null. Instances live in loaded chunk lists.
    private OcEngineEntityInstance resolveEntity(Long entityId) {
        if (entityId == null)
            return null;

        var engineId = engineId(entityId);
        return walkLoadedChunks(chunk -> {
            for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                if (entity.getId().equals(engineId))
                    return entity;
            }
            return null;
        });
    }

    // The live building instance with the api id, or null — the forced-save flush resolves the
    // buildings a restore stood (the entity twin is resolveEntity).
    private OcEngineBuildingInstance resolveBuilding(Long buildingId) {
        if (buildingId == null)
            return null;

        var engineId = engineId(buildingId);
        return walkLoadedChunks(chunk -> {
            for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                if (building.getId().equals(engineId))
                    return building;
            }
            return null;
        });
    }

    // Any component instance (factory, carrier, portal, builder, turret, inventory) by api id.
    // Placed portals live on the dimension (spawnPortal registers them there), so each dimension
    // list is scanned alongside its chunk hosts.
    private Object resolveComponent(Long componentId) {
        if (componentId == null)
            return null;

        var engineId = engineId(componentId);

        // Placed gates sit on the dimension, a list the tick thread appends to (a gate site
        // completing) — copied before the walk for the same reason as the chunk lists.
        for (var dimension : engine.dimensions()) {
            for (var portal : List.copyOf(dimension.getPortals())) {
                if (portal.getId().equals(engineId))
                    return portal;
            }
        }

        return walkLoadedChunks(chunk -> {
            for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                var found = componentIn(engineId, entity.getFactories(), entity.getCarriers(),
                        entity.getPortals(), entity.getBuilders(), entity.getTurrets(),
                        entity.getInventories());
                if (found != null)
                    return found;
            }
            for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                var found = componentIn(engineId, building.getFactories(), building.getCarriers(),
                        building.getPortals(), building.getBuilders(), building.getTurrets(),
                        building.getInventories());
                if (found != null)
                    return found;
            }
            return null;
        });
    }

    @SafeVarargs
    private Object componentIn(@NonNull String engineId, @NonNull List<?>... componentLists) {
        for (var list : componentLists) {
            for (Object component : list) {
                if (component instanceof OcEngineApiInstanceAncestor<?> instance
                        && instance.getId().equals(engineId))
                    return component;
            }
        }

        return null;
    }

    // The live inventory instance with the api id, searching entities and buildings.
    private OcEngineApiInventoryInstance resolveInventory(Long inventoryId) {
        if (inventoryId == null)
            return null;

        var engineId = engineId(inventoryId);

        for (OcEngineDimension dimension : engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    for (var inventory : entity.getInventories()) {
                        if (inventory.getId().equals(engineId))
                            return inventory;
                    }
                }

                for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    for (var inventory : building.getInventories()) {
                        if (inventory.getId().equals(engineId))
                            return inventory;
                    }
                }
            }
        }

        return null;
    }

    // The entity or building instance that owns the inventory. Inventories carry no back reference,
    // so this walks the loaded world once — fine at the current world sizes.
    private Object ownerOf(@NonNull OcEngineApiInventoryInstance inventory) {
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getInventories().contains(inventory))
                        return entity;
                }

                for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    if (building.getInventories().contains(inventory))
                        return building;
                }
            }
        }

        return null;
    }

    // The item type by name; a server-side placeholder keeps unknown names working (match by name).
    @NonNull
    private OcEngineItem resolveItem(@NonNull String name) {
        var item = engine.registryOf(OcEngineApiItem.class).get(name);

        if (item instanceof OcEngineItem concrete)
            return concrete;

        return new OcEngineItem(name, "Server-side placeholder for the item " + name + ".", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
    }

    // The item tag by name; a server-side placeholder keeps unknown tag names working.
    @NonNull
    private OcEngineItemTag resolveItemTag(@NonNull String name) {
        var tag = engine.registryOf(OcEngineApiItemTag.class).get(name);

        if (tag instanceof OcEngineItemTag concrete)
            return concrete;

        return new OcEngineItemTag(name, "Server-side placeholder for the tag " + name + ".", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
    }

    // The crafting recipe by name.
    @NonNull
    private OcEngineRecipe requireRecipe(String recipeName) {
        var recipe = engine.registryOf(OcEngineApiRecipe.class)
                .get(requireText(recipeName, "recipeName"));

        if (recipe instanceof OcEngineRecipe concrete)
            return concrete;

        throw OcServerCommandRejected.notFound("recipe '" + recipeName + "' not found");
    }

    // The build recipe by name, with a fallback that matches the recipe whose output building type
    // is named recipeName (the command slot is documented both ways).
    @NonNull
    private OcEngineBuildRecipe requireBuildRecipe(String recipeName) {
        var name = requireText(recipeName, "recipeName");
        var recipe = engine.registryOf(OcEngineApiBuildRecipe.class).get(name);

        if (recipe instanceof OcEngineBuildRecipe concrete)
            return concrete;

        for (var candidate : engine.registryOf(OcEngineApiBuildRecipe.class).values()) {
            if (candidate instanceof OcEngineBuildRecipe concrete
                    && concrete.getOutput().getNameKey().equals(name))
                return concrete;
        }

        throw OcServerCommandRejected.notFound("build recipe '" + recipeName + "' not found");
    }

    // ---------- small validation helpers ----------

    @NonNull
    private OcEngineDimension requireDimension(Long dimensionId) {
        var dimensions = engine.dimensions();
        long id = dimensionId == null ? -1 : dimensionId;

        if (id < 0 || id >= dimensions.size())
            throw OcServerCommandRejected.badRequest("unknown dimension " + dimensionId);

        return dimensions.get((int) id);
    }

    private double requireNumber(Double value, @NonNull String name) {
        if (value == null)
            throw OcServerCommandRejected.badRequest(name + " is required");

        return value;
    }

    private long requireTile(Double value, @NonNull String name) {
        return (long) Math.floor(requireNumber(value, name));
    }

    @NonNull
    private String requireText(String value, @NonNull String name) {
        if (value == null || value.isBlank())
            throw OcServerCommandRejected.badRequest(name + " is required");

        return value;
    }

    // Parses the non-negative decimal integer an amount slot carries into the engine quantity
    // type. The grammar is deliberately plain BigInteger: no scientific shorthand, no towers —
    // anything else fails the command with the shared 400 contract.
    @NonNull
    private OcGggIntegerNumber requireNatural(String amount) {
        var text = requireText(amount, "amount");

        BigInteger value;
        try {
            value = new BigInteger(text);
        } catch (@NonNull NumberFormatException e) {
            throw OcServerCommandRejected.badRequest("amount '" + text + "' is not a natural number");
        }

        if (value.signum() < 0)
            throw OcServerCommandRejected.badRequest("amount '" + text + "' is not a natural number");

        return OcGggBigIntegerNumber.of(value);
    }

    @NonNull
    private OcEngineApiInstructionMode parseMode(String mode) {
        try {
            return OcEngineApiInstructionMode.fromJson(requireText(mode, "instructionMode"));
        } catch (@NonNull IllegalArgumentException e) {
            throw OcServerCommandRejected.badRequest("instructionMode '" + mode + "' is not a mode");
        }
    }

    @NonNull
    private List<@NonNull String> orEmpty(List<String> tags) {
        return tags == null ? List.of() : tags;
    }

    // ---------- id and dimension plumbing ----------

    // Engine instance id "i<n>" to the api numeric id.
    public static long apiId(@NonNull String engineId) {
        if (engineId.length() < 2 || engineId.charAt(0) != 'i')
            throw new IllegalStateException("engine instance id '" + engineId + "' is not in the i<n> form");

        return Long.parseLong(engineId.substring(1));
    }

    // The api numeric id back to the engine instance id form.
    public static String engineId(long apiId) {
        return "i" + apiId;
    }

    // The dimension's ordinal in the flattened dimension list; identity based.
    public long dimensionIdOf(@NonNull OcEngineDimension dimension) {
        long id = 0;

        for (var candidate : engine.dimensions()) {
            if (candidate == dimension)
                return id;

            id++;
        }

        return -1;
    }

    @NonNull
    // The world seed and the generation scheme stamp the chunk meta at the one factory every
    // archive read and write goes through: an archive from an older world (a fresh world doc
    // means a fresh seed) or from an older scheme is stale terrain and must not seam against
    // live-generated chunks.
    private OcServerApiChunkMeta chunkMeta(long dimensionId, long chunkX, long chunkY) {
        var meta = new OcServerApiChunkMeta();
        meta.setDimensionId(dimensionId);
        meta.setX(chunkX);
        meta.setY(chunkY);
        meta.setSeed(engine.getSeed());
        meta.setGeneration(CHUNK_GENERATION_VERSION);
        return meta;
    }

    private static Integer[] box(int[] indices) {
        var boxed = new Integer[indices.length];

        for (int i = 0; i < indices.length; i++) {
            boxed[i] = indices[i];
        }

        return boxed;
    }

    // ---------- DTO conversion (the dirty tracker converter implementation) ----------

    // The entity payload straight off the instance's precise location (getLocation()): the
    // dimension id is the location dimension's ordinal, x/y the double tile coordinates. The
    // location is the single source of truth — an instance standing in a chunk always carries one,
    // so no caller-supplied dimension bookkeeping is needed. radius comes off the type (the web
    // client draws selection circles with it). health/shield render as decimal
    // strings (the server only deals in exact quantities). The component summary (factory,
    // carrier, inventories, builder) is filled from the live instance components — every payload
    // path (REST chunk entities, WS snapshot, dirty tracker push lines) shares this converter, so
    // the client's selection panel reads the details straight off the rows it already receives.
    @Override
    public @NonNull OcServerApiEntity entity(@NonNull OcEngineEntityInstance instance) {
        var location = instance.getLocation();
        var dto = new OcServerApiEntity();
        dto.setId(apiId(instance.getId()));
        dto.setTypeName(instance.getType().getNameKey());
        dto.setDimensionId(dimensionIdOf((OcEngineDimension) location.getDimension()));
        dto.setX(location.getX());
        dto.setY(location.getY());
        dto.setRotation(instance.getRotation());
        dto.setRadius(instance.getType().getRadius());
        dto.setHealth(decimal(instance.getHealth()));
        dto.setShield(decimal(instance.getShield()));
        dto.setFactory(factorySummary(instance.getFactories()));
        dto.setCarriers(carrierSummaries(instance));
        dto.setInventories(inventorySummaries(instance.getInventories()));
        dto.setBuilder(builderSummary(instance));
        dto.setPortals(instance.getPortals().isEmpty() ? null
                : portalSummaries(instance.getPortals()));
        dto.setOwnerId(entityOwners.get(apiId(instance.getId())));
        // Team lives on the TYPE for entities (instances inherit it); buildings carry it per instance.
        dto.setTeam(instance.getType().getTeam().getNameKey());
        var firstTurret = instance.getTurrets().isEmpty() ? null : instance.getTurrets().get(0);
        dto.setTurretRotation(firstTurret == null ? null : firstTurret.getRotation());
        dto.setMaxHealth(decimal(instance.getType().getMaxHealth()));
        dto.setMaxShield(decimal(instance.getType().getMaxShield()));
        return dto;
    }

    // The first factory component as the panel's production slot; null without one. The recipe
    // slot mirrors the executing order (production or train) and nulls while the queue is idle.
    // Shared by the entity and the building payloads — both hosts expose the same component list.
    private OcServerApiEntity.Factory factorySummary(
            @NonNull List<? extends @NonNull OcEngineApiFactoryInstance> factories) {
        if (factories.isEmpty())
            return null;

        var first = (OcEngineFactoryInstance) factories.get(0);
        var summary = new OcServerApiEntity.Factory();
        summary.setId(apiId(first.getId()));
        summary.setTypeName(first.getType().getNameKey());
        summary.setBatchSize(decimal(first.getType().getBatchSize()));
        summary.setSpeedMultiplier(decimal(first.getType().getSpeedMultiplier()));
        summary.setRecipeName(executingRecipeName(first));
        return summary;
    }

    // The registry key of the executing production/train recipe, null while idle.
    private String executingRecipeName(@NonNull OcEngineFactoryInstance factory) {
        var current = factory.getOrderQueue().getCurrent().get().orElse(null);

        if (current instanceof OcEngineApiProductionOrder production)
            return production.getRecipe().getNameKey();
        if (current instanceof OcEngineApiTrainOrder train)
            return train.getRecipe().getNameKey();
        return null;
    }

    // Every carrier component with its boarded bodies grouped by type, its hold capacity and
    // its used crew slots (decimal strings); null without a carrier. The client draws one
    // capacity bar per carrier from these figures.
    private List<OcServerApiEntity.Carrier> carrierSummaries(
            @NonNull OcEngineEntityInstance instance) {
        if (instance.getCarriers().isEmpty())
            return null;

        var summaries = new ArrayList<OcServerApiEntity.Carrier>();
        for (var raw : instance.getCarriers()) {
            var carrier = (OcEngineCarrierInstance) raw;
            var counts = new LinkedHashMap<String, Long>();
            for (var passenger : carrier.getEntities()) {
                counts.merge(passenger.getType().getNameKey(), 1L, Long::sum);
            }
            var cargo = new ArrayList<OcServerApiEntity.CargoEntry>();
            for (var entry : counts.entrySet()) {
                var cargoEntry = new OcServerApiEntity.CargoEntry();
                cargoEntry.setTypeName(entry.getKey());
                cargoEntry.setCount(entry.getValue());
                cargo.add(cargoEntry);
            }
            var summary = new OcServerApiEntity.Carrier();
            summary.setId(apiId(carrier.getId()));
            summary.setCargo(cargo);
            summary.setMaxSize(decimal(carrier.getType().getMaxSize()));
            summary.setUsedSpace(decimal(carrier.getUsedSpace()));
            summaries.add(summary);
        }
        return summaries;
    }

    // One summary per inventory component with up to INVENTORY_ITEMS_CAP item entries; more
    // entries truncate the list and set the truncated flag, so a stocked warehouse floor never
    // bloats a frame. Null when the host carries no inventory. Shared by the entity and the
    // building payloads — both hosts expose the same component list.
    private List<OcServerApiEntity.Inventory> inventorySummaries(
            @NonNull List<? extends @NonNull OcEngineApiInventoryInstance> inventories) {
        if (inventories.isEmpty())
            return null;

        var summaries = new ArrayList<OcServerApiEntity.Inventory>();
        for (var inventory : inventories) {
            var summary = new OcServerApiEntity.Inventory();
            summary.setId(apiId(inventory.getId()));
            var stacks = inventory.getItems();
            var items = new ArrayList<OcServerApiEntity.ItemEntry>();
            for (int i = 0; i < stacks.size() && i < INVENTORY_ITEMS_CAP; i++) {
                var stack = stacks.get(i);
                items.add(new OcServerApiEntity.ItemEntry(stack.getType().getNameKey(),
                        decimal(stack.getAmount())));
            }
            summary.setItems(items);
            summary.setTruncated(stacks.size() > INVENTORY_ITEMS_CAP);
            summaries.add(summary);
        }
        return summaries;
    }

    // The first builder component as the panel's build slot; null without one.
    private OcServerApiEntity.Builder builderSummary(@NonNull OcEngineEntityInstance instance) {
        if (instance.getBuilders().isEmpty())
            return null;

        var first = (OcEngineBuilderInstance) instance.getBuilders().get(0);
        var summary = new OcServerApiEntity.Builder();
        summary.setId(apiId(first.getId()));
        summary.setSpeed(decimal(first.getType().getSpeed()));
        return summary;
    }

    // The persistence variant of entity(): the same document shape with the inventory item lists
    // uncapped. The wire rows truncate at INVENTORY_ITEMS_CAP to keep every pushed row slim, but
    // the saved document must carry the whole floor — it is the only source a chunk reload (or a
    // restart) restores the stock from. truncated stays false: nothing was cut.
    @Override
    public @NonNull OcServerApiEntity entityDoc(@NonNull OcEngineEntityInstance instance) {
        var doc = entity(instance);
        doc.setInventories(fullInventoryDocs(instance.getInventories()));
        return doc;
    }

    // The persistence variant of building(): entityDoc's contract on the building payload.
    @Override
    public @NonNull OcServerApiBuilding buildingDoc(@NonNull OcEngineBuildingInstance instance) {
        var doc = building(instance);
        doc.setInventories(fullInventoryDocs(instance.getInventories()));
        return doc;
    }

    // One uncapped inventory document per inventory component: the full items list of the live
    // instance. Save and restore are symmetric — this is the write half, restoreInventories the
    // read half.
    @NonNull
    private List<OcServerApiEntity.Inventory> fullInventoryDocs(
            @NonNull List<? extends @NonNull OcEngineApiInventoryInstance> inventories) {
        var docs = new ArrayList<OcServerApiEntity.Inventory>(inventories.size());

        for (var inventory : inventories) {
            var doc = new OcServerApiEntity.Inventory();
            doc.setId(apiId(inventory.getId()));
            var items = new ArrayList<OcServerApiEntity.ItemEntry>();
            for (var stack : inventory.getItems()) {
                items.add(new OcServerApiEntity.ItemEntry(stack.getType().getNameKey(),
                        decimal(stack.getAmount())));
            }
            doc.setItems(items);
            doc.setTruncated(false);
            docs.add(doc);
        }

        return docs;
    }

    // The building payload straight off the instance's anchor location (getLocation()): the
    // dimension id is the location dimension's ordinal, x/y the long anchor tile coordinates
    // (top left corner of the footprint). The component summary (factory, inventories) mirrors
    // the entity payload's and is filled from the building's live components — every payload
    // path (REST chunk rows, WS building change lines, persisted documents) shares this
    // converter, so the client's building panel reads the factory slot and the floor contents
    // straight off the rows it already receives.
    @Override
    public @NonNull OcServerApiBuilding building(@NonNull OcEngineBuildingInstance instance) {
        var location = instance.getLocation();
        var dto = new OcServerApiBuilding();
        dto.setId(apiId(instance.getId()));
        dto.setTypeName(instance.getType().getNameKey());
        dto.setDimensionId(dimensionIdOf((OcEngineDimension) location.getDimension()));
        dto.setX(location.getX());
        dto.setY(location.getY());
        dto.setWidth(instance.getType().getWidth());
        dto.setHeight(instance.getType().getHeight());
        dto.setHealth(decimal(instance.getHealth()));
        dto.setShield(decimal(instance.getShield()));
        dto.setFactory(factorySummary(instance.getFactories()));
        dto.setInventories(inventorySummaries(instance.getInventories()));
        dto.setPortals(instance.getPortals().isEmpty() ? null
                : portalSummaries(instance.getPortals()));
        dto.setOwnerId(buildingOwner(instance));
        dto.setBuilding(instance.isBuilding());
        dto.setTeam(instance.getTeam().getNameKey());
        var firstTurret = instance.getTurrets().isEmpty() ? null : instance.getTurrets().get(0);
        dto.setTurretRotation(firstTurret == null ? null : firstTurret.getRotation());
        dto.setMaxHealth(decimal(instance.getType().getMaxHealth()));
        dto.setMaxShield(decimal(instance.getType().getMaxShield()));
        return dto;
    }

    // Registers a building's ownership: the building record plus its inventory components.
    private void claimBuilding(long buildingApiId, long playerId,
            @NonNull OcEngineBuildingInstance building) {
        buildingOwners.put(buildingApiId, playerId);
        claimInventories(buildingApiId, playerId, building.getInventories());
    }

    // The owner of a building: the building record first, else whoever holds the claim on its
    // first claimed inventory. A building neither raised by a player nor restored with an owner
    // is nobody's.
    @Nullable
    private Long buildingOwner(@NonNull OcEngineBuildingInstance building) {
        var recorded = buildingOwners.get(apiId(building.getId()));

        if (recorded != null)
            return recorded;

        for (var inventory : building.getInventories()) {
            var owner = inventoryOwners.get(apiId(inventory.getId()));

            if (owner != null)
                return owner;
        }

        return null;
    }

    // The portal payload: the component id (the PORTAL command's componentId slot), the anchor
    // tile integers, the destination link and the quantized flow budget — the destination slots
    // stay null while the gate is unlinked (the portal system then skips it). A placed portal
    // always carries its location; the null guard only covers an instance that never went
    // through spawnPortal.
    @Override
    public @NonNull OcServerApiPortal portal(@NonNull OcEnginePortalInstance portal) {
        var dto = new OcServerApiPortal();
        dto.setId(apiId(portal.getId()));
        dto.setTypeName(portal.getType().getNameKey());
        dto.setFlow(decimal(quantizedFlow(portal.getFlow(), portal.getType().getMaxFlow())));
        dto.setMaxFlow(decimal(portal.getType().getMaxFlow()));

        var location = portal.getLocation();
        if (location == null)
            return dto;

        dto.setDimensionId(dimensionIdOf((OcEngineDimension) location.getDimension()));
        dto.setX(location.getX());
        dto.setY(location.getY());

        var destination = portal.getDestination();
        if (destination != null) {
            dto.setDestinationDimensionId(
                    dimensionIdOf((OcEngineDimension) destination.getDimension()));
            dto.setDestinationX(destination.getX());
            dto.setDestinationY(destination.getY());
        }
        return dto;
    }

    // The persistence variant of portal(): the same identity (type, dimension, anchor and
    // destination link) with the EXACT flow budget — the wire payload quantizes it, a restored
    // gate must not start on a rounded budget.
    @Override
    public @NonNull OcServerApiPortalDoc portalDoc(@NonNull OcEnginePortalInstance portal) {
        var doc = new OcServerApiPortalDoc();
        doc.setId(apiId(portal.getId()));
        doc.setTypeName(portal.getType().getNameKey());
        doc.setFlow(decimal(portal.getFlow()));

        var location = portal.getLocation();
        if (location == null)
            return doc;

        doc.setDimensionId(dimensionIdOf((OcEngineDimension) location.getDimension()));
        doc.setX(location.getX());
        doc.setY(location.getY());

        var destination = portal.getDestination();
        if (destination != null) {
            doc.setDestinationDimensionId(
                    dimensionIdOf((OcEngineDimension) destination.getDimension()));
            doc.setDestinationX(destination.getX());
            doc.setDestinationY(destination.getY());
        }
        return doc;
    }

    // The exact decimal spelling of an engine quantity — the wire contract for every String-typed
    // amount/health/shield field. The server only mints exact values (requireNatural parses
    // decimal integers), so a beyond-scale quantity is a bug and fails loudly here.
    @NonNull
    public static String decimal(@NonNull OcGggIntegerNumber value) {
        return value.asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .orElseThrow(() -> new IllegalStateException(
                        "quantity is beyond the exact range the server serves"))
                .toString();
    }

    // The flow wire step: a portal budget reports at most 20 steps below full, so a refill or a
    // drain changes the wire value on a step crossing only, never every tick.
    public static final int PORTAL_FLOW_STEPS = 20;

    // Quantizes a portal flow to the wire step — max(5% of the budget, 1 unit), whichever is
    // larger — so a budget that refills every tick only changes the payload on a step crossing.
    // A full budget (or a budget of zero, which never draws a bar) reports exactly; a budget
    // smaller than the step count already moves in units larger than 5% and reports exactly too.
    // Excess beyond the exact range keeps the exact decimal spelling (decimal() then fails loudly
    // like every other quantity).
    @NonNull
    public static OcGggIntegerNumber quantizedFlow(@NonNull OcGggIntegerNumber flow,
            @NonNull OcGggIntegerNumber maxFlow) {
        var max = maxFlow.asBigIntegerNumber().map(OcGggBigIntegerNumber::getBigInteger);
        var current = flow.asBigIntegerNumber().map(OcGggBigIntegerNumber::getBigInteger);
        if (max.isEmpty() || current.isEmpty())
            return flow;

        BigInteger ceiling = max.get();
        BigInteger value = current.get();
        BigInteger steps = BigInteger.valueOf(PORTAL_FLOW_STEPS);
        if (ceiling.signum() <= 0 || value.compareTo(ceiling) >= 0 || ceiling.compareTo(steps) < 0)
            return flow;

        // The step rounds down, so the steps never overshoot the ceiling; the last step to full
        // is the exact report above.
        BigInteger step = ceiling.divide(steps);
        return OcGggBigIntegerNumber.of(value.divide(step).multiply(step));
    }

    // One entry per portal component of the host (entities and buildings expose the same
    // component list): the component id slot and the quantized flow budget for the client's
    // flow bars; null while the host mounts none.
    @Nullable
    private OcServerApiEntity.Portal portalSummary(@NonNull OcEnginePortalInstance portal) {
        var summary = new OcServerApiEntity.Portal();
        summary.setId(apiId(portal.getId()));
        summary.setFlow(decimal(quantizedFlow(portal.getFlow(), portal.getType().getMaxFlow())));
        summary.setMaxFlow(decimal(portal.getType().getMaxFlow()));
        return summary;
    }

    @NonNull
    private List<OcServerApiEntity.Portal> portalSummaries(
            @NonNull List<? extends @NonNull OcEngineApiPortalInstance> portals) {
        if (portals.isEmpty())
            return List.of();

        var out = new ArrayList<OcServerApiEntity.Portal>();
        for (var portal : portals)
            out.add(portalSummary((OcEnginePortalInstance) portal));
        return out;
    }

}
