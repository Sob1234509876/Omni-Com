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
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstruction;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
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
import lombok.Getter;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    private final String name;

    @NonNull
    private final String description;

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
        this.name = "engine";
        this.description = "Omni Com deterministic RTS engine";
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
        long now = System.currentTimeMillis();
        OcEngineWeather weather = new OcEngineWeather("clear", "Clear sky, no weather effect.",
                now, OcEngineTextures.DEFAULT_TEXTURE);
        OcEngineDimension dimension = new OcEngineDimension("surface", "The default surface world.",
                now, weather, new OcEngineNoiseChunkGenerator(seed));
        OcEngineMap map = new OcEngineMap("overworld", "The default map of a fresh engine.", now);
        map.getDimensions().add(dimension);
        maps.add(map);
        isInit = true;
    }

    // Registers one empty registry per content kind; callers (and plugins, through
    // OcEnginePlugin#onRegister) fill them via registryOf(...) or getByClass(...). The instruction
    // registry under OcEngineApiInstruction.class is what getInstructions() resolves. Tiles and
    // tile tags are content too: plugins register them under their names, and the build order
    // ground check and the palette resolution work from these registries — init() pre-registers
    // no tile, the generator's six noise tiles stay engine internal constants outside any
    // registry.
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
    // and rock tiles block movement, everything else costs one step per tile.
    @NonNull
    public OcEnginePathFinder.OcEnginePassability passability(@NonNull OcEngineDimension dimension) {
        return new OcEnginePathFinder.OcEnginePassability() {
            @Override
            public boolean passable(int tileX, int tileY) {
                String tile = tileName(dimension, tileX, tileY);
                return !"water".equals(tile) && !"rock".equals(tile);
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
                Math.floorMod(tileY, OcEngineChunk.DEFAULT_HEIGHT)).getType().getName();
    }

    // Renders every loaded world element into one instruction list, in deterministic order
    // (dimensions, weather, chunks, buildings, entities and bullets, pipes). The server hands this
    // to its renderer; the payload of each instruction is the rendered instance itself.
    @NonNull
    public List<@NonNull OcEngineApiRenderInstruction> snapshot() {
        requireInitialised();
        List<OcEngineApiRenderInstruction> out = new ArrayList<>();
        for (OcEngineDimension dimension : dimensions()) {
            var weather = dimension.getWeather();
            out.add(weather.getRender().getInstruction(0d, 0d, weather));
            for (OcEngineApiChunk rawChunk : dimension.getLoadedChunks()) {
                if (!(rawChunk instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    out.add(building.getType().getRender().getInstruction(
                            building.getLocation().getX(), building.getLocation().getY(), building));
                }
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    out.add(entity.getType().getRender().getInstruction(
                            entity.getLocation().getX(), entity.getLocation().getY(), entity));
                }
                for (OcEngineBulletInstance bullet : OcEngineChunkAccess.bulletsIn(chunk)) {
                    out.add(bullet.getType().getRender().getInstruction(bullet.getX(), bullet.getY(),
                            bullet));
                }
                double pipeX = chunk.getX() * OcEngineChunk.DEFAULT_WIDTH;
                double pipeY = chunk.getY() * OcEngineChunk.DEFAULT_HEIGHT;
                for (var pipe : chunk.getPipes()) {
                    out.add(io.github.sob1234509876.oc.engine.render.OcEnginePipeRender.getInstance()
                            .getInstruction(pipeX, pipeY, pipe));
                }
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
}
