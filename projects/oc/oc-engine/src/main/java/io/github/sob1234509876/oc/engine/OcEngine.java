package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableQueue;
import io.github.sob1234509876.oc.collection.OccObservableSet;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiEngine;
import io.github.sob1234509876.oc.engine.api.OcEngineApiMap;
import io.github.sob1234509876.oc.engine.api.OcEngineApiRegistry;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipe;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrier;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventory;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiWeather;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.api.i18n.OcEngineApiLanguagePack;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstruction;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.engine.instruction.OcEngineInstructionSystem;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkLoadingSystem;
import io.github.sob1234509876.oc.engine.sim.OcEngineCombatSystem;
import io.github.sob1234509876.oc.engine.sim.OcEngineGridSpatialIndex;
import io.github.sob1234509876.oc.engine.sim.OcEngineLogisticSystem;
import io.github.sob1234509876.oc.engine.sim.OcEngineMovementSystem;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import io.github.sob1234509876.oc.engine.sim.OcEngineOrderProgressSystem;
import io.github.sob1234509876.oc.engine.sim.OcEnginePathFinder;
import io.github.sob1234509876.oc.engine.sim.OcEnginePortalSystem;
import io.github.sob1234509876.oc.engine.sim.OcEngineRegenerationSystem;
import io.github.sob1234509876.oc.engine.sim.OcEngineSystemPipeline;
import io.github.sob1234509876.oc.engine.sim.OcEngineTaskSystem;
import io.github.sob1234509876.oc.engine.render.OcEngineSingleColorRender;
import lombok.Getter;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;

// The engine implementation: one deterministic, single threaded simulation step per tick() call,
// plus a handoff surface (submit, register, cancelInstruction) that REST/WS threads may call
// between ticks.
//
// Thread contract. The engine is not thread safe and only the engine thread may call tick(); the
// handoff methods stage their inputs in concurrent queues, and the tick drains them at a well
// defined point (start of tick). Mutating world state from any other thread is unsupported — the
// observable collections make state readable everywhere, but writable only on the engine thread.
//
// Tick phases. tick() runs: handoff drain, then the pipeline in its assembled list order (chunk
// loading with streaming route prefetch and LRU eviction, task system, movement, combat, order
// progress, logistic, portal, regeneration, instruction system), then nextTick().
@Getter
public class OcEngine implements OcEngineApiEngine {

    @NonNull
    private final String nameKey;

    @NonNull
    private final String descriptionKey;

    private final long creationTime;

    // World seed for the default dimension's noise generator.
    private final long seed;

    // Streaming budget: the total number of chunks kept loaded across all dimensions before the
    // chunk loading system's LRU pass evicts the oldest untouched ones. Engine thread only.
    private final int maxLoadedChunks;

    private final AtomicLong instanceIds = new AtomicLong();

    private boolean isInit;

    private long tick;

    @NonNull
    private final OccObservableQueue<@NonNull OcEngineApiTask> taskQueue = Occ.queue();

    @NonNull
    private final OcEngineRegistries registries = new OcEngineRegistries();

    @NonNull
    private final OccObservableSet<@NonNull OcEngineApiMap> maps = Occ.set();

    // Handoff staging: tasks REST/WS threads submitted, drained into taskQueue on tick.
    @NonNull
    private final ConcurrentLinkedQueue<@NonNull OcEngineApiTask> pendingTasks = new ConcurrentLinkedQueue<>();

    // Handoff staging: instruction registrations and cancellations, applied on tick.
    @NonNull
    private final ConcurrentLinkedQueue<@NonNull Object> pendingInstructionOps = new ConcurrentLinkedQueue<>();

    // Spatial broad phase per dimension, rebuilt every tick by the chunk loading system.
    @NonNull
    private final Map<OcEngineApiDimension, OcEngineGridSpatialIndex> spatialIndexes = new HashMap<>();

    @NonNull
    private final OcEngineSystemPipeline pipeline;

    @NonNull
    private final OcEngineMovementSystem movementSystem = new OcEngineMovementSystem();

    @NonNull
    private final OcEngineCombatSystem combatSystem = new OcEngineCombatSystem();

    @NonNull
    private final OcEngineOrderProgressSystem orderProgressSystem = new OcEngineOrderProgressSystem();

    @NonNull
    private final OcEngineLogisticSystem logisticSystem = new OcEngineLogisticSystem();

    @NonNull
    private final OcEnginePortalSystem portalSystem = new OcEnginePortalSystem();

    // Handoff op: register a standing instruction.
    private record RegisterInstruction(@NonNull OcEngineApiInstruction instruction) {
    }

    // Handoff op: cancel the standing instruction registered under the name.
    private record CancelInstruction(@NonNull String name) {
    }

    // Default streaming budget: the loaded chunks kept across all dimensions before LRU eviction.
    public static final int DEFAULT_MAX_LOADED_CHUNKS = 256;

    // The engine's own world names: init() builds the default map and surface dimension under
    // them. The hell names name the underworld map/dimension the content plugins hang off the
    // same engine; they are sunk here (instead of living plugin privately) so the server's
    // dimension-aware palette logic and the plugins resolve one shared constant.
    public static final String SURFACE_MAP_NAME = "overworld";
    public static final String SURFACE_DIMENSION_NAME = "surface";
    public static final String HELL_MAP_NAME = "hell";
    public static final String HELL_DIMENSION_NAME = "hell";

    // The engine built-in content names, in two shapes: the short registry names above (the
    // texture asset paths and log lines keep using the readable short form) and the registry
    // keys below, which follow the oc.engine.<kind>.<name> convention. A type's nameKey IS its
    // registry key and its lang key at once — the display text lives in the language packs
    // (lang/engine_en_US.properties for the built-ins), not on the type.
    public static final String PLAYER_ENTITY_NAME = "player";
    public static final String WAREHOUSE_BUILDING_NAME = "warehouse";
    public static final String IRON_ORE_ITEM_NAME = "iron-ore";
    public static final String IRON_INGOT_ITEM_NAME = "iron-ingot";
    public static final String PLAYER_ENTITY_KEY = "oc.engine.entity.player";
    public static final String CREATIVE_PLAYER_ENTITY_KEY =
            OcEngineApiEntity.CREATIVE_PLAYER_ENTITY_KEY;
    public static final String WAREHOUSE_BUILDING_KEY = "oc.engine.building.warehouse";
    public static final String IRON_ORE_ITEM_KEY = "oc.engine.item.iron-ore";
    public static final String IRON_INGOT_ITEM_KEY = "oc.engine.item.iron-ingot";

    // The language codes of the built-in packs init() registers; plugins override or
    // complement them with their own packs through the i18n registry.
    public static final String DEFAULT_LANGUAGE_NAME = "en-US";
    public static final String CHINESE_LANGUAGE_NAME = "zh-CN";
    private static final String BUILT_IN_BUNDLE_BASE_NAME = "lang.engine";

    // The built-in player's flat look: bright gold reads on every one of the six noise terrain
    // colors (green grass, blue water, grey rock included).
    public static final String PLAYER_RENDER_COLOR = "#ffd24a";

    // Creates an uninitialised engine with the default seed; call init() before ticking.
    public OcEngine() {
        this(0L);
    }

    // Delegates with the default DEFAULT_MAX_LOADED_CHUNKS budget.
    public OcEngine(long seed) {
        this(seed, DEFAULT_MAX_LOADED_CHUNKS);
    }

    // Hand-written: assembles the system pipeline, which @RequiredArgsConstructor cannot express.
    // The server batch wires its max-loaded-chunks property through this constructor.
    public OcEngine(long seed, int maxLoadedChunks) {
        this.nameKey = "engine";
        this.descriptionKey = "Omni Com deterministic RTS engine";
        this.creationTime = System.currentTimeMillis();
        this.seed = seed;
        this.maxLoadedChunks = maxLoadedChunks;
        // Explicit list orchestration: the list order IS the execution order. To slot a new system
        // in, place it at the matching position of this list — there are no phase numbers anymore.
        pipeline = new OcEngineSystemPipeline(List.of(
                new OcEngineChunkLoadingSystem(),
                new OcEngineTaskSystem(logisticSystem, portalSystem),
                movementSystem,
                combatSystem,
                orderProgressSystem,
                logisticSystem,
                portalSystem,
                new OcEngineRegenerationSystem(),
                new OcEngineInstructionSystem()));
    }

    @Override
    public void init() {
        if (isInit) {
            return;
        }
        registerContentRegistries();
        registerBuiltInContent();
        registerBuiltInLanguagePack();
        long now = System.currentTimeMillis();
        OcEngineWeather weather = new OcEngineWeather("clear", "Clear sky, no weather effect.",
                now, OcEngineTextures.DEFAULT_TEXTURE);
        OcEngineDimension dimension = new OcEngineDimension(SURFACE_DIMENSION_NAME,
                "The default surface world.", now, weather, new OcEngineNoiseChunkGenerator(seed));
        OcEngineMap map = new OcEngineMap(SURFACE_MAP_NAME, "The default map of a fresh engine.",
                now);
        map.getDimensions().add(dimension);
        maps.add(map);
        isInit = true;
    }

    // Registers the engine's own content under the built-in oc.engine.<kind>.<name> keys: the
    // player entity (the API's only built-in entity, a plain walkable body — components,
    // textures and teams are content's job), the 2x2 warehouse with its stock floor, and the
    // minimal ore/ingot goods pair. A type's nameKey is its registry key and its lang key at
    // once; the English display text lives in the built-in language pack, not here. All
    // creation times stay 0 like every deterministic content entry. Plugins run after init()
    // and enrich or replace these registry entries in place; nothing here depends on any plugin.
    private void registerBuiltInContent() {
        OcEngineEntity player = new OcEngineEntity(PLAYER_ENTITY_KEY,
                "oc.engine.entity.player.description", 0L);
        // One tile per tick (100 ms) reads as a walk; two read as a teleport blink (user report),
        // and the kinematic ramp keeps arrivals crisp at this speed anyway.
        player.setMaxSpeed(1d);
        player.setRadius(0.3d);
        player.setMaxHealth(OcEngineAmounts.natural(100L));
        player.setMaxShield(OcEngineAmounts.ZERO);
        player.setRender(OcEngineSingleColorRender.of(PLAYER_RENDER_COLOR));
        registryOf(OcEngineApiEntity.class).put(player.getNameKey(), player);

        OcEngineBuilding warehouse = new OcEngineBuilding(WAREHOUSE_BUILDING_KEY,
                "oc.engine.building.warehouse.description", 0L);
        warehouse.setWidth(2);
        warehouse.setHeight(2);
        warehouse.setMaxHealth(OcEngineAmounts.natural(500L));
        OcEngineInventory stock = new OcEngineInventory("oc.engine.inventory.warehouse-stock",
                "oc.engine.inventory.warehouse-stock.description", 0L);
        stock.setInputBus(true);
        stock.setOutputBus(true);
        stock.setSize(OcEngineAmounts.natural(10000L));
        warehouse.getInventories().add(stock);
        registryOf(OcEngineApiBuilding.class).put(warehouse.getNameKey(), warehouse);

        OcEngineItem ore = new OcEngineItem(IRON_ORE_ITEM_KEY,
                "oc.engine.item.iron-ore.description", 0L, OcEngineTextures.DEFAULT_TEXTURE);
        registryOf(OcEngineApiItem.class).put(ore.getNameKey(), ore);
        OcEngineItem ingot = new OcEngineItem(IRON_INGOT_ITEM_KEY,
                "oc.engine.item.iron-ingot.description", 0L, OcEngineTextures.DEFAULT_TEXTURE);
        registryOf(OcEngineApiItem.class).put(ingot.getNameKey(), ingot);

        // The creative-mode avatar: the invulnerable builder body a player switches to in
        // creative mode. Modelled on the built-in player's flat look; the components make it
        // creative — a bottomless bag, a construction arm (no meaningful speed, the body is a
        // builder host for the existing build paths) and the invisible "creative strike" turret
        // (no texture): one shell per tick out to eight tiles whose damage is the BEYOND
        // sentinel, so subtractClamped drives any configured body to zero in one hit. The
        // neutral default team keeps the strike quiet until a camp or an explicit target is set.
        OcEngineEntity creative = new OcEngineEntity(CREATIVE_PLAYER_ENTITY_KEY,
                "oc.engine.entity.creative-player.description", 0L);
        creative.setInvulnerable(true);
        creative.setMaxSpeed(1d);
        creative.setRadius(0.3d);
        creative.setMaxHealth(OcEngineAmounts.natural(100L));
        creative.setMaxShield(OcEngineAmounts.ZERO);
        creative.setRender(OcEngineSingleColorRender.of(PLAYER_RENDER_COLOR));
        OcEngineInventory bag = new OcEngineInventory("oc.engine.inventory.creative-bag",
                "oc.engine.inventory.creative-bag.description", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        // Creative capacity is the BEYOND sentinel itself: the largest amount the exact engine
        // domain supports (the old unbounded inventory default), never an overflow risk.
        bag.setSize(OcEngineAmounts.BEYOND);
        creative.getInventories().add(bag);
        OcEngineBuilder arm = new OcEngineBuilder("oc.engine.builder.creative-arm",
                "oc.engine.builder.creative-arm.description", 0L);
        creative.getBuilders().add(arm);
        OcEngineBullet strikeShell = new OcEngineBullet("oc.engine.bullet.creative-strike",
                "oc.engine.bullet.creative-strike.description", 0L);
        strikeShell.setDamage(OcEngineAmounts.BEYOND);
        // Four tiles of flight per tick over a four tick lifespan: the derived 16 tile reach
        // comfortably covers the declared eight tile acquisition range.
        strikeShell.setLifespan(4L);
        strikeShell.setSpeed(4d);
        strikeShell.setSize(0.25d);
        OcEngineTurret strike = new OcEngineTurret("oc.engine.turret.creative-strike",
                "oc.engine.turret.creative-strike.description", 0L, strikeShell);
        strike.setRange(8d);
        strike.setTicksPerAttack(1);
        // A full turn per tick: the barrel never lags behind its target.
        strike.setRotationSpeed(1d);
        creative.getTurrets().add(strike);
        registryOf(OcEngineApiEntity.class).put(creative.getNameKey(), creative);
    }

    // Registers the built-in default language packs: the en-US and zh-CN ResourceBundles the
    // engine jar carries under lang/engine, holding the oc.engine.* keys with their English and
    // Chinese display text. Loaded through the engine's own classloader/module, so the packs are
    // data of this jar and travel with it. Plugins register their own packs (any language,
    // oc.engine.* keys included where they mean to override the built-ins) through the i18n
    // registry afterwards.
    private void registerBuiltInLanguagePack() {
        registerBuiltInLanguagePack(DEFAULT_LANGUAGE_NAME);
        registerBuiltInLanguagePack(CHINESE_LANGUAGE_NAME);
    }

    // The caller-module form of getBundle: as a named module the engine reads its own resources
    // without opens, and on a plain classpath the caller classloader answers.
    private void registerBuiltInLanguagePack(@NonNull String languageName) {
        var bundle = ResourceBundle.getBundle(BUILT_IN_BUNDLE_BASE_NAME,
                Locale.forLanguageTag(languageName));
        i18nRegistry().register(new OcEngineLanguagePack(languageName, 0L, bundle));
    }

    // Registers one empty registry per content kind; callers (and plugins, through
    // OcEnginePlugin#onRegister) fill them via registryOf(...) or getByClass(...). The instruction
    // registry under OcEngineApiInstruction.class is what getInstructions() resolves. Tiles and
    // tile tags are content too: plugins register them under their keys, and the build order
    // ground check and the palette resolution work from these registries — init() pre-registers
    // no tile, the generator's six noise tiles stay engine internal constants outside any
    // registry. The language pack registry under OcEngineApiLanguagePack.class is the i18n one
    // (OcEngineI18nRegistry), pre-filled by registerBuiltInLanguagePack().
    private void registerContentRegistries() {
        Class<?>[] kinds = {OcEngineApiEntity.class, OcEngineApiBuilding.class, OcEngineApiCarrier.class,
                OcEngineApiInventory.class, OcEngineApiItem.class, OcEngineApiItemTag.class,
                OcEngineApiEntityTag.class, OcEngineApiPortal.class, OcEngineApiWeather.class,
                OcEngineApiPipe.class, OcEngineApiFactory.class, OcEngineApiBuilder.class,
                OcEngineApiRecipe.class, OcEngineApiEntityRecipe.class, OcEngineApiBuildRecipe.class,
                OcEngineApiTurret.class,
                OcEngineApiBullet.class, OcEngineAntiBullet.class, OcEngineApiInstruction.class,
                OcEngineApiTeam.class, OcEngineApiTile.class, OcEngineApiTileTag.class};
        for (Class<?> kind : kinds) {
            registries.put(kind, new OcEngineRegistry<>());
        }
        registries.put(OcEngineApiLanguagePack.class, new OcEngineI18nRegistry());
    }

    // One full simulation step. Engine thread only (see the class comment for the thread
    // contract): drains the handoff queues, runs every pipeline system in list order, then
    // advances the tick counter.
    public void tick() {
        requireInitialised();
        drainHandoff();
        pipeline.tick(this);
        nextTick();
    }

    @Override
    public void nextTick() {
        tick++;
    }

    // Handoff: submit a task from any thread. It joins the task queue at the start of the next
    // tick and the task system routes it (known engine tasks to their systems, foreign Runnables
    // run directly).
    public void submit(@NonNull OcEngineApiTask task) {
        pendingTasks.add(task);
    }

    // Handoff: register a standing instruction from any thread; the instruction system evaluates
    // it from the next tick on. Registered under the instruction's own name in the instruction
    // registry.
    public void register(@NonNull OcEngineApiInstruction instruction) {
        pendingInstructionOps.add(new RegisterInstruction(instruction));
    }

    // Handoff: cancel the standing instruction registered under name from any thread; removal
    // happens at the start of the next tick.
    public void cancelInstruction(@NonNull String name) {
        pendingInstructionOps.add(new CancelInstruction(name));
    }

    // Applies the staged handoff ops; engine thread, start of tick.
    private void drainHandoff() {
        OcEngineApiTask task;
        while ((task = pendingTasks.poll()) != null) {
            taskQueue.offer(task);
        }
        Object op;
        while ((op = pendingInstructionOps.poll()) != null) {
            if (op instanceof RegisterInstruction register) {
                if (!(register.instruction() instanceof io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiLogisticInstruction logistic)) {
                    throw new IllegalArgumentException("a standing instruction must implement "
                            + "OcEngineApiLogisticInstruction to carry its registry name, was "
                            + register.instruction().getClass().getName());
                }
                getInstructions().put(logistic.getName(), register.instruction());
            } else if (op instanceof CancelInstruction cancel) {
                getInstructions().remove(cancel.name());
            }
        }
    }

    private void requireInitialised() {
        if (!isInit) {
            throw new IllegalStateException("engine is not initialised; call init() first");
        }
    }

    // The registered dimensions of every map, flattened in map then insertion order. Systems
    // iterate this instead of the raw map set so casts happen once here.
    @NonNull
    public List<OcEngineDimension> dimensions() {
        List<OcEngineDimension> out = new ArrayList<>();
        for (OcEngineApiMap map : maps) {
            if (map instanceof OcEngineMap concreteMap) {
                for (OcEngineApiDimension dimension : concreteMap.getDimensions()) {
                    if (dimension instanceof OcEngineDimension concreteDimension) {
                        out.add(concreteDimension);
                    }
                }
            }
        }
        return out;
    }

    // The spatial broad phase of the dimension, created on first use.
    @NonNull
    public OcEngineGridSpatialIndex spatialIndex(@NonNull OcEngineApiDimension dimension) {
        return spatialIndexes.computeIfAbsent(dimension, key -> new OcEngineGridSpatialIndex(8d));
    }

    // The passability view of the dimension the path finder and the movement system share: water
    // and rock tiles block movement, every tile a building's footprint covers blocks movement
    // too (a solid body, not open ground — the collision push-out keeps circles out of it, this
    // rule keeps the centres and the planned routes out of it), everything else costs one step
    // per tile.
    @NonNull
    public OcEnginePathFinder.OcEnginePassability passability(@NonNull OcEngineDimension dimension) {
        return new OcEnginePathFinder.OcEnginePassability() {
            @Override
            public boolean passable(int tileX, int tileY) {
                String tile = tileName(dimension, tileX, tileY);
                return !"water".equals(tile) && !"rock".equals(tile)
                        && !OcEngineChunkAccess.buildingOn(dimension, tileX, tileY);
            }

            @Override
            public double cost(int tileX, int tileY) {
                return 1d;
            }
        };
    }

    @NonNull
    private String tileName(@NonNull OcEngineDimension dimension, int tileX, int tileY) {
        long chunkX = Math.floorDiv(tileX, OcEngineChunk.DEFAULT_WIDTH);
        long chunkY = Math.floorDiv(tileY, OcEngineChunk.DEFAULT_HEIGHT);
        OcEngineChunk chunk = dimension.loadChunk(chunkX, chunkY);
        return chunk.getTileInstance(Math.floorMod(tileX, OcEngineChunk.DEFAULT_WIDTH),
                Math.floorMod(tileY, OcEngineChunk.DEFAULT_HEIGHT)).getType().getNameKey();
    }

    // Renders every loaded world element into one instruction list, in deterministic order
    // (dimensions, weather, chunks, buildings, entities and bullets, pipes). The server hands this
    // to its renderer; the payload of each render call is the rendered instance itself, whose
    // own state carries the position — the render call passes no coordinates, weather and pipes
    // included (their old 0, 0 stand-in was redundant noise).
    @NonNull
    public List<@NonNull OcEngineApiRenderInstruction> snapshot() {
        requireInitialised();
        List<OcEngineApiRenderInstruction> out = new ArrayList<>();
        for (OcEngineDimension dimension : dimensions()) {
            var weather = dimension.getWeather();
            out.add(weather.getRender().getInstruction(weather));
            for (OcEngineApiChunk rawChunk : dimension.getLoadedChunks()) {
                if (!(rawChunk instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    out.add(building.getType().getRender().getInstruction(building));
                }
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    out.add(entity.getType().getRender().getInstruction(entity));
                }
                for (OcEngineBulletInstance bullet : OcEngineChunkAccess.bulletsIn(chunk)) {
                    out.add(bullet.getType().getRender().getInstruction(bullet));
                }
                for (var pipe : chunk.getPipes()) {
                    out.add(io.github.sob1234509876.oc.engine.render.OcEnginePipeRender.getInstance()
                            .getInstruction(pipe));
                }
            }
            // Placed portals render after the chunk content: they stand on tiles like buildings
            // but live on the dimension list, so this is their own deterministic pass.
            for (var portal : dimension.getPortals()) {
                out.add(io.github.sob1234509876.oc.engine.render.OcEnginePortalRender.getInstance()
                        .getInstruction(portal));
            }
        }
        return out;
    }

    // Mints a fresh unique instance id for this engine run.
    @NonNull
    public String nextInstanceId() {
        return "i" + instanceIds.incrementAndGet();
    }

    @NonNull
    @SuppressWarnings("unchecked")
    public <C> OcEngineApiRegistry<C> registryOf(@NonNull Class<C> kind) {
        OcEngineApiRegistry<?> registry = registries.get(kind);
        if (registry == null) {
            throw new IllegalStateException("no registry registered for " + kind.getName());
        }
        return (OcEngineApiRegistry<C>) registry;
    }

    // The pipeline, exposed for diagnostics and tests.
    @NonNull
    public OcEngineSystemPipeline getPipeline() {
        return pipeline;
    }

    // The typed language pack registry of this engine: register/byLanguage/languages plus the
    // merged per language key → text projection the server's i18n surface serves.
    @NonNull
    public OcEngineI18nRegistry i18nRegistry() {
        var registry = registries.get(OcEngineApiLanguagePack.class);
        if (!(registry instanceof OcEngineI18nRegistry i18n)) {
            throw new IllegalStateException("no i18n registry registered for "
                    + OcEngineApiLanguagePack.class.getName());
        }
        return i18n;
    }
}
