package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The chunk load restore: a reloaded chunk (engine LRU eviction, restart) re-stands its
// persisted entities and buildings from the Mongo documents the dirty tracker saved, with the
// full inventory contents (the doc variants ride uncapped where the wire rows truncate). The
// eviction is simulated at the dimension seam — strip the chunk's instances and drop it from
// the loaded set — exactly what the engine's LRU pass does to an empty-candidate chunk, then
// the server's load path (chunkView → staged task) rebuilds it.
class OcServerChunkRestoreTest {

    // The in-memory FTP edge (the archive test's stub): the real chunk DAO talks FTP through the
    // property component, which the pure fixture does not wire, so the tile archive round-trips
    // through a map instead.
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

    // The fixture every restore test runs on: content plugin + stubbed FTP edge, so saveOnce
    // archives the tiles the reload then serves.
    private static OcServerTestSupport.Fixture restoreFixture() {
        return new OcServerTestSupport.Fixture(42L, true, memoryChunkDao());
    }

    // The stocked warehouse's chunk: everything happens in (1, 0) so the origin chunk every
    // tick re-loads stays out of the way.
    private static final long CHUNK_X = 1L;
    private static final long CHUNK_Y = 0L;
    private static final long WAREHOUSE_X = 70L;
    private static final long WAREHOUSE_Y = 3L;
    private static final long HAULER_X = 70L;
    private static final long HAULER_Y = 9L;

    @Test
    @DisplayName("建筑带库存内容：驱逐重载后建筑与地板库存原样恢复（实例为新 id）")
    void buildingWithStockSurvivesTheChunkReload() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var warehouse = placeWarehouse(fx, WAREHOUSE_X, WAREHOUSE_Y);
        warehouse.setHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(321L)));

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        // The eviction seam: lift the building off its tile and drop the chunk from the loaded
        // set, the same nothing-alive contract the engine's LRU pass honours.
        var chunk = dimension.loadChunk(CHUNK_X, CHUNK_Y);
        chunk.removeBuilding(warehouse);
        dimension.unloadChunk(CHUNK_X, CHUNK_Y);

        fx.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        fx.engine.tick();

        var restored = onlyBuilding(fx, dimension);
        assertNotNull(restored, "the reloaded chunk carries the warehouse again");
        assertEquals(OcServerTestContent.WAREHOUSE_BUILDING_KEY, restored.getType().getNameKey());
        assertEquals(WAREHOUSE_X, restored.getLocation().getX());
        assertEquals(WAREHOUSE_Y, restored.getLocation().getY());
        assertEquals(0L, restored.getHealth()
                        .compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(321L))),
                "the persisted health rides back");
        assertNotEquals(warehouse.getId(), restored.getId(),
                "the restore re-mints the instance id");
        var stock = (OcEngineInventoryInstance) restored.getInventories().get(0);
        assertStock(stock, OcEngine.IRON_ORE_ITEM_KEY, 30L);
        assertStock(stock, OcEngine.IRON_INGOT_ITEM_KEY, 12L);
    }

    @Test
    @DisplayName("实体带背包：驱逐重载后非玩家实体、精确位置、朝向、生命与背包内容恢复")
    void entityWithBagSurvivesTheChunkReload() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var hauler = spawnHauler(fx, HAULER_X, HAULER_Y);
        hauler.setRotation(1.25d);
        hauler.setHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(25L)));
        hauler.setShield(OcGggBigIntegerNumber.of(BigInteger.valueOf(11L)));
        var bag = (OcEngineInventoryInstance) hauler.getInventories().get(0);
        OcEngineInventoryAccess.put(bag, fxItem(fx, OcEngine.IRON_ORE_ITEM_KEY),
                OcGggBigIntegerNumber.of(BigInteger.valueOf(7L)));

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        var chunk = dimension.loadChunk(CHUNK_X, CHUNK_Y);
        chunk.getEntities().remove(hauler);
        dimension.unloadChunk(CHUNK_X, CHUNK_Y);

        fx.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        fx.engine.tick();

        var restored = onlyEntityOfType(fx, dimension, OcServerTestContent.HAULER_ENTITY_KEY);
        assertNotNull(restored, "the reloaded chunk carries the hauler again");
        assertEquals(HAULER_X + 0.5d, restored.getLocation().getX(),
                "the precise position rides back, not the tile centre snap");
        assertEquals(HAULER_Y + 0.5d, restored.getLocation().getY());
        assertEquals(1.25d, restored.getRotation());
        assertEquals(0L, restored.getHealth()
                        .compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(25L))),
                "the persisted health rides back");
        assertEquals(0L, restored.getShield()
                        .compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(11L))),
                "the persisted shield rides back");
        assertNotEquals(hauler.getId(), restored.getId(),
                "the restore re-mints the instance id");
        var restoredBag = (OcEngineInventoryInstance) restored.getInventories().get(0);
        assertStock(restoredBag, OcEngine.IRON_ORE_ITEM_KEY, 7L);
    }

    @Test
    @DisplayName("叠放不丢：同类型同坐标的两个单位（训练单位堆在工厂旁）驱逐重载后都恢复")
    void stackedUnitsOnOneTileAllSurviveTheChunkReload() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var first = spawnHauler(fx, HAULER_X, HAULER_Y);
        var second = spawnHauler(fx, HAULER_X, HAULER_Y);

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        var chunk = dimension.loadChunk(CHUNK_X, CHUNK_Y);
        chunk.getEntities().remove(first);
        chunk.getEntities().remove(second);
        dimension.unloadChunk(CHUNK_X, CHUNK_Y);

        fx.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        fx.engine.tick();

        var restored = 0;
        for (var entity : OcEngineChunkAccess.entitiesIn(dimension.loadChunk(CHUNK_X, CHUNK_Y))) {
            if (entity.getType().getNameKey().equals(OcServerTestContent.HAULER_ENTITY_KEY))
                restored++;
        }
        assertEquals(2, restored, "both stacked units come back; a stack is not a duplicate");
    }

    @Test
    @DisplayName("旧文档清理：恢复出的单位换新 id 重新存档后，旧 id 的文档被删除（否则每次重启翻倍）")
    void restoreReplacesTheConsumedDocument() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var hauler = spawnHauler(fx, HAULER_X, HAULER_Y);
        long oldDocId = OcServerEngineService.apiId(hauler.getId());

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();
        assertTrue(fx.entityDao.entities.containsKey(oldDocId), "the document exists before the reload");

        var chunk = dimension.loadChunk(CHUNK_X, CHUNK_Y);
        chunk.getEntities().remove(hauler);
        dimension.unloadChunk(CHUNK_X, CHUNK_Y);

        fx.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        fx.engine.tick();
        fx.dirtyTracker.afterTick(fx.engine);
        // Pass one writes the re-minted instance and ages the consumed document; pass two deletes it
        fx.engineService.saveOnce();
        fx.engineService.saveOnce();

        var haulerDocs = fx.entityDao.entities.values().stream()
                .filter(doc -> doc.getTypeName().equals(OcServerTestContent.HAULER_ENTITY_KEY))
                .toList();
        assertEquals(1, haulerDocs.size(), "exactly one document for the unit");
        assertNotEquals(oldDocId, haulerDocs.get(0).getId(), "the survivor is the re-saved document");
    }

    @Test
    @DisplayName("归属不随移动丢失：单位跨区块产生的移除键不释放归属（玩家角色无签发者，否则过一次门就指挥不动）")
    void movingBetweenChunksKeepsTheOwnershipClaim() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var hauler = spawnHauler(fx, HAULER_X, HAULER_Y);
        long id = OcServerEngineService.apiId(hauler.getId());
        long owner = 4242L;
        fx.engineService.claim(id, owner);

        // The bookkeeping of a chunk crossing: the body leaves one chunk's list and joins the
        // neighbor's, which the tracker reports as a removal plus an add under the same id.
        dimension.loadChunk(CHUNK_X, CHUNK_Y).getEntities().remove(hauler);
        dimension.loadChunk(CHUNK_X + 1, CHUNK_Y).getEntities().add(hauler);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        assertDoesNotThrow(() -> fx.engineService.orderSnapshot(owner, id),
                "the unit is still in the world, so its owner still commands it");
    }

    @Test
    @DisplayName("引擎自行加载的区块（重启后的原点区块）也恢复存档人口：不经视图接口，由 tick 扫描补做")
    void engineLoadedChunksRestoreThroughTheTickSweep() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var hauler = spawnHauler(fx, HAULER_X, HAULER_Y);

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        // The chunk stays loaded, exactly as the engine's own loading leaves it after a
        // restart; only the body is gone. No view is ever requested for the chunk.
        dimension.loadChunk(CHUNK_X, CHUNK_Y).getEntities().remove(hauler);

        // Sweep on the first tick stages the restore, the next tick runs it
        fx.engineService.tickOnce();
        fx.engineService.tickOnce();
        fx.engineService.tickOnce();

        var restored = 0;
        for (var entity : OcEngineChunkAccess.entitiesIn(dimension.loadChunk(CHUNK_X, CHUNK_Y))) {
            if (entity.getType().getNameKey().equals(OcServerTestContent.HAULER_ENTITY_KEY))
                restored++;
        }
        assertEquals(1, restored, "the engine-loaded chunk got its persisted unit back");
    }

    @Test
    @DisplayName("去重：同一区块两次触发加载路径只恢复一份（同类型同坐标跳过）")
    void twiceStagedLoadRestoresThePopulationOnce() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        placeWarehouse(fx, WAREHOUSE_X, WAREHOUSE_Y);
        spawnHauler(fx, HAULER_X, HAULER_Y);

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        var chunk = dimension.loadChunk(CHUNK_X, CHUNK_Y);
        chunk.getEntities().clear();
        for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
            chunk.removeBuilding(building);
        }
        dimension.unloadChunk(CHUNK_X, CHUNK_Y);

        // Two racing REST views stage the load twice; both bodies run on the same tick.
        fx.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        fx.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        fx.engine.tick();

        assertEquals(1, countEntitiesOfType(fx, dimension, OcServerTestContent.HAULER_ENTITY_KEY),
                "one hauler, not one per staged load");
        assertEquals(1, countBuildingsOfType(fx, dimension,
                OcServerTestContent.WAREHOUSE_BUILDING_KEY), "one warehouse, not one per staged load");
    }

    @Test
    @DisplayName("玩家 avatar 不被双生：avatar 文档被恢复路径跳过，供给路径独占生成")
    void playerAvatarDocumentDoesNotSpawnATwin() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var avatar = fx.spawnPlayer(HAULER_X, HAULER_Y);

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        assertTrue(fx.entityDao.entities
                        .containsKey(OcServerEngineService.apiId(avatar.getId())),
                "the avatar's document was persisted like any entity's");

        var chunk = dimension.loadChunk(CHUNK_X, CHUNK_Y);
        chunk.getEntities().remove(avatar);
        dimension.unloadChunk(CHUNK_X, CHUNK_Y);

        fx.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        fx.engine.tick();

        assertEquals(0, countEntitiesOfType(fx, dimension, OcServerEngineService.PLAYER_ENTITY_KEY),
                "the restore path must not twin the avatar; the supply path owns the body");
        assertTrue(fx.entityDao.entities
                        .containsKey(OcServerEngineService.apiId(avatar.getId())),
                "the avatar's document stays dormant, never restored nor deleted");
    }

    @Test
    @DisplayName("文档保真：脏表存 uncapped 库存清单，推送行为瘦身行（详情走 entity-changed ID 通道）")
    void dirtyMapFilesTheUncappedDocWhileTheWireRowIsSlim() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var hauler = spawnHauler(fx, 2L, 2L);
        var bag = (OcEngineInventoryInstance) hauler.getInventories().get(0);

        // Ten distinct stacks: beyond the wire summary's cap.
        for (int i = 0; i < 10; i++) {
            var item = new OcEngineItem("oc.servertest.item.part-" + i, "test part " + i, 0L,
                    OcEngineTextures.DEFAULT_TEXTURE);
            OcEngineInventoryAccess.put(bag, item,
                    OcGggBigIntegerNumber.of(BigInteger.valueOf(i + 1L)));
        }

        var wire = fx.engineService.entity(hauler);
        assertNotNull(wire.getInventories());
        assertEquals(1, wire.getInventories().size());
        assertEquals(OcServerEngineService.INVENTORY_ITEMS_CAP, wire.getInventories().get(0)
                .getItems().size(), "the wire projection truncates at the cap");
        assertTrue(wire.getInventories().get(0).isTruncated(), "the cut is flagged");

        var doc = fx.engineService.entityDoc(hauler);
        assertNotNull(doc.getInventories());
        assertEquals(10, doc.getInventories().get(0).getItems().size(),
                "the persistence document carries the whole floor");
        assertFalse(doc.getInventories().get(0).isTruncated());
        assertEquals("oc.servertest.item.part-0", doc.getInventories().get(0).getItems().get(0)
                .getName());
        assertEquals("10", doc.getInventories().get(0).getItems().get(9).getAmount());

        fx.dirtyTracker.afterTick(fx.engine);

        var dirty = fx.dirtyTracker.drainDirty();
        var filed = (OcServerApiEntity) dirty.get("entity:"
                + OcServerEngineService.apiId(hauler.getId()));
        assertNotNull(filed);
        assertNotNull(filed.getInventories());
        assertEquals(10, filed.getInventories().get(0).getItems().size(),
                "the dirty map files the doc variant the save pass persists");

        // The push row is slim: movement fields only, NO detail slots — the stock change rides
        // the entity-changed id channel and the REST projection carries the capped floor.
        var line = fx.tickCollector.drainEntityChanges(128).stream()
                .filter(candidate -> candidate.get("id")
                        .equals(OcServerEngineService.apiId(hauler.getId())))
                .findFirst().orElseThrow();
        assertFalse(line.containsKey(OcServerApiEntity.INVENTORIES_FIELD),
                "the pushed row carries no inventories slot (entity-changed owns details)");
        assertFalse(line.containsKey(OcServerApiEntity.FACTORY_FIELD),
                "the pushed row carries no factory slot");
        assertFalse(line.containsKey(OcServerApiEntity.CARRIER_FIELD),
                "the pushed row carries no carrier slot");
        assertFalse(line.containsKey(OcServerApiEntity.BUILDER_FIELD),
                "the pushed row carries no builder slot");
        assertTrue(line.containsKey(OcServerApiEntity.HEALTH_FIELD),
                "the movement/scalar fields still stream");
    }

    @Test
    @DisplayName("视图重载消费旧文档：重载重铸的新文档落盘后，旧文档在保存轮被删除（不翻倍）")
    void aChunkViewReloadConsumesTheOldDocumentInsteadOfDoubling() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var hauler = spawnHauler(fx, HAULER_X, HAULER_Y);
        long oldDocId = OcServerEngineService.apiId(hauler.getId());

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();
        assertTrue(fx.entityDao.entities.containsKey(oldDocId), "the document exists before the reload");

        // Evict and reload through the REST chunk view.
        var chunk = dimension.loadChunk(CHUNK_X, CHUNK_Y);
        chunk.getEntities().remove(hauler);
        dimension.unloadChunk(CHUNK_X, CHUNK_Y);

        fx.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        // The staged task re-mints the body; the forced save rides this tick's batch so the
        // replacement document exists even though the unit never moves again.
        fx.engineService.tickOnce();

        fx.engineService.saveOnce();
        fx.engineService.saveOnce();

        var haulerDocs = fx.entityDao.entities.values().stream()
                .filter(doc -> doc.getTypeName().equals(OcServerTestContent.HAULER_ENTITY_KEY))
                .toList();
        assertEquals(1, haulerDocs.size(), "exactly one document for the unit after the reload");
        assertNotEquals(oldDocId, haulerDocs.get(0).getId(), "the survivor is the re-minted document");
        assertFalse(fx.entityDao.entities.containsKey(oldDocId),
                "the consumed document did not survive its replacement");
    }

    @Test
    @DisplayName("avatar 不翻倍：重落地新铸的身体消费记录遗留的旧 avatar 文档，保存轮删除")
    void reGroundingConsumesTheStaleAvatarDocument() {
        var fx = restoreFixture();
        var dimension = fx.engine.dimensions().get(0);
        var old = fx.spawnPlayer(2L, 2L);
        long oldDocId = OcServerEngineService.apiId(old.getId());

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();
        assertTrue(fx.entityDao.entities.containsKey(oldDocId), "the avatar document was persisted");

        // The body leaves the world (the restart semantic: no live avatar anywhere).
        dimension.loadChunk(0L, 0L).getEntities().remove(old);

        // Re-grounding through the player record, whose persisted entityId names the stale doc.
        var record = new OcServerApiPlayer();
        record.setId(OcServerTestSupport.PLAYER);
        record.setEntityId(oldDocId);
        fx.engineService.stageOpeningBase(record);
        fx.engine.tick();

        fx.engineService.tickOnce();
        fx.engineService.saveOnce();
        fx.engineService.saveOnce();

        long playerDocs = fx.entityDao.entities.values().stream()
                .filter(doc -> doc.getTypeName().equals(OcServerEngineService.PLAYER_ENTITY_KEY))
                .count();
        assertEquals(1, playerDocs, "exactly one avatar document survives the re-grounding");
        assertFalse(fx.entityDao.entities.containsKey(oldDocId),
                "the stale avatar document was consumed, not orphaned");
    }

    // ---------- helpers ----------

    // Places the warehouse type on the tile grid, engine thread style.
    private OcEngineBuildingInstance placeWarehouse(OcServerTestSupport.Fixture fx,
            long tileX, long tileY) {
        var dimension = fx.engine.dimensions().get(0);
        var type = (OcEngineBuilding) fx.engine.registryOf(OcEngineApiBuilding.class)
                .get(OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        var building = OcEngineInstances.instantiate(fx.engine, type);
        building.setLocation(new OcEngineLocation(dimension, tileX, tileY));
        dimension.loadChunk(Math.floorDiv(tileX, OcEngineApiChunk.DEFAULT_WIDTH),
                Math.floorDiv(tileY, OcEngineApiChunk.DEFAULT_HEIGHT)).placeBuilding(building);
        var stock = (OcEngineInventoryInstance) building.getInventories().get(0);
        OcEngineInventoryAccess.put(stock, fxItem(fx, OcEngine.IRON_ORE_ITEM_KEY),
                OcGggBigIntegerNumber.of(BigInteger.valueOf(30L)));
        OcEngineInventoryAccess.put(stock, fxItem(fx, OcEngine.IRON_INGOT_ITEM_KEY),
                OcGggBigIntegerNumber.of(BigInteger.valueOf(12L)));
        return building;
    }

    // Spawns the hauler type, engine thread style.
    private OcEngineEntityInstance spawnHauler(OcServerTestSupport.Fixture fx,
            long tileX, long tileY) {
        var type = (OcEngineEntity) fx.engine.registryOf(OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        return OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0),
                tileX, tileY);
    }

    // The registry's item instance for the named good; the registry put order guarantees the
    // plugin's pair (the ore/ingot the tests stock with).
    private OcEngineItem fxItem(OcServerTestSupport.Fixture fx, String nameKey) {
        return (OcEngineItem) fx.engine.registryOf(OcEngineApiItem.class).get(nameKey);
    }

    private OcEngineBuildingInstance onlyBuilding(OcServerTestSupport.Fixture fx,
            OcEngineDimension dimension) {
        var buildings = OcEngineChunkAccess.buildingsIn(dimension.loadChunk(CHUNK_X, CHUNK_Y));
        assertEquals(1, buildings.size(), "exactly one building in the reloaded chunk");
        return buildings.get(0);
    }

    private OcEngineEntityInstance onlyEntityOfType(OcServerTestSupport.Fixture fx,
            OcEngineDimension dimension, String typeName) {
        OcEngineEntityInstance found = null;
        for (var entity : OcEngineChunkAccess.entitiesIn(dimension.loadChunk(CHUNK_X, CHUNK_Y))) {
            if (entity.getType().getNameKey().equals(typeName)) {
                if (found != null) {
                    throw new AssertionError("more than one " + typeName + " in the chunk");
                }
                found = entity;
            }
        }
        return found;
    }

    private int countEntitiesOfType(OcServerTestSupport.Fixture fx, OcEngineDimension dimension,
            String typeName) {
        int total = 0;
        for (var entity : OcEngineChunkAccess.entitiesIn(dimension.loadChunk(CHUNK_X, CHUNK_Y))) {
            if (entity.getType().getNameKey().equals(typeName)) {
                total++;
            }
        }
        return total;
    }

    private int countBuildingsOfType(OcServerTestSupport.Fixture fx, OcEngineDimension dimension,
            String typeName) {
        int total = 0;
        for (var building : OcEngineChunkAccess.buildingsIn(dimension.loadChunk(CHUNK_X, CHUNK_Y))) {
            if (building.getType().getNameKey().equals(typeName)) {
                total++;
            }
        }
        return total;
    }

    // The engine quantities compare by value, never by identity.
    private void assertStock(OcEngineInventoryInstance inventory, String itemName, long expected) {
        assertEquals(0L, OcEngineInventoryAccess.amountOf(inventory, itemName)
                        .compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(expected))),
                "the restored floor holds " + expected + " " + itemName);
    }

}
