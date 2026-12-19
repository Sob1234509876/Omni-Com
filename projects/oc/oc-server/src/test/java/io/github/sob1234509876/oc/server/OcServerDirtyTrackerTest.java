package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The dirty tracker: first sight back-fills the chunk and emits its frame, entity deltas surface
// as add/remove markers per tick, bullets are filtered out, and removals are keyed for deletion.
class OcServerDirtyTrackerTest {

    @Test
    @DisplayName("详情字段变更与仅位置变更分流：前者进 entity-changed id 集，后者不进")
    void detailChangesAndPositionChangesSplitIntoDifferentChannels() {
        var fx = OcServerTestSupport.fixture();
        var mover = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDetailChangedEntityIds(256);
        fx.tickCollector.drainEntityChanges(128);

        // Position-only change: streams on the entity-update rows, never on the id channel.
        mover.setLocation(new OcEnginePreciseLocation(fx.engine.dimensions().get(0), 5.5d, 2.5d));
        fx.dirtyTracker.afterTick(fx.engine);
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
    @DisplayName("首次扫描回填现有实体并发出 chunk 帧，新实体在下一 tick 进入脏表")
    void subscriptionBackfillsAndTracks() {
        var fx = OcServerTestSupport.fixture();
        var first = fx.spawnPlayer(2, 2);

        fx.dirtyTracker.afterTick(fx.engine);

        var dirty = fx.dirtyTracker.drainDirty();
        var payload = (OcServerApiEntity) dirty.get("entity:" + OcServerEngineService.apiId(first.getId()));
        assertNotNull(payload);
        assertEquals(OcServerTestContent.PLAYER_ENTITY_KEY, payload.getTypeName());
        assertEquals(2.5, payload.getX());
        // The quantity fields travel as decimal strings (the exact spelling, no scientific
        // shorthand) — the player spawns with 100 health and 0 shield.
        assertEquals("100", payload.getHealth());
        assertEquals("0", payload.getShield());

        var chunkFrame = fx.tickCollector.drainBroadcastFrames();
        assertEquals(1, chunkFrame.size());
        assertEquals("chunk", chunkFrame.get(0).get("event"));

        var changes = fx.tickCollector.drainEntityChanges(128);
        assertTrue(changes.stream().anyMatch(line -> "add".equals(line.get("kind"))
                && line.get("id").equals(OcServerEngineService.apiId(first.getId()))));

        var second = fx.spawnPlayer(3, 3);
        fx.dirtyTracker.afterTick(fx.engine);

        var added = (OcServerApiEntity) fx.dirtyTracker.drainDirty()
                .get("entity:" + OcServerEngineService.apiId(second.getId()));
        assertNotNull(added);
    }

    @Test
    @DisplayName("子弹增删不进脏表也不进推送行")
    void bulletsFilteredOut() {
        var fx = OcServerTestSupport.fixture();
        fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.tickCollector.drainEntityChanges(128);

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

        var changes = fx.tickCollector.drainEntityChanges(128);
        assertTrue(changes.stream().noneMatch(line -> "shell".equals(line.get("typeName"))));
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty());
    }

    @Test
    @DisplayName("实体移除标记为待删除并发出 remove 变更行")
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

        var changes = fx.tickCollector.drainEntityChanges(128);
        assertTrue(changes.stream().anyMatch(line -> "remove".equals(line.get("kind"))
                && line.get("id").equals(OcServerEngineService.apiId(player.getId()))));
    }

    @Test
    @DisplayName("同一 tick 内的区块间移动合并为一条新增行：无 remove（不触发客户端失去选中），待删除集同步清账")
    void chunkCrossingMergesIntoOneAddLine() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.tickCollector.drainEntityChanges(128);

        // The movement-shaped crossing: one location write pulls the instance out of chunk (0,0)
        // and into chunk (1,0), so the old chunk's diff says remove while the new chunk's says add.
        player.setLocation(new OcEnginePreciseLocation(fx.engine.dimensions().get(0), 65.5d, 2.5d));
        fx.dirtyTracker.afterTick(fx.engine);

        var id = OcServerEngineService.apiId(player.getId());
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty(),
                "the mover is alive at its new address: no pending deletion");
        assertTrue(fx.dirtyTracker.drainDirty().containsKey("entity:" + id));

        var lines = fx.tickCollector.drainEntityChanges(128).stream()
                .filter(line -> line.get("id").equals(id))
                .toList();
        assertEquals(1, lines.size(),
                "the client sees exactly one line for the mover — a remove would deselect it");
        assertEquals("add", lines.get(0).get("kind"));
        assertEquals(65.5d, lines.get(0).get("x"),
                "the merged line carries the arrival position");
    }

    @Test
    @DisplayName("同区块内移动产生 set 帧：行走单位以 tick 率推送位置流")
    void walkingEntityStreamsPositionSets() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.tickCollector.drainEntityChanges(128);

        // Stationary entity: equal payloads → no line at all.
        fx.dirtyTracker.afterTick(fx.engine);
        assertTrue(fx.tickCollector.drainEntityChanges(128).isEmpty());

        // Same-chunk movement: the payload value diff catches the position write → one set.
        player.setLocation(new OcEnginePreciseLocation(fx.engine.dimensions().get(0), 5.5d, 2.5d));
        fx.dirtyTracker.afterTick(fx.engine);

        var id = OcServerEngineService.apiId(player.getId());
        var lines = fx.tickCollector.drainEntityChanges(128).stream()
                .filter(line -> line.get("id").equals(id))
                .toList();
        assertEquals(1, lines.size());
        assertEquals("set", lines.get(0).get("kind"));
        assertEquals(5.5d, lines.get(0).get("x"));
        assertTrue(fx.dirtyTracker.drainDirty().containsKey("entity:" + id));
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty());
    }

    @Test
    @DisplayName("建筑 tile 扫描 diff：落成 add、受损 set、离格 remove；空格 tile 替换不发帧")
    void buildingScanDiffTracksTileStanding() {
        var fx = OcServerTestSupport.fixture();
        var dimension = fx.engine.dimensions().get(0);
        var chunk = dimension.loadChunk(0, 0);

        var warehouseType = (OcEngineBuilding) fx.engine.registryOf(OcEngineApiBuilding.class)
                .get(OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        var building = placeWarehouse(fx, chunk, 3, 3);

        // First sight back-fills the standing building as an add with the anchor payload.
        fx.dirtyTracker.afterTick(fx.engine);

        var id = OcServerEngineService.apiId(building.getId());
        var added = (OcServerApiBuilding) fx.dirtyTracker.drainDirty().get("building:" + id);
        assertNotNull(added);
        assertEquals(OcServerTestContent.WAREHOUSE_BUILDING_KEY, added.getTypeName());
        assertEquals(3L, added.getX());
        assertEquals(3L, added.getY());
        assertEquals(2, added.getWidth());
        assertTrue(fx.tickCollector.drainEntityChanges(128).stream()
                .anyMatch(line -> "add".equals(line.get("kind")) && line.get("id").equals(id)));

        // Damage changes the payload → the next scan emits a set (no Occ list involved).
        building.setHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(250L)));
        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainDirty().containsKey("building:" + id));
        assertTrue(fx.tickCollector.drainEntityChanges(128).stream()
                .anyMatch(line -> "set".equals(line.get("kind")) && line.get("id").equals(id)));

        // A tile swap on an empty cell replaces the TileInstance but affects no building → no frames.
        chunk.setTile(5, 5, fx.tilePalette.getTileTable().get(1));
        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainDirty().isEmpty());
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty());
        assertTrue(fx.tickCollector.drainEntityChanges(128).isEmpty());

        // A tile swap under the standing building unstands it → the scan sees the remove.
        chunk.setTile(3, 3, fx.tilePalette.getTileTable().get(0));
        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainRemovals().contains("building:" + id));
        assertTrue(fx.dirtyTracker.drainDirty().isEmpty());
        assertTrue(fx.tickCollector.drainEntityChanges(128).stream()
                .anyMatch(line -> "remove".equals(line.get("kind")) && line.get("id").equals(id)));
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
