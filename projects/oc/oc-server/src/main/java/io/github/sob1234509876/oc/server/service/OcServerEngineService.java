package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstruction;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstructionMode;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemTag;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurretInstance;
import io.github.sob1234509876.oc.engine.instruction.OcEngineLogisticInstruction;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.task.OcEngineAttackTask;
import io.github.sob1234509876.oc.engine.task.OcEngineBuildTask;
import io.github.sob1234509876.oc.engine.task.OcEngineLoadTask;
import io.github.sob1234509876.oc.engine.task.OcEngineMoveTask;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.engine.task.OcEngineProduceTask;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.engine.task.OcEngineUnloadTask;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.server.api.command.OcApiCommand;
import io.github.sob1234509876.oc.server.api.entity.OcApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcApiBuildingDao;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntityDao;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstruction;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstructionDao;
import io.github.sob1234509876.oc.server.api.world.OcApiChunkMeta;
import io.github.sob1234509876.oc.server.api.world.OcApiDimension;
import io.github.sob1234509876.oc.server.api.world.OcApiWorld;
import io.github.sob1234509876.oc.server.api.world.OcApiWorldDao;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The heart of the server: owns the {@link OcEngine} and its single scheduler thread.
 *
 * <p><strong>Thread model.</strong> One single-thread {@link ScheduledExecutorService} runs two
 * jobs: {@link #tickOnce()} every {@code tickRateMillis} ({@code engine.tick()} — the engine is
 * engine-thread-only — then the dirty tracker scan and the websocket frame push) and
 * {@link #saveOnce()} every {@code saveIntervalMillis} (dirty payloads to Mongo, loaded chunk tiles
 * to FTP). Because both jobs share the one thread, saves never race a tick. REST threads only
 * touch the handoff surface: {@code engine.submit}/{@code engine.register}/{@code engine
 * .cancelInstruction} stage into concurrent queues the next tick drains, and reading the observable
 * collections is safe everywhere. The two deliberate engine-thread staging points reachable from
 * REST are foreign {@link Runnable} tasks: avatar spawn and the FTP-restored tile application, both
 * scheduled through {@code engine.submit} so they run at a well defined point.
 *
 * <p><strong>Data flow.</strong> REST command → ownership/payload validation → engine task or
 * instruction via handoff queue → engine tick mutates observable collections → dirty tracker
 * listeners serialize payloads into the dirty map (Mongo upsert semantics) and change lines into
 * the tick collector → tick end groups the lines into {@code entity-update} frames and pushes them
 * through the event bus → the save pass drains the dirty map and the chunk tiles.
 *
 * <p><strong>Frame formats</strong> (JSON, pushed per subscribed session):
 * <ul>
 *   <li>{@code {"event":"entity-update","changes":[{...}],"tick":n}} — change line shape documented
 *       on {@link OcServerTickCollectorService}; truncated to {@code snapshotBatchSize} lines per
 *       frame, the remainder rides the next tick.</li>
 *   <li>{@code {"event":"chunk","dimensionId":n,"x":cx,"y":cy}} — first time a chunk is observed.</li>
 *   <li>{@code {"event":"instruction-update","name":..,"state":"registered"|"cancelled"}}.</li>
 * </ul>
 *
 * <p><strong>Id translation.</strong> The engine mints instance ids {@code "i<n>"} while the API
 * DTOs and commands carry numeric ids; the mapping is bijective (strip/prefix {@code "i"}).
 *
 * <p><strong>Dimension ids.</strong> The API dimension id is the engine dimension's ordinal in the
 * flattened dimension list of the default map — stable for the single-map server.
 */
@Slf4j
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OcServerEngineService implements InitializingBean, DisposableBean, OcServerDirtyTrackerService.OcServerEntityConverter {

    @NonNull
    private OcEngine engine;

    @NonNull
    private OcApiWorldDao worldDao;

    @NonNull
    private OcApiEntityDao entityDao;

    @NonNull
    private OcApiBuildingDao buildingDao;

    @NonNull
    private OcApiInstructionDao instructionDao;

    @NonNull
    private OcServerFtpChunkDao chunkDao;

    @NonNull
    private OcServerContentService contentService;

    @NonNull
    private OcServerDirtyTrackerService dirtyTracker;

    @NonNull
    private OcServerTickCollectorService tickCollector;

    @NonNull
    private OcServerEventBusService eventBusService;

    @NonNull
    private OcServerPropertyComponent ocServerPropertyComponent;

    /** Engine instance api id to owning player id; populated at avatar spawn. */
    @NonNull
    private Map<@NonNull Long, @NonNull Long> entityOwners = new ConcurrentHashMap<>();

    /** Instruction name to owning player id; in-memory, re-derivable from the persisted docs. */
    @NonNull
    private Map<@NonNull String, @NonNull Long> instructionOwners = new ConcurrentHashMap<>();

    /** Players with an avatar spawn task already staged, so double calls do not double spawn. */
    @NonNull
    private Set<@NonNull Long> avatarProvisioning = ConcurrentHashMap.newKeySet();

    private ScheduledExecutorService scheduler;

    @Override
    public void afterPropertiesSet() {
        dirtyTracker.setConverter(this);

        engine.init();
        contentService.registerDefaultContent(engine);

        var world = worldDao.findById(ocServerPropertyComponent.getWorldId())
                .orElse(null);

        if (world == null) {
            world = new OcApiWorld();
            world.setId(ocServerPropertyComponent.getWorldId());
            world.setSeed(engine.getSeed());
            world.setCreationTime(System.currentTimeMillis());
            world.setContentVersion(1);
            worldDao.save(world);
            log.info("Created the default world document with seed {}", world.getSeed());
        }

        restoreInstructions();

        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            var thread = new Thread(runnable, "oc-server-engine");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleAtFixedRate(this::tickOnce, ocServerPropertyComponent.getTickRateMillis(),
                ocServerPropertyComponent.getTickRateMillis(), TimeUnit.MILLISECONDS);
        scheduler.scheduleAtFixedRate(this::saveOnce, ocServerPropertyComponent.getSaveIntervalMillis(),
                ocServerPropertyComponent.getSaveIntervalMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public void destroy() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        saveOnce();
        dirtyTracker.close();
    }

    /** One simulation tick plus the push scan; scheduler thread only. */
    public void tickOnce() {
        engine.tick();
        dirtyTracker.afterTick(engine);
        pushFrames();
    }

    /** One persistence pass; scheduler thread only. */
    public void saveOnce() {
        // Removals first: an entity that moved between chunks this tick is deleted from its old
        // chunk bookkeeping and then re-saved through the dirty payload of its new one.
        for (var key : dirtyTracker.drainRemovals()) {
            if (key.startsWith("entity:"))
                entityDao.deleteById(Long.parseLong(key.substring("entity:".length())));
            else if (key.startsWith("building:"))
                buildingDao.deleteById(Long.parseLong(key.substring("building:".length())));
        }

        for (var entry : dirtyTracker.drainDirty().entrySet()) {
            if (entry.getKey().startsWith("entity:"))
                entityDao.save((OcApiEntity) entry.getValue());
            else if (entry.getKey().startsWith("building:"))
                buildingDao.save((OcApiBuilding) entry.getValue());
        }

        for (OcEngineDimension dimension : engine.dimensions()) {
            var dimensionId = dimensionIdOf(dimension);

            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                var meta = chunkMeta(dimensionId, chunk.getX(), chunk.getY());
                chunkDao.save(meta, OcServerChunkCodec.encode(OcEngineApiChunk.DEFAULT_WIDTH,
                        OcEngineApiChunk.DEFAULT_HEIGHT,
                        OcServerChunkCodec.indicesOf(tileTypesOf(chunk), contentService.getTileNames())));
            }
        }
    }

    private void pushFrames() {
        var changes = tickCollector.drainEntityChanges(ocServerPropertyComponent.getSnapshotBatchSize());

        if (!changes.isEmpty()) {
            var frame = new LinkedHashMap<String, Object>();
            frame.put("event", "entity-update");
            frame.put("changes", changes);
            frame.put("tick", engine.getTick());

            var dimensionIds = changes.stream()
                    .map(line -> (Long) line.get(OcApiChunkMeta.DIMENSION_ID_FIELD))
                    .distinct()
                    .toList();
            eventBusService.push(dimensionIds, frame);
        }

        for (var frame : tickCollector.drainBroadcastFrames()) {
            eventBusService.push(List.of(), frame);
        }
    }

    private void restoreInstructions() {
        for (var doc : instructionDao.findAll()) {
            try {
                engine.register(restoreInstruction(doc));
                log.info("Restored the persisted instruction '{}'", doc.getName());
            } catch (@NonNull RuntimeException e) {
                // The engine instances the instruction references are spawned by live commands, not
                // restored from Mongo in this milestone; an instruction whose inventories are not
                // loaded yet is skipped here and re-registered by its owner with INSTRUCTION_SET.
                log.warn("Skipped the persisted instruction '{}' ({}): {}", doc.getName(),
                        doc.getSourceInventoryId(), e.getMessage());
            }
        }
    }

    /** Translates a persisted instruction document back into a standing engine instruction. */
    @NonNull
    public OcEngineLogisticInstruction restoreInstruction(@NonNull OcApiInstruction doc) {
        var source = resolveInventory(doc.getSourceInventoryId());
        var target = resolveInventory(doc.getTargetInventoryId());

        if (source == null || target == null)
            throw new IllegalStateException("the instruction's inventories are not loaded");

        var instruction = new OcEngineLogisticInstruction(doc.getName(), (OcEngineInventoryInstance) source,
                (OcEngineInventoryInstance) target,
                Natural.parse(doc.getAmount()).orElse(Natural.ZERO),
                OcEngineApiInstructionMode.valueOf(doc.getMode()));

        for (var tagName : doc.getItemWhiteList()) {
            instruction.getItemWhiteList().add(resolveItemTag(tagName));
        }
        for (var tagName : doc.getItemBlackList()) {
            instruction.getItemBlackList().add(resolveItemTag(tagName));
        }

        return instruction;
    }

    /**
     * Validates and translates one command, then hands it to the engine (task submit, instruction
     * register or cancel). Thread safe: only the handoff surface and concurrent maps are touched.
     * Returns the staged engine object — the task or instruction (null for a cancellation) — so
     * callers and tests can see exactly what entered the handoff queue. Throws
     * {@link OcServerCommandRejected} with the HTTP status the controller answers with.
     */
    public Object submitCommand(@NonNull OcApiCommand command) {
        var issuer = "player:" + command.getPlayerId();

        var staged = switch (command.getType()) {
            case MOVE -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var dimension = requireDimension(command.getDimensionId());
                var x = requireNumber(command.getX(), "x");
                var y = requireNumber(command.getY(), "y");

                // The movement task arms a tile anchored destination (the movement system steers to
                // the tile centre), so the double payload floors into the OcEngineLocation tile.
                yield (Object) new OcEngineMoveTask(issuer, engine.getTick(), entity,
                        new OcEngineLocation(dimension, (long) Math.floor(x), (long) Math.floor(y)));
            }
            case BUILD -> {
                var builder = requireComponent(command.getComponentId(), OcEngineBuilderInstance.class, "builder");
                requireOwnedOwner(builder.getOwner(), command.getPlayerId());
                var recipe = requireBuildRecipe(command.getRecipeName());
                requireDimension(command.getDimensionId());
                var x = requireTile(command.getX(), "x");
                var y = requireTile(command.getY(), "y");

                yield (Object) new OcEngineBuildTask(issuer, engine.getTick(), builder, recipe, x, y);
            }
            case PRODUCE -> {
                var component = resolveComponent(command.getComponentId());

                if (component instanceof OcEngineTurretInstance)
                    throw OcServerCommandRejected.badRequest("a turret cannot produce; the engine has no turret production orders");

                var factory = requireComponent(command.getComponentId(), OcEngineFactoryInstance.class, "factory");
                requireOwnedOwner(factory.getOwner(), command.getPlayerId());
                var recipe = requireRecipe(command.getRecipeName());
                var amount = requireNatural(command.getAmount());

                yield (Object) new OcEngineProduceTask(issuer, engine.getTick(), factory, recipe, amount);
            }
            case ATTACK -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var dimension = requireDimension(command.getDimensionId());
                var x = requireNumber(command.getX(), "x");
                var y = requireNumber(command.getY(), "y");

                if (entity.getTurrets().isEmpty())
                    throw OcServerCommandRejected.badRequest("entity " + command.getEntityId() + " has no turret component");

                var turret = (OcEngineTurretInstance) entity.getTurrets().get(0);
                var target = resolveTarget(dimension, x, y);

                if (target == null)
                    throw OcServerCommandRejected.notFound("no target at (" + x + ", " + y + ")");

                yield (Object) new OcEngineAttackTask(issuer, engine.getTick(), turret, target);
            }
            case TRANSFER -> {
                var source = requireOwnedInventory(command.getSourceInventoryId(), command.getPlayerId());
                var target = requireInventory(command.getTargetInventoryId());
                var item = resolveItem(requireText(command.getRecipeName(), "recipeName"));
                var amount = requireNatural(command.getAmount());

                yield (Object) new OcEngineTransferTask(issuer, engine.getTick(),
                        (OcEngineInventoryInstance) source, (OcEngineInventoryInstance) target,
                        OcEngineItemStack.of(item, amount));
            }
            case LOAD -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var carrier = firstCarrier(entity);
                var source = requireOwnedInventory(command.getSourceInventoryId(), command.getPlayerId());
                var limit = optionalCount(command.getAmount());

                yield (Object) new OcEngineLoadTask(issuer, engine.getTick(), carrier,
                        entitiesToLoad(source, entity, command.getRecipeName(), limit));
            }
            case UNLOAD -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var carrier = firstCarrier(entity);
                var limit = optionalCount(command.getAmount());

                yield (Object) new OcEngineUnloadTask(issuer, engine.getTick(), carrier,
                        entitiesToUnload(carrier, command.getRecipeName(), limit));
            }
            case PORTAL -> {
                var entity = requireOwnedEntity(command.getEntityId(), command.getPlayerId());
                var portal = requireComponent(command.getComponentId(), OcEnginePortalInstance.class, "portal");

                yield (Object) new OcEnginePortalTask(issuer, engine.getTick(), portal, entity);
            }
            case INSTRUCTION_SET -> submitInstruction(command);
            case INSTRUCTION_CANCEL -> {
                cancelInstruction(command);
                yield null;
            }
        };

        if (staged instanceof OcEngineApiTask task)
            engine.submit(task);
        else if (staged instanceof OcEngineApiInstruction instruction)
            engine.register(instruction);

        return staged;
    }

    private OcEngineLogisticInstruction submitInstruction(@NonNull OcApiCommand command) {
        var name = requireText(command.getInstructionName(), "instructionName");
        var source = requireOwnedInventory(command.getSourceInventoryId(), command.getPlayerId());
        var target = requireInventory(command.getTargetInventoryId());
        var amount = requireNatural(command.getAmount());
        var mode = parseMode(command.getInstructionMode());

        var existingOwner = instructionOwners.get(name);

        if (engine.getInstructions().containsKey(name) && existingOwner != null
                && existingOwner != command.getPlayerId())
            throw OcServerCommandRejected.forbidden("instruction '" + name + "' belongs to another player");

        var instruction = new OcEngineLogisticInstruction(name, (OcEngineInventoryInstance) source,
                (OcEngineInventoryInstance) target, amount, mode);

        for (var tagName : orEmpty(command.getItemTags())) {
            instruction.getItemWhiteList().add(resolveItemTag(tagName));
        }

        var doc = new OcApiInstruction();
        doc.setName(name);
        doc.setMode(mode.name());
        doc.setSourceInventoryId(apiId(source.getId()));
        doc.setTargetInventoryId(apiId(target.getId()));
        doc.setItemWhiteList(orEmpty(command.getItemTags()));
        doc.setItemBlackList(List.of());
        doc.setAmount(amount.toString());
        instructionDao.save(doc);
        instructionOwners.put(name, command.getPlayerId());
        tickCollector.instructionChanged(name, "registered");
        return instruction;
    }

    private void cancelInstruction(@NonNull OcApiCommand command) {
        var name = requireText(command.getInstructionName(), "instructionName");

        if (!engine.getInstructions().containsKey(name))
            throw OcServerCommandRejected.notFound("instruction '" + name + "' is not registered");

        var owner = instructionOwners.get(name);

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

    /**
     * Stages an avatar spawn for the player (engine thread, next tick): the default content entity
     * type with one inventory component spawns at the pinned grass origin and the instance is
     * claimed in {@code entityOwners}. Without an owned avatar every entity-referencing command
     * would fail the ownership check, so this is called when a player enters the private surface.
     */
    public void ensureAvatar(long playerId) {
        if (hasAvatar(playerId))
            return;

        if (!avatarProvisioning.add(playerId))
            return;

        try {
            engine.submit(stagedTask(() -> {
                try {
                    if (hasAvatar(playerId))
                        return;

                    var type = contentService.avatarType(engine);
                    var dimension = engine.dimensions().get(0);
                    var instance = OcEngineInstances.spawn(engine, type, dimension, 2, 2);

                    entityOwners.put(apiId(instance.getId()), playerId);
                    log.info("Spawned the avatar {} for player {}", instance.getId(), playerId);
                } catch (@NonNull RuntimeException e) {
                    log.warn("Avatar spawn failed for player {}", playerId, e);
                } finally {
                    avatarProvisioning.remove(playerId);
                }
            }));
        } catch (@NonNull RuntimeException e) {
            avatarProvisioning.remove(playerId);
            throw e;
        }
    }

    /**
     * Wraps one foreign runnable (avatar spawn, FTP tile application) into the engine task form:
     * {@code OcEngineApiTask} gained the explicit {@code cancel}, so a bare lambda no longer
     * qualifies. The staging work is one shot and nothing to cancel.
     */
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

    private boolean hasAvatar(long playerId) {
        return entityOwners.containsValue(playerId);
    }

    /** Registers an instance claim; used by the avatar spawn task and available to tests. */
    public void claim(long apiEntityId, long playerId) {
        entityOwners.put(apiEntityId, playerId);
    }

    // ---------- world / chunk reads ----------

    /** The bootstrap payload: the world document plus every dimension as its DTO. */
    @NonNull
    public Map<@NonNull String, @NonNull Object> bootstrap() {
        var dimensions = new ArrayList<OcApiDimension>();
        long id = 0;

        for (OcEngineDimension dimension : engine.dimensions()) {
            var dto = new OcApiDimension();
            dto.setId(id);
            dto.setName(dimension.getName());
            dto.setSeed(dimension.getGenerator().getSeed());
            dimensions.add(dto);
            id++;
        }

        var out = new LinkedHashMap<String, Object>();
        out.put("world", worldDao.findById(ocServerPropertyComponent.getWorldId()).orElse(null));
        out.put("dimensions", dimensions);
        return out;
    }

    /**
     * The chunk view for the read endpoint. An already loaded chunk answers live from the engine; an
     * unloaded one answers from the FTP archive (or the deterministic noise preview when nothing is
     * archived, which is then written back to FTP) and hands the tiles to the engine thread so the
     * next tick works on the same data.
     */
    @NonNull
    public OcServerChunkView chunkView(long dimensionId, long chunkX, long chunkY) {
        var dimension = requireDimension(dimensionId);

        if (!dimension.isLoadedChunk(chunkX, chunkY))
            return unloadedChunkView(dimension, dimensionId, chunkX, chunkY);

        var chunk = dimension.loadChunk(chunkX, chunkY);

        var view = baseChunkView(dimensionId, chunkX, chunkY, chunk.getCreationDate());
        view.setIndices(List.of(box(OcServerChunkCodec.indicesOf(tileTypesOf(chunk), contentService.getTileNames()))));
        view.setRenders(rendersOf(contentService.getTileTable()));
        view.setEntities(entitiesOf(dimensionId, chunk));
        view.setBuildings(buildingsOf(dimensionId, chunk));
        return view;
    }

    /** The live entity list of one chunk (bullets filtered out by the chunk access helper). */
    @NonNull
    public List<@NonNull OcApiEntity> entitiesOfChunk(long dimensionId, long chunkX, long chunkY) {
        var dimension = requireDimension(dimensionId);

        if (!dimension.isLoadedChunk(chunkX, chunkY)) {
            ensureChunkLoaded(dimension, dimensionId, chunkX, chunkY);
            return List.of();
        }

        var chunk = dimension.loadChunk(chunkX, chunkY);
        return entitiesOf(dimensionId, chunk);
    }

    private void ensureChunkLoaded(@NonNull OcEngineDimension dimension, long dimensionId, long chunkX, long chunkY) {
        unloadedChunkView(dimension, dimensionId, chunkX, chunkY);
    }

    @NonNull
    private OcServerChunkView unloadedChunkView(@NonNull OcEngineDimension dimension, long dimensionId, long chunkX, long chunkY) {
        var meta = chunkMeta(dimensionId, chunkX, chunkY);
        var saved = chunkDao.find(meta);

        int[] indices;
        if (saved.isPresent()) {
            indices = OcServerChunkCodec.decode(OcEngineApiChunk.DEFAULT_WIDTH,
                    OcEngineApiChunk.DEFAULT_HEIGHT, saved.get());
        } else {
            // Noise generation is pure (no engine state touched), so the REST thread may preview it;
            // the engine thread applies the same tiles again through the staging task below.
            var generated = dimension.getGenerator().generate(dimension, chunkX, chunkY);
            indices = OcServerChunkCodec.indicesOf(tileTypesOf(generated), contentService.getTileNames());
            chunkDao.save(meta, OcServerChunkCodec.encode(OcEngineApiChunk.DEFAULT_WIDTH,
                    OcEngineApiChunk.DEFAULT_HEIGHT, indices));
        }

        var tilesToApply = indices;
        engine.submit(stagedTask(() -> {
            var chunk = dimension.loadChunk(chunkX, chunkY);
            var tiles = OcServerChunkCodec.tilesOf(tilesToApply, contentService.getTileTable());
            for (int i = 0; i < tiles.size(); i++) {
                chunk.setTile(i / OcEngineApiChunk.DEFAULT_WIDTH,
                        i % OcEngineApiChunk.DEFAULT_WIDTH, tiles.get(i));
            }
        }));

        var view = baseChunkView(dimensionId, chunkX, chunkY, dimension.getTime());
        view.setIndices(List.of(box(indices)));
        // The archive only stores indices, so the renders rebuild straight from the tile table; the
        // table pins the same fixed colors the generator uses, which keeps both paths identical.
        view.setRenders(rendersOf(contentService.getTileTable()));
        return view;
    }

    /**
     * One single color render instruction per tile table entry, index aligned with the palette: the
     * instruction describes the tile type's look, the position rides the codec indices grid, and
     * the client instantiates per cell from the palette position. The render call passes
     * {@code 0, 0} because tile rendering is type level and ignores the coordinates. The cast is
     * the tile render contract: tiles emit single color instructions, anything else is a broken
     * render and fails loudly here.
     */
    @NonNull
    private List<@NonNull OcEngineApiSingleColorRenderInstruction> rendersOf(
            @NonNull List<@NonNull ? extends @NonNull OcEngineApiTile> tiles) {
        var out = new ArrayList<@NonNull OcEngineApiSingleColorRenderInstruction>(tiles.size());

        for (var tile : tiles) {
            out.add((OcEngineApiSingleColorRenderInstruction) tile.getRender()
                    .getInstruction(0d, 0d, null));
        }

        return out;
    }

    @NonNull
    private OcServerChunkView baseChunkView(long dimensionId, long chunkX, long chunkY, long creationDate) {
        var view = new OcServerChunkView();
        view.setDimensionId(dimensionId);
        view.setX(chunkX);
        view.setY(chunkY);
        view.setCreationDate(creationDate);
        view.setPalette(contentService.getTileNames());
        view.setRenders(List.of());
        view.setEntities(List.of());
        view.setBuildings(List.of());
        return view;
    }

    /**
     * The chunk's tile types as the flat row major array the codec maps: one entry per cell, read
     * off the live tile instances ({@code getTileInstance(x, y).getType()}). The archive stores the
     * indices this produces, so an FTP-restored chunk replays exactly the tiles that were saved.
     */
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
    private List<@NonNull OcApiEntity> entitiesOf(long dimensionId, @NonNull OcEngineChunk chunk) {
        var out = new ArrayList<OcApiEntity>();

        for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
            out.add(entity(entity));
        }

        return out;
    }

    @NonNull
    private List<@NonNull OcApiBuilding> buildingsOf(long dimensionId, @NonNull OcEngineChunk chunk) {
        var out = new ArrayList<OcApiBuilding>();

        for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
            out.add(building(building));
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

    @NonNull
    private OcEngineApiInventoryInstance requireOwnedInventory(Long inventoryId, long playerId) {
        var inventory = requireInventory(inventoryId);

        requireOwnedOwner(ownerOf(inventory), playerId);
        return inventory;
    }

    @NonNull
    private OcEngineCarrierInstance firstCarrier(@NonNull OcEngineEntityInstance entity) {
        if (entity.getCarriers().isEmpty())
            throw OcServerCommandRejected.badRequest("entity " + apiId(entity.getId()) + " has no carrier component");

        return (OcEngineCarrierInstance) entity.getCarriers().get(0);
    }

    /** Entities standing in the carrier owner's chunk, filtered by type name and capped by count. */
    @NonNull
    private List<@NonNull OcEngineEntityInstance> entitiesToLoad(@NonNull OcEngineApiInventoryInstance source,
            @NonNull OcEngineEntityInstance carrierOwner, String typeName, long limit) {
        var out = new ArrayList<OcEngineEntityInstance>();

        if (limit <= 0)
            return out;

        for (var candidate : entitiesAround(carrierOwner)) {
            if (candidate == carrierOwner)
                continue;

            if (typeName != null && !typeName.isBlank() && !candidate.getType().getName().equals(typeName))
                continue;

            out.add(candidate);

            if (out.size() >= limit)
                break;
        }

        return out;
    }

    /** Entities currently stored in the carrier, filtered by type name and capped by count. */
    @NonNull
    private List<@NonNull OcEngineEntityInstance> entitiesToUnload(@NonNull OcEngineCarrierInstance carrier,
            String typeName, long limit) {
        var out = new ArrayList<OcEngineEntityInstance>();

        if (limit <= 0)
            return out;

        for (var element : carrier.getEntities()) {
            if (!(element instanceof OcEngineEntityInstance candidate))
                continue;

            if (typeName != null && !typeName.isBlank() && !candidate.getType().getName().equals(typeName))
                continue;

            out.add(candidate);

            if (out.size() >= limit)
                break;
        }

        return out;
    }

    /** Loaded entity instances sharing the anchor's chunk; the LOAD/UNLOAD working set. */
    @NonNull
    private List<@NonNull OcEngineEntityInstance> entitiesAround(@NonNull OcEngineApiEntityInstance anchor) {
        var out = new ArrayList<OcEngineEntityInstance>();
        var anchorChunk = anchor instanceof OcEngineEntityInstance concrete ? concrete.getChunk() : null;

        for (OcEngineDimension dimension : engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                if (anchorChunk != chunk)
                    continue;

                out.addAll(OcEngineChunkAccess.entitiesIn(chunk));
            }
        }

        return out;
    }

    /**
     * The attack target: the nearest loaded entity at the position. The attack order carries an
     * entity target only (buildings are acquired by the combat system itself), so a position over
     * a lone building resolves to nothing.
     */
    private OcEngineEntityInstance resolveTarget(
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

        return nearest;
    }

    // ---------- instance resolution (loaded chunk traversal) ----------

    /** The live entity instance with the api id, or null. Instances live in loaded chunk lists. */
    private OcEngineEntityInstance resolveEntity(Long entityId) {
        if (entityId == null)
            return null;

        var engineId = engineId(entityId);

        for (OcEngineDimension dimension : engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

                for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getId().equals(engineId))
                        return entity;
                }
            }
        }

        return null;
    }

    /** Any component instance (factory, carrier, portal, builder, turret, inventory) by api id. */
    private Object resolveComponent(Long componentId) {
        if (componentId == null)
            return null;

        var engineId = engineId(componentId);

        for (OcEngineDimension dimension : engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk))
                    continue;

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
            }
        }

        return null;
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

    /** The live inventory instance with the api id, searching entities and buildings. */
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

    /**
     * The entity or building instance that owns the inventory. Inventories carry no back reference,
     * so this walks the loaded world once — fine at the current world sizes.
     */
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

    /** The item type by name; a server-side placeholder keeps unknown names working (match by name). */
    @NonNull
    private OcEngineItem resolveItem(@NonNull String name) {
        var item = engine.registryOf(OcEngineApiItem.class).get(name);

        if (item instanceof OcEngineItem concrete)
            return concrete;

        return new OcEngineItem(name, "Server-side placeholder for the item " + name + ".", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
    }

    /** The item tag by name; a server-side placeholder keeps unknown tag names working. */
    @NonNull
    private OcEngineItemTag resolveItemTag(@NonNull String name) {
        var tag = engine.registryOf(OcEngineApiItemTag.class).get(name);

        if (tag instanceof OcEngineItemTag concrete)
            return concrete;

        return new OcEngineItemTag(name, "Server-side placeholder for the tag " + name + ".", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
    }

    /** The crafting recipe by name. */
    @NonNull
    private OcEngineRecipe requireRecipe(String recipeName) {
        var recipe = engine.registryOf(OcEngineApiRecipe.class)
                .get(requireText(recipeName, "recipeName"));

        if (recipe instanceof OcEngineRecipe concrete)
            return concrete;

        throw OcServerCommandRejected.notFound("recipe '" + recipeName + "' not found");
    }

    /**
     * The build recipe by name, with a fallback that matches the recipe whose output building type
     * is named {@code recipeName} (the command slot is documented both ways).
     */
    @NonNull
    private OcEngineBuildRecipe requireBuildRecipe(String recipeName) {
        var name = requireText(recipeName, "recipeName");
        var recipe = engine.registryOf(OcEngineApiBuildRecipe.class).get(name);

        if (recipe instanceof OcEngineBuildRecipe concrete)
            return concrete;

        for (var candidate : engine.registryOf(OcEngineApiBuildRecipe.class).values()) {
            if (candidate instanceof OcEngineBuildRecipe concrete
                    && concrete.getOutput().getName().equals(name))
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

    @NonNull
    private Natural requireNatural(String amount) {
        var text = requireText(amount, "amount");
        var parsed = Natural.parse(text);

        if (parsed.isEmpty())
            throw OcServerCommandRejected.badRequest("amount '" + text + "' is not a natural number");

        return parsed.get();
    }

    private long optionalCount(String amount) {
        if (amount == null || amount.isBlank())
            return Long.MAX_VALUE;

        return requireNatural(amount).toLongSaturated();
    }

    @NonNull
    private OcEngineApiInstructionMode parseMode(String mode) {
        try {
            return OcEngineApiInstructionMode.valueOf(requireText(mode, "instructionMode").toUpperCase());
        } catch (@NonNull IllegalArgumentException e) {
            throw OcServerCommandRejected.badRequest("instructionMode '" + mode + "' is not a mode");
        }
    }

    @NonNull
    private List<@NonNull String> orEmpty(List<String> tags) {
        return tags == null ? List.of() : tags;
    }

    // ---------- id and dimension plumbing ----------

    /** Engine instance id {@code "i<n>"} to the api numeric id. */
    public static long apiId(@NonNull String engineId) {
        if (engineId.length() < 2 || engineId.charAt(0) != 'i')
            throw new IllegalStateException("engine instance id '" + engineId + "' is not in the i<n> form");

        return Long.parseLong(engineId.substring(1));
    }

    /** The api numeric id back to the engine instance id form. */
    public static String engineId(long apiId) {
        return "i" + apiId;
    }

    /** The dimension's ordinal in the flattened dimension list; identity based. */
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
    private OcApiChunkMeta chunkMeta(long dimensionId, long chunkX, long chunkY) {
        var meta = new OcApiChunkMeta();
        meta.setDimensionId(dimensionId);
        meta.setX(chunkX);
        meta.setY(chunkY);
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

    /**
     * The entity payload straight off the instance's precise location ({@code getLocation()}):
     * the dimension id is the location dimension's ordinal, x/y the double tile coordinates. The
     * location is the single source of truth — an instance standing in a chunk always carries one,
     * so no caller-supplied dimension bookkeeping is needed.
     */
    @Override
    public @NonNull OcApiEntity entity(@NonNull OcEngineEntityInstance instance) {
        var location = instance.getLocation();
        var dto = new OcApiEntity();
        dto.setId(apiId(instance.getId()));
        dto.setTypeName(instance.getType().getName());
        dto.setDimensionId(dimensionIdOf((OcEngineDimension) location.getDimension()));
        dto.setX(location.getX());
        dto.setY(location.getY());
        dto.setRotation(instance.getRotation());
        dto.setHealth(instance.getHealth().toString());
        dto.setShield(instance.getShield().toString());
        return dto;
    }

    /**
     * The building payload straight off the instance's anchor location ({@code getLocation()}):
     * the dimension id is the location dimension's ordinal, x/y the long anchor tile coordinates
     * (top left corner of the footprint).
     */
    @Override
    public @NonNull OcApiBuilding building(@NonNull OcEngineBuildingInstance instance) {
        var location = instance.getLocation();
        var dto = new OcApiBuilding();
        dto.setId(apiId(instance.getId()));
        dto.setTypeName(instance.getType().getName());
        dto.setDimensionId(dimensionIdOf((OcEngineDimension) location.getDimension()));
        dto.setX(location.getX());
        dto.setY(location.getY());
        dto.setWidth(instance.getType().getWidth());
        dto.setHeight(instance.getType().getHeight());
        dto.setHealth(instance.getHealth().toString());
        dto.setShield(instance.getShield().toString());
        return dto;
    }

}

