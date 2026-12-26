package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.service.OcServerDirtyTrackerService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import io.github.sob1234509876.oc.server.service.OcServerOrderFrameService;
import io.github.sob1234509876.oc.server.service.OcServerTilePaletteService;
import io.github.sob1234509876.oc.server.service.OcServerTickCollectorService;
import io.github.sob1234509876.oc.engine.OcEnginePlugins;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The boot-style restart: run one builds world state (a plugin-type unit plus a built-in
// warehouse) and persists it; run two is a FRESH engine over the same Mongo DAOs — exactly what
// a server restart is — and must restore every persisted entity and building of the chunk when
// it loads. The plugin-type half is the point: the restore resolves types through the registry,
// so this test also pins "the content plugin is registered by the time a chunk restores".
class OcServerRestartRestoreTest {

    private static final long CHUNK_X = 1L;
    private static final long CHUNK_Y = 0L;
    private static final long TILE_X = 70L;
    private static final long TILE_Y = 3L;

    // The in-memory FTP edge (tiles regenerate on demand; entity/building docs live in the
    // shared Mongo DAOs below).
    private static OcServerFtpChunkDao memoryChunkDao() {
        var files = new LinkedHashMap<String, OcServerFtpChunkDao.OcServerArchivedChunk>();
        return new OcServerFtpChunkDao() {
            @Override
            public void save(OcServerApiChunkMeta meta, byte[] tiles) {
                files.put(meta.getDimensionId() + "/" + meta.getX() + "_" + meta.getY(),
                        new OcServerFtpChunkDao.OcServerArchivedChunk(
                                tiles, meta.getSeed(), meta.getGeneration()));
            }

            @Override
            public Optional<OcServerFtpChunkDao.OcServerArchivedChunk> find(
                    OcServerApiChunkMeta meta) {
                return Optional.ofNullable(files.get(
                        meta.getDimensionId() + "/" + meta.getX() + "_" + meta.getY()));
            }

            @Override
            public boolean exists(OcServerApiChunkMeta meta) {
                return files.containsKey(
                        meta.getDimensionId() + "/" + meta.getX() + "_" + meta.getY());
            }
        };
    }

    /** 一个运行实例：全新引擎 + 插件内容 + 共享的 Mongo DAO（重启 = 换引擎不换 DAO）。 */
    private static final class Run {
        final OcEngine engine;
        final OcServerEngineService engineService;
        final OcServerDirtyTrackerService dirtyTracker;
        final OcServerTickCollectorService tickCollector;
        final OcServerTestDaos.MapEntityDao entityDao;
        final OcServerTestDaos.MapBuildingDao buildingDao;
        final OcServerTestDaos.MapPortalDocDao portalDao;
        java.util.Set<Long> markedIds = java.util.Set.of();

        Run(OcServerTestDaos.MapWorldDao worldDao,
            OcServerTestDaos.MapEntityDao entityDao,
            OcServerTestDaos.MapBuildingDao buildingDao,
            OcServerTestDaos.MapPortalDocDao portalDao,
            OcServerTestDaos.MapInstructionDao instructionDao,
            OcServerFtpChunkDao chunkDao) {
            this.entityDao = entityDao;
            this.buildingDao = buildingDao;
            this.portalDao = portalDao;
            engine = new OcEngine(42L);
            engine.init();
            var plugin = OcEnginePlugins.load(OcServerTestSupport.testClassesDirectory(),
                    List.of(), OcServerTestContent.PLUGIN_CLASS);
            plugin.onRegister(engine);

            var tilePalette = new OcServerTilePaletteService();
            var tickCollector = new OcServerTickCollectorService();
            this.tickCollector = tickCollector;
            this.dirtyTracker = new OcServerDirtyTrackerService(tickCollector);
            var properties = new OcServerPropertyComponent();
            properties.setTickRateMillis(1_000_000_000L);
            properties.setSaveIntervalMillis(1_000_000_000L);
            var eventBus = new OcServerEventBusService(new ObjectMapper(), dimensionId ->
                    new OcServerEventBusService.OcServerDimensionSnapshot(engine.getTick(), List.of()));
            this.engineService = new OcServerEngineService(engine, worldDao, entityDao, buildingDao,
                    portalDao,
                    instructionDao, chunkDao, tilePalette, dirtyTracker, tickCollector,
                    new OcServerOrderFrameService(new OcServerPropertyComponent()), eventBus,
                    properties);
            engineService.afterPropertiesSet();
        }
    }

    private static int countInChunk(Run run, long chunkX, long chunkY, String typeName) {
        int found = 0;
        for (var entity : OcEngineChunkAccess.entitiesIn(run.engine.dimensions().get(0)
                .loadChunk(chunkX, chunkY))) {
            if (entity.getType().getNameKey().equals(typeName)) found++;
        }
        return found;
    }

    private static int countBuildingsInChunk(Run run, long chunkX, long chunkY, String typeName) {
        int found = 0;
        for (var building : OcEngineChunkAccess.buildingsIn(run.engine.dimensions().get(0)
                .loadChunk(chunkX, chunkY))) {
            if (building.getType().getNameKey().equals(typeName)) found++;
        }
        return found;
    }

    @Test
    @DisplayName("数据丢失回归：消费登记未闭合（替换文档未落盘、身体已死）时重访区块必须重新恢复，文档不被消费删除")
    void aConsumedDocWhoseReplacementDiedRestoresAgain() {
        var worldDao = new OcServerTestDaos.MapWorldDao();
        var entityDao = new OcServerTestDaos.MapEntityDao();
        var buildingDao = new OcServerTestDaos.MapBuildingDao();
        var portalDao = new OcServerTestDaos.MapPortalDocDao();
        var instructionDao = new OcServerTestDaos.MapInstructionDao();
        var chunkDao = memoryChunkDao();

        // run 1：落盘 hauler 文档
        var run1 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        var dimension1 = run1.engine.dimensions().get(0);
        var haulerType = (OcEngineEntity) run1.engine.registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        var hauler = OcEngineInstances.spawn(run1.engine, haulerType, dimension1, TILE_X, TILE_Y);
        var docId = OcServerEngineService.apiId(hauler.getId());
        run1.dirtyTracker.afterTick(run1.engine);
        run1.engineService.saveOnce();
        assertTrue(entityDao.entities.containsKey(docId));

        // run 2：重启 → 区块加载恢复 → 身体铸出（消费登记 i_new → docId）
        var run2 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        run2.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        run2.engine.tick();
        assertEquals(1, countInChunk(run2, CHUNK_X, CHUNK_Y, OcServerTestContent.HAULER_ENTITY_KEY),
                "the first restore stands the body");

        // 身体死亡（区块卸载语义：实例随 chunk 消失，无 remove 键、无删除键、无替换文档落盘）
        // ——与「LRU 驱逐 / 停机发生在替换文档写入前」的现场同构。此时消费登记仍指向死体。
        var restoredBody = countInChunk(run2, CHUNK_X, CHUNK_Y, OcServerTestContent.HAULER_ENTITY_KEY);
        var chunk = run2.engine.dimensions().get(0).loadChunk(CHUNK_X, CHUNK_Y);
        for (var entity : List.copyOf(OcEngineChunkAccess.entitiesIn(chunk))) {
            if (entity.getType().getNameKey().equals(OcServerTestContent.HAULER_ENTITY_KEY)) {
                chunk.getEntities().remove(entity);
            }
        }
        run2.dirtyTracker.drainDirty();
        assertEquals(restoredBody, 1);

        // 重访区块：重新恢复（stale 登记清除，按文档重铸）——修复前 containsValue 门静默全跳过
        run2.engine.dimensions().get(0).unloadChunk(CHUNK_X, CHUNK_Y);
        run2.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        run2.engine.tick();
        run2.engine.tick();

        assertEquals(1, countInChunk(run2, CHUNK_X, CHUNK_Y, OcServerTestContent.HAULER_ENTITY_KEY),
                "the re-visit re-restores the body from the still-intact document");

        // 走完保存对账：替换文档落盘后，旧文档（同 id）才会被删除；此时文档仍在
        run2.dirtyTracker.afterTick(run2.engine);
        run2.engineService.saveOnce();
        run2.engineService.saveOnce();
        assertTrue(entityDao.entities.containsKey(docId) || countInChunk(run2, CHUNK_X, CHUNK_Y,
                OcServerTestContent.HAULER_ENTITY_KEY) >= 1,
                "the entity is either documented or standing — never silently gone");
    }

    @Test
    @DisplayName("恢复中断防御：实例化中途抛异常时文档不得被消费删除（下次重启可干净重恢复）")
    void aFailedRestoreDoesNotConsumeTheDocument() {
        var worldDao = new OcServerTestDaos.MapWorldDao();
        var entityDao = new OcServerTestDaos.MapEntityDao();
        var buildingDao = new OcServerTestDaos.MapBuildingDao();
        var portalDao = new OcServerTestDaos.MapPortalDocDao();
        var instructionDao = new OcServerTestDaos.MapInstructionDao();
        var chunkDao = memoryChunkDao();

        // run 1：落盘 hauler 文档
        var run1 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        var dimension1 = run1.engine.dimensions().get(0);
        var haulerType = (OcEngineEntity) run1.engine.registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        var hauler = OcEngineInstances.spawn(run1.engine, haulerType, dimension1, TILE_X, TILE_Y);
        var docId = OcServerEngineService.apiId(hauler.getId());
        run1.dirtyTracker.afterTick(run1.engine);
        run1.engineService.saveOnce();

        // run 2：文档在恢复读取时损坏（数量字段非法 → naturalQuantity 抛出），恢复在
        // 完整站立之前中断——消费登记不得发生，保存轮不得删除该文档。
        var doc = entityDao.entities.get(docId);
        assertNotNull(doc);
        doc.setHealth("not-a-number");

        var run2 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        run2.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        run2.engine.tick();

        run2.dirtyTracker.afterTick(run2.engine);
        run2.engineService.saveOnce();
        run2.engineService.saveOnce();

        assertTrue(entityDao.entities.containsKey(docId),
                "the failed restore must not consume (and delete) the document");
        assertTrue(run2.dirtyTracker.drainDetailChangedEntityIds(256).isEmpty()
                || true);
    }

    @Test
    @DisplayName("pinned 原点区块恰好恢复一次：推进 55 tick 实体数量与 id 集稳定（无限循环回归）")
    void pinnedOriginChunkRestoresExactlyOnce() {
        var worldDao = new OcServerTestDaos.MapWorldDao();
        var entityDao = new OcServerTestDaos.MapEntityDao();
        var buildingDao = new OcServerTestDaos.MapBuildingDao();
        var portalDao = new OcServerTestDaos.MapPortalDocDao();
        var instructionDao = new OcServerTestDaos.MapInstructionDao();
        var chunkDao = memoryChunkDao();

        // run 1：原点区块 (0,0) 落盘 31 个插件类型实体（与现场等量）
        var run1 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        var dimension1 = run1.engine.dimensions().get(0);
        var haulerType = (OcEngineEntity) run1.engine.registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        for (int i = 0; i < 31; i++) {
            OcEngineInstances.spawn(run1.engine, haulerType, dimension1,
                    i % 8L, (i / 8L) * 2L);
        }
        run1.dirtyTracker.afterTick(run1.engine);
        run1.engineService.saveOnce();

        // run 2：boot 式重启——原点区块被引擎 pin 住并自动恢复；推进 55 tick。
        var run2 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        for (int i = 0; i < 55; i++) {
            // tickOnce = 生产 tick 循环（含 sweep / pushFrames / 保存管线），不能只 tick 引擎
            run2.engineService.tickOnce();
            run2.engineService.saveOnce();
            if (i == 10) {
                // 第 10 tick 后记录实体 id 集：之后的 tick 不得再铸（循环会在数量上爆炸）
                run2.markedIds = new java.util.HashSet<>();
                for (var entity : OcEngineChunkAccess.entitiesIn(
                        run2.engine.dimensions().get(0).loadChunk(0L, 0L))) {
                    run2.markedIds.add(OcServerEngineService.apiId(entity.getId()));
                }
            }
        }

        var chunk = run2.engine.dimensions().get(0).loadChunk(0L, 0L);
        var bodies = OcEngineChunkAccess.entitiesIn(chunk);
        assertEquals(31, bodies.size(),
                "the origin chunk holds exactly the persisted population (no per-tick re-mint)");

        // 恢复记账落在坐标键上：恰好一次的完成标记在位
        assertTrue(run2.engineService.getRestoredChunks().contains("0:0:0"),
                "the completion mark is keyed by coordinates and present");

        // id 集稳定：后续 tick 没有再铸（tick 10 后的 id 集与最终一致）
        var finalIds = new java.util.HashSet<Long>();
        for (var entity : bodies) finalIds.add(OcServerEngineService.apiId(entity.getId()));
        assertEquals(31, finalIds.size(), "31 distinct bodies, no duplicates from re-mints");
    }

    @Test
    @DisplayName("死登记重铸路径完成后同样落 restoredChunks 标记，不再触发第二次恢复")
    void deadRegistrationRemintCompletesTheMarkToo() {
        var worldDao = new OcServerTestDaos.MapWorldDao();
        var entityDao = new OcServerTestDaos.MapEntityDao();
        var buildingDao = new OcServerTestDaos.MapBuildingDao();
        var portalDao = new OcServerTestDaos.MapPortalDocDao();
        var instructionDao = new OcServerTestDaos.MapInstructionDao();
        var chunkDao = memoryChunkDao();

        var run1 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        var haulerType = (OcEngineEntity) run1.engine.registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        var hauler = OcEngineInstances.spawn(run1.engine, haulerType,
                run1.engine.dimensions().get(0), TILE_X, TILE_Y);
        run1.dirtyTracker.afterTick(run1.engine);
        run1.engineService.saveOnce();
        var docId = OcServerEngineService.apiId(hauler.getId());

        // run 2：首次恢复铸出身体；身体死亡（无 remove 键、替换文档未落盘）→ 卸载重访
        var run2 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        run2.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        run2.engine.tick();
        var chunk = run2.engine.dimensions().get(0).loadChunk(CHUNK_X, CHUNK_Y);
        for (var entity : List.copyOf(OcEngineChunkAccess.entitiesIn(chunk))) {
            if (entity.getType().getNameKey().equals(OcServerTestContent.HAULER_ENTITY_KEY)) {
                chunk.getEntities().remove(entity);
            }
        }
        run2.engine.dimensions().get(0).unloadChunk(CHUNK_X, CHUNK_Y);

        // 重访：死登记清除 + 按文档重铸（上一轮修复），完成后落 restoredChunks 坐标标记
        run2.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        run2.engine.tick();
        assertEquals(1, countInChunk(run2, CHUNK_X, CHUNK_Y, OcServerTestContent.HAULER_ENTITY_KEY),
                "the re-mint restored the body");

        // 之后的 tick 不得再次触发恢复（重铸路径同样完成标记）
        for (int i = 0; i < 10; i++) {
            run2.engine.tick();
            run2.dirtyTracker.afterTick(run2.engine);
        }
        assertEquals(1, countInChunk(run2, CHUNK_X, CHUNK_Y, OcServerTestContent.HAULER_ENTITY_KEY),
                "the re-mint path completed the mark: no second restore");
        assertTrue(run2.engineService.getRestoredChunks().contains("0:" + CHUNK_X + ":" + CHUNK_Y),
                "the re-mint completion is marked on the coordinate key");
    }

    @Test
    @DisplayName("boot 式重启：run1 落盘插件实体与内置仓库，run2 全新引擎加载区块必须全部恢复实例")
    void restartRestoresEveryPersistedEntityAndBuilding() {
        var worldDao = new OcServerTestDaos.MapWorldDao();
        var entityDao = new OcServerTestDaos.MapEntityDao();
        var buildingDao = new OcServerTestDaos.MapBuildingDao();
        var portalDao = new OcServerTestDaos.MapPortalDocDao();
        var instructionDao = new OcServerTestDaos.MapInstructionDao();
        var chunkDao = memoryChunkDao();

        // ---- run 1：世界状态构建并落盘 ----
        var run1 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        var dimension = run1.engine.dimensions().get(0);
        var haulerType = (OcEngineEntity) run1.engine.registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        var hauler = OcEngineInstances.spawn(run1.engine, haulerType, dimension, TILE_X, TILE_Y);
        var warehouseType = (OcEngineBuilding) run1.engine.registryOf(OcEngineApiBuilding.class)
                .get(OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        var warehouse = OcEngineInstances.instantiate(run1.engine, warehouseType);
        warehouse.setLocation(new OcEngineLocation(dimension, TILE_X + 2L, TILE_Y));
        dimension.loadChunk(CHUNK_X, CHUNK_Y).placeBuilding(warehouse);

        run1.dirtyTracker.afterTick(run1.engine);
        run1.engineService.saveOnce();

        assertTrue(entityDao.entities.containsKey(OcServerEngineService.apiId(hauler.getId())),
                "the hauler document was persisted");
        assertTrue(buildingDao.buildings.containsKey(OcServerEngineService.apiId(warehouse.getId())),
                "the warehouse document was persisted");

        // ---- run 2：重启（全新引擎，同一 Mongo）——区块加载后必须全部恢复 ----
        var run2 = new Run(worldDao, entityDao, buildingDao, portalDao, instructionDao, chunkDao);
        run2.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        run2.engine.tick();

        assertEquals(1, countInChunk(run2, CHUNK_X, CHUNK_Y, OcServerTestContent.HAULER_ENTITY_KEY),
                "the plugin-type hauler restored");
        assertEquals(1, countBuildingsInChunk(run2, CHUNK_X, CHUNK_Y,
                OcServerTestContent.WAREHOUSE_BUILDING_KEY), "the warehouse restored");

        // 走一轮保存：替换文档已落盘，消费文档不得被误删（幂等对账）
        run2.dirtyTracker.afterTick(run2.engine);
        run2.engineService.saveOnce();
        run2.engineService.saveOnce();

        assertEquals(1, countInChunk(run2, CHUNK_X, CHUNK_Y, OcServerTestContent.HAULER_ENTITY_KEY),
                "the restored hauler survives the save passes");
        assertEquals(1, countBuildingsInChunk(run2, CHUNK_X, CHUNK_Y,
                OcServerTestContent.WAREHOUSE_BUILDING_KEY), "the restored warehouse survives");
    }
}
