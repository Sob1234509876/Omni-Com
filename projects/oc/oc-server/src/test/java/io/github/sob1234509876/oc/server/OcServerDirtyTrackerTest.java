package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.entity.OcInstanceView;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The dirty tracker split by change frequency: movement fields (position/rotation) stream as
// quantized deltas against the pre-push snapshot (zero-quantized deltas produce no traffic,
// dropped frames self-heal from the 250 ms full-row verification), while detail-class fields
// (the component slots plus health/shield) and removals notify as ids on the entity-changed
// frame. Bullets are filtered out, and Mongo-facing removals are keyed for deletion.
class OcServerDirtyTrackerTest {

    // The movement delta row of the given id in the cycle, or null.
    private Object[] movementDeltaOf(OcServerTestSupport.Fixture fx, long id) {
        for (var row : fx.dirtyTracker.drainMovementDeltas()) {
            if (((Number) row[0]).longValue() == id) {
                return row;
            }
        }
        return null;
    }

    @Test
    @DisplayName("详情字段变更与仅位置变更分流：位置走增量包，详情/血量走 entity-changed")
    void detailChangesAndPositionChangesSplitIntoDifferentChannels() {
        var fx = OcServerTestSupport.fixture();
        var mover = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDetailChangedEntityIds(256);
        fx.dirtyTracker.drainMovementDeltas();

        // Position-only change: a quantized movement delta, never an entity-changed id.
        mover.setLocation(new OcEnginePreciseLocation(fx.engine.dimensions().get(0), 5.5d, 2.5d));
        fx.dirtyTracker.afterTick(fx.engine);
        var delta = movementDeltaOf(fx, OcServerEngineService.apiId(mover.getId()));
        assertNotNull(delta, "the position change streams as a movement delta");
        assertEquals(3.0, (double) (Double) delta[1], 1e-9, "dx vs the pre-push baseline");
        assertTrue(fx.dirtyTracker.drainDetailChangedEntityIds(256).isEmpty(),
                "a position-only change files no entity-changed id");

        // Detail change (a stock floor appears): the id rides the entity-changed channel.
        var bag = (io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance)
                mover.getInventories().get(0);
        OcEngineInventoryAccess.put(bag,
                (io.github.sob1234509876.oc.engine.gt.OcEngineItem)
                        fx.engine.registryOf(io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem.class)
                                .get(OcEngine.IRON_ORE_ITEM_KEY),
                OcGggBigIntegerNumber.of(BigInteger.TWO));
        fx.dirtyTracker.afterTick(fx.engine);
        var detailIds = fx.dirtyTracker.drainDetailChangedEntityIds(256);
        assertEquals(1, detailIds.size(), "exactly the changed entity's id");
        assertTrue(detailIds.contains(OcServerEngineService.apiId(mover.getId())),
                "the id is the entity whose details changed");
        assertTrue(fx.dirtyTracker.drainDetailChangedEntityIds(256).isEmpty(),
                "the drain removes reported ids (no duplicates next cycle)");

        // A fresh entity with components files its id too: its details never streamed.
        var spawned = fx.spawnPlayer(8, 8);
        fx.dirtyTracker.afterTick(fx.engine);
        assertTrue(fx.dirtyTracker.drainDetailChangedEntityIds(256)
                .contains(OcServerEngineService.apiId(spawned.getId())),
                "a fresh entity with components rides the id channel");
    }

    @Test
    @DisplayName("首次扫描回填现有实体并发出 chunk 帧；首见不是增量（基线建立），新实体下一 tick 进脏表")
    void subscriptionBackfillsAndTracks() {
        var fx = OcServerTestSupport.fixture();
        var first = fx.spawnPlayer(2, 2);

        fx.dirtyTracker.afterTick(fx.engine);

        var dirty = fx.dirtyTracker.drainDirty();
        var payload = (OcServerApiEntity) dirty.get("entity:" + OcServerEngineService.apiId(first.getId()));
        assertNotNull(payload);
        assertEquals(OcServerTestContent.PLAYER_ENTITY_KEY, payload.getTypeName());
        assertEquals(2.5, payload.getX());
        assertEquals("100", payload.getHealth());
        assertEquals("0", payload.getShield());

        // First sight establishes the baseline: no movement delta exists to send.
        assertTrue(fx.dirtyTracker.drainMovementDeltas().isEmpty(),
                "a first sight carries no delta (the 250 ms full row introduces the entity)");

        var chunkFrame = fx.tickCollector.drainBroadcastFrames();
        assertEquals(1, chunkFrame.size());
        assertEquals("chunk", chunkFrame.get(0).get("event"));

        var second = fx.spawnPlayer(3, 3);
        fx.dirtyTracker.afterTick(fx.engine);

        var added = (OcServerApiEntity) fx.dirtyTracker.drainDirty()
                .get("entity:" + OcServerEngineService.apiId(second.getId()));
        assertNotNull(added);
    }

    @Test
    @DisplayName("子弹增删不进脏表也不进运动包")
    void bulletsFilteredOut() {
        var fx = OcServerTestSupport.fixture();
        fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.dirtyTracker.drainMovementDeltas();

        var chunk = fx.engine.dimensions().get(0).loadChunk(0, 0);
        var bulletType = new OcEngineBullet("shell", "test bullet", 0L);
        var bullet = new OcEngineBulletInstance("i9001", bulletType);
        bullet.setX(2.5);
        bullet.setY(2.5);
        OcEngineChunkAccess.addBullet(chunk, bullet);
        OcEngineChunkAccess.removeBullet(chunk, bullet);

        fx.dirtyTracker.afterTick(fx.engine);

        var dirty = fx.dirtyTracker.drainDirty();
        assertFalse(dirty.containsKey("entity:9001"));
        assertTrue(dirty.isEmpty());

        assertTrue(fx.dirtyTracker.drainMovementDeltas().isEmpty());
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty());
    }

    @Test
    @DisplayName("实体移除标记为待删除并进 entity-changed 的 removed 列表")
    void removalDetectedThroughDiff() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();

        var chunk = fx.engine.dimensions().get(0).loadChunk(0, 0);
        chunk.getEntities().remove(player);
        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainRemovals()
                .contains("entity:" + OcServerEngineService.apiId(player.getId())));
        assertTrue(fx.dirtyTracker.drainDirty().isEmpty());

        var removed = fx.dirtyTracker.drainRemovedIds(256);
        assertTrue(removed.contains(OcServerEngineService.apiId(player.getId())),
                "the removal rides the entity-changed frame's removed list");
    }

    @Test
    @DisplayName("同一 tick 内的区块间移动合并为一条增量：无待删除（不触发客户端失去选中）")
    void chunkCrossingMergesIntoOneAddLine() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.dirtyTracker.drainMovementDeltas();

        // The movement-shaped crossing: one location write pulls the instance out of chunk (0,0)
        // and into chunk (1,0); the delta diffs against the pre-push snapshot (2.5 → 65.5).
        player.setLocation(new OcEnginePreciseLocation(fx.engine.dimensions().get(0), 65.5d, 2.5d));
        fx.dirtyTracker.afterTick(fx.engine);

        var id = OcServerEngineService.apiId(player.getId());
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty(),
                "the mover is alive at its new address: no pending deletion");
        assertTrue(fx.dirtyTracker.drainDirty().containsKey("entity:" + id));

        var delta = movementDeltaOf(fx, id);
        assertNotNull(delta, "the crossing streams as one movement delta");
        assertEquals(63.0, (double) (Double) delta[1], 1e-9,
                "the delta carries the whole pre-push-to-arrival jump");
    }

    @Test
    @DisplayName("同区块移动产生量化增量；量化精度内的微动不产生流量；血量变更走 entity-changed")
    void walkingEntityStreamsQuantizedDeltas() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.dirtyTracker.drainMovementDeltas();

        // Stationary entity: equal payloads → no delta at all.
        fx.dirtyTracker.afterTick(fx.engine);
        assertTrue(fx.dirtyTracker.drainMovementDeltas().isEmpty());

        // Same-chunk movement: the position delta vs the pre-push snapshot, quantized.
        player.setLocation(new OcEnginePreciseLocation(fx.engine.dimensions().get(0), 5.5d, 2.5d));
        fx.dirtyTracker.afterTick(fx.engine);

        var id = OcServerEngineService.apiId(player.getId());
        var delta = movementDeltaOf(fx, id);
        assertNotNull(delta, "the walk streams one movement delta");
        assertEquals(3.0, (double) (Double) delta[1], 1e-9, "dx = 5.5 - 2.5");
        assertEquals(0.0, (double) (Double) delta[2], 1e-9, "dy unchanged");
        assertEquals(0.0, (double) (Double) delta[3], 1e-9, "rotation unchanged");
        assertTrue(fx.dirtyTracker.drainDirty().containsKey("entity:" + id));
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty());
    }

    @Test
    @DisplayName("量化内微动零流量：0.0005 瓦位移与 0.00005 圈转向不进运动包")
    void quantizedMicroJitterProducesNoTraffic() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.dirtyTracker.drainMovementDeltas();

        // Below the quantization precision (1e-3 position, 1e-4 rotation): quantized-zero,
        // which is the same judgement as "no change" — no delta row.
        player.setLocation(new OcEnginePreciseLocation(fx.engine.dimensions().get(0),
                2.5d + 0.0005d, 2.5d));
        player.setRotation(0.00005d);
        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainMovementDeltas().isEmpty(),
                "quantized-zero movement produces no traffic");
    }

    @Test
    @DisplayName("旋转增量跨 0/1 边界回绕：0.9 → 0.1 的 dr 是 +0.2 而非 -0.8")
    void rotationDeltaWrapsAcrossTheBoundary() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        player.setRotation(0.9d);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.dirtyTracker.drainMovementDeltas();

        player.setRotation(0.1d);
        fx.dirtyTracker.afterTick(fx.engine);

        var id = OcServerEngineService.apiId(player.getId());
        var delta = movementDeltaOf(fx, id);
        assertNotNull(delta, "the facing change streams a movement delta");
        assertEquals(0.0, (double) (Double) delta[1], 1e-9, "no position component");
        assertEquals(0.2, (double) (Double) delta[3], 1e-9,
                "dr wraps the short way across the 0/1 boundary");
    }

    @Test
    @DisplayName("血量变更重分类为详情变更：进 entity-changed，不进运动包")
    void healthChangesRideTheDetailChannel() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.dirtyTracker.drainMovementDeltas();

        player.setHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(88L)));
        fx.dirtyTracker.afterTick(fx.engine);

        var id = OcServerEngineService.apiId(player.getId());
        assertTrue(fx.dirtyTracker.drainMovementDeltas().isEmpty(),
                "a pure health change streams no movement delta");
        assertTrue(fx.dirtyTracker.drainDetailChangedEntityIds(256).contains(id),
                "the health change rides the entity-changed id channel");
    }

    @Test
    @DisplayName("建筑 tile 扫描 diff：落成/受损/离格全部走 entity-changed（建筑不动，无运动增量）")
    void buildingScanDiffTracksTileStanding() {
        var fx = OcServerTestSupport.fixture();
        var dimension = fx.engine.dimensions().get(0);
        var chunk = dimension.loadChunk(0, 0);

        var warehouseType = (OcEngineBuilding) fx.engine.registryOf(OcEngineApiBuilding.class)
                .get(OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        var building = placeWarehouse(fx, chunk, 3, 3);

        // First sight back-fills the standing building: placement is detail-class.
        fx.dirtyTracker.afterTick(fx.engine);

        var id = OcServerEngineService.apiId(building.getId());
        var added = (OcServerApiBuilding) fx.dirtyTracker.drainDirty().get("building:" + id);
        assertNotNull(added);
        assertEquals(OcServerTestContent.WAREHOUSE_BUILDING_KEY, added.getTypeName());
        assertEquals(3L, added.getX());
        assertEquals(3L, added.getY());
        assertEquals(2, added.getWidth());
        assertTrue(fx.dirtyTracker.drainDetailChangedEntityIds(256).contains(id),
                "the placement rides the entity-changed id channel");
        assertTrue(fx.dirtyTracker.drainMovementDeltas().isEmpty(),
                "buildings never stream movement deltas");

        // Damage changes the payload → detail-class id again.
        building.setHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(250L)));
        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainDirty().containsKey("building:" + id));
        assertTrue(fx.dirtyTracker.drainDetailChangedEntityIds(256).contains(id));

        // A tile swap on an empty cell replaces the TileInstance but affects no building → no traffic.
        chunk.setTile(5, 5, fx.tilePalette.getTileTable().get(1));
        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainDirty().isEmpty());
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty());
        assertTrue(fx.dirtyTracker.drainDetailChangedEntityIds(256).isEmpty());

        // A tile swap under the standing building unstands it → the removed list carries the id.
        chunk.setTile(3, 3, fx.tilePalette.getTileTable().get(0));
        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainRemovals().contains("building:" + id));
        assertTrue(fx.dirtyTracker.drainRemovedIds(256).contains(id),
                "the building removal rides the entity-changed removed list");
        assertTrue(fx.dirtyTracker.drainDirty().isEmpty());
    }

    @Test
    @DisplayName("#1 击杀：移除当 tick 的 removed 列表带该 ID，全量行不再含它，Mongo 文档被真正删除")
    void killReportsRemovedAndFullRowsAndDocumentFollow() {
        var fx = OcServerTestSupport.fixture();
        var survivor = fx.spawnPlayer(2, 2);
        var victim = fx.spawnPlayer(3, 3);
        long victimId = OcServerEngineService.apiId(victim.getId());
        long survivorId = OcServerEngineService.apiId(survivor.getId());
        var chunk = fx.engine.dimensions().get(0).loadChunk(0, 0);

        // The victim is known to clients and persisted before it dies.
        fx.engineService.tickOnce();
        fx.engineService.saveOnce();
        assertNotNull(fx.entityDao.entities.get(victimId), "the victim's document is on disk");
        assertTrue(idsOf(fx.engineService.entitiesOfChunk(0L, 2L, 2L)).contains(victimId),
                "the full-row answer lists the living victim");

        // The kill: the combat system's own removal primitive (list removal + chunk detach).
        chunk.getEntities().remove(victim);
        victim.setChunk(null);
        fx.engine.tick();
        fx.dirtyTracker.afterTick(fx.engine);

        var removed = fx.dirtyTracker.drainRemovedIds(256);
        assertTrue(removed.contains(victimId), "the removal rides the removed list on the very tick");
        assertFalse(removed.contains(survivorId), "a living body is never reported removed");
        assertTrue(fx.dirtyTracker.getRemovals().contains("entity:" + victimId));

        // The periodic full-row verification is a SET: the gone id is simply absent.
        assertFalse(idsOf(fx.engineService.entitiesOfChunk(0L, 2L, 2L)).contains(victimId),
                "the full-row answer no longer carries the victim");
        assertFalse(fx.engineService.chunkView(0L, 0L, 0L).getEntities().stream()
                .anyMatch(row -> row.getId() == victimId));
        assertTrue(idsOf(fx.engineService.entitiesOfChunk(0L, 2L, 2L)).contains(survivorId));

        // The document is really deleted (not left to resurrect on the next restart).
        fx.engineService.tickOnce();
        fx.engineService.saveOnce();
        assertFalse(fx.entityDao.entities.containsKey(victimId), "the document is deleted");
        assertTrue(fx.entityDao.entities.containsKey(survivorId));
        fx.engineService.saveOnce();
        assertFalse(fx.entityDao.entities.containsKey(victimId), "a later pass does not resurrect it");
    }

    @Test
    @DisplayName("#1 批量死亡：超过单帧上限的移除分帧全部带到，一个不丢")
    void massDeathsAreAllReportedAcrossCycles() {
        var fx = OcServerTestSupport.fixture();
        var chunk = fx.engine.dimensions().get(0).loadChunk(0, 0);
        var victims = new ArrayList<OcEngineEntityInstance>();
        for (var i = 0; i < 300; i++) {
            victims.add(fx.spawnPlayer(6, 6));
        }
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainRemovedIds(256);

        for (var victim : victims) {
            chunk.getEntities().remove(victim);
            victim.setChunk(null);
        }
        fx.dirtyTracker.afterTick(fx.engine);

        var reported = new HashSet<Long>();
        reported.addAll(fx.dirtyTracker.drainRemovedIds(256));
        reported.addAll(fx.dirtyTracker.drainRemovedIds(256));
        assertEquals(300, reported.size(), "every dead id is reported, the overflow on the next cycle");
        assertTrue(fx.dirtyTracker.drainRemovedIds(256).isEmpty(), "nothing is left over");
        assertEquals(300, fx.dirtyTracker.drainRemovals().size(), "every document is filed for deletion");
    }

    @Test
    @DisplayName("#1 跨区块移动不是移除：两种扫描顺序下都不进 removed 列表、不删文档")
    void chunkCrossingIsNeverARemovalInEitherScanOrder() {
        var fx = OcServerTestSupport.fixture();
        var dimension = fx.engine.dimensions().get(0);
        dimension.loadChunk(1, 0);
        // Scanned later -> earlier: the old chunk's diff runs after the new chunk's add.
        var westbound = fx.spawnPlayer(70, 2);
        // Scanned earlier -> later: the old chunk's diff runs before the new chunk's add.
        var eastbound = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.dirtyTracker.drainRemovedIds(256);

        westbound.setLocation(new OcEnginePreciseLocation(dimension, 2.5d, 2.5d));
        eastbound.setLocation(new OcEnginePreciseLocation(dimension, 65.5d, 2.5d));
        fx.dirtyTracker.afterTick(fx.engine);

        var removed = fx.dirtyTracker.drainRemovedIds(256);
        assertFalse(removed.contains(OcServerEngineService.apiId(westbound.getId())));
        assertFalse(removed.contains(OcServerEngineService.apiId(eastbound.getId())));
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty(),
                "a living mover's document is never filed for deletion");
        var dirty = fx.dirtyTracker.drainDirty();
        assertTrue(dirty.containsKey("entity:" + OcServerEngineService.apiId(westbound.getId())));
        assertTrue(dirty.containsKey("entity:" + OcServerEngineService.apiId(eastbound.getId())));
    }

    @Test
    @DisplayName("#1 全量行是 tick 线程的整次扫描：扫描后的世界写入不渗入该 tick 的答案")
    void fullRowsAreTheLastWholeScan() {
        var fx = OcServerTestSupport.fixture();
        var dimension = fx.engine.dimensions().get(0);
        var player = fx.spawnPlayer(2, 2);
        long id = OcServerEngineService.apiId(player.getId());
        fx.dirtyTracker.afterTick(fx.engine);

        // A world write after the scan (no tick between) must not leak into the answer of the
        // scan's tick: the set is the whole scan, never a partially updated live walk.
        dimension.loadChunk(0, 0).getEntities().remove(player);
        assertTrue(idsOf(fx.engineService.entitiesOfChunk(0L, 2L, 2L)).contains(id));
        // A chunk no scan covers (it loaded after) answers live.
        dimension.loadChunk(5, 0);
        assertTrue(fx.engineService.entitiesOfChunk(0L, 5L * 64 + 2, 2L).isEmpty());
    }

    private Set<Long> idsOf(List<? extends OcInstanceView> rows) {
        var ids = new HashSet<Long>();
        for (var row : rows) {
            ids.add(((OcServerApiEntity) row).getId());
        }
        return ids;
    }

    @Test
    @DisplayName("周期校验行含建筑：同一数组里实体行在前、建筑行在后，建筑带 team；建筑被拆后离开集合")
    void verificationRowsCarryBuildingsAndTheirTeam() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        var chunk = fx.engine.dimensions().get(0).loadChunk(0, 0);
        var warehouse = placeWarehouse(fx, chunk, 6, 6);
        long playerId = OcServerEngineService.apiId(player.getId());
        long buildingId = OcServerEngineService.apiId(warehouse.getId());

        fx.dirtyTracker.afterTick(fx.engine);

        var rows = fx.engineService.entitiesOfChunk(0L, 2L, 2L);
        assertEquals(2, rows.size(), "the set holds the unit and the building");
        assertEquals(playerId, ((OcServerApiEntity) rows.get(0)).getId());
        var buildingRow = (OcServerApiBuilding) rows.get(1);
        assertEquals(buildingId, buildingRow.getId());
        assertEquals(6L, buildingRow.getX());
        assertEquals(2, buildingRow.getWidth());
        assertFalse(buildingRow.isBuilding());
        assertNotNull(buildingRow.getTeam(), "the building row carries its team");

        chunk.removeBuilding(warehouse);
        fx.dirtyTracker.afterTick(fx.engine);
        assertTrue(idsOf(fx.engineService.entitiesOfChunk(0L, 2L, 2L)).contains(playerId));
        assertFalse(idsOf(fx.engineService.entitiesOfChunk(0L, 2L, 2L)).contains(buildingId),
                "a demolished building leaves the periodic set");
        assertTrue(fx.dirtyTracker.drainRemovedIds(256).contains(buildingId));
    }

    // Instantiates the warehouse type and stands it on the chunk's anchor tile, engine thread style.
    private OcEngineBuildingInstance placeWarehouse(OcServerTestSupport.Fixture fx,
            OcEngineChunk chunk, long tileX, long tileY) {
        var type = (OcEngineBuilding) fx.engine.registryOf(OcEngineApiBuilding.class)
                .get(OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        var building = OcEngineInstances.instantiate(fx.engine, type);
        building.setLocation(new OcEngineLocation(chunk.getDimension(), tileX, tileY));
        chunk.placeBuilding(building);
        return building;
    }

}
