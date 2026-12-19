package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortal;
import io.github.sob1234509876.oc.server.service.OcServerTickCollectorService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The tick collector: change lines queue up, the drain respects the batch limit, broadcast
// frames (chunk loads, portal placements, instruction lifecycle) drain in order, and the entity
// line carries the component summary slots the selection panel reads.
class OcServerTickCollectorTest {

    // A minimal payload for the line recorder; details stay null (no components).
    private static OcServerApiEntity payload(long id, double x, String health) {
        var payload = new OcServerApiEntity();
        payload.setId(id);
        payload.setTypeName("player");
        payload.setDimensionId(0);
        payload.setX(x);
        payload.setY(1);
        payload.setRotation(0);
        payload.setRadius(0.3d);
        payload.setHealth(health);
        payload.setShield("0");
        return payload;
    }

    // A minimal building payload for the line recorder (2x2 footprint at tile (3, 3)).
    private static OcServerApiBuilding buildingPayload(long id) {
        var payload = new OcServerApiBuilding();
        payload.setId(id);
        payload.setTypeName("warehouse");
        payload.setDimensionId(0);
        payload.setX(3);
        payload.setY(3);
        payload.setWidth(2);
        payload.setHeight(2);
        payload.setHealth("500");
        payload.setShield("0");
        return payload;
    }

    @Test
    @DisplayName("批量截断：超过上限的变更行留到下一 tick")
    void drainRespectsBatchLimit() {
        var collector = new OcServerTickCollectorService();

        for (int i = 0; i < 3; i++) {
            collector.entityChange("add", payload(i, i, "100"));
        }

        var first = collector.drainEntityChanges(2);
        assertEquals(2, first.size());
        assertEquals(0L, first.get(0).get("id"));

        var second = collector.drainEntityChanges(128);
        assertEquals(1, second.size());
        assertEquals(2L, second.get(0).get("id"));
        assertEquals("player", second.get(0).get("typeName"));
    }

    @Test
    @DisplayName("广播帧（chunk/portal/指令）按序 draining，实体行互不混入")
    void broadcastFramesDrainInOrder() {
        var collector = new OcServerTickCollectorService();

        collector.entityChange("add", payload(1, 1, "100"));
        collector.chunkLoaded(0, 0, 0);
        collector.instructionChanged("flow", "registered");
        collector.buildingChange("set", buildingPayload(9));

        assertEquals(2, collector.drainBroadcastFrames().size());
        assertEquals(2, collector.drainEntityChanges(128).size());

        assertTrue(collector.drainEntityChanges(128).isEmpty());
    }

    @Test
    @DisplayName("建筑行携带占地尺寸与组件摘要槽位；无组件时槽位为 null")
    void buildingLinesCarryFootprintAndTheSummarySlots() {
        var collector = new OcServerTickCollectorService();

        var bare = buildingPayload(9);
        collector.buildingChange("add", bare);
        var withComponents = buildingPayload(10);
        var factory = new OcServerApiEntity.Factory();
        factory.setId(91);
        factory.setBatchSize("1");
        factory.setSpeedMultiplier("1");
        withComponents.setFactory(factory);
        var inventory = new OcServerApiEntity.Inventory();
        inventory.setId(92);
        inventory.setItems(java.util.List.of());
        inventory.setTruncated(false);
        withComponents.setInventories(java.util.List.of(inventory));
        collector.buildingChange("add", withComponents);
        collector.chunkLoaded(0, 1, 1);
        collector.instructionChanged("flow", "cancelled");

        var frames = collector.drainBroadcastFrames();
        assertEquals("chunk", frames.get(0).get("event"));
        assertEquals(0L, frames.get(0).get("dimensionId"));
        assertEquals("instruction-update", frames.get(1).get("event"));
        assertEquals("cancelled", frames.get(1).get("state"));
        assertTrue(frames.get(1).containsKey("name"));

        var lines = collector.drainEntityChanges(128);
        assertEquals(2, lines.size());
        assertEquals(2, lines.get(0).get("width"));
        assertEquals(2, lines.get(0).get("height"));
        assertNull(lines.get(0).get("factory"), "a bare warehouse mounts no factory");
        assertNull(lines.get(0).get("inventories"));
        assertSameFactory(factory, lines.get(1).get("factory"));
        assertEquals(java.util.List.of(inventory), lines.get(1).get("inventories"));
    }

    @Test
    @DisplayName("同 id 末态合并：先 remove 后 add（跨区块移动）只出一条 add，先 set 后 remove 只出一条 remove")
    void sameIdMergesToItsFinalState() {
        var collector = new OcServerTickCollectorService();

        // The cross chunk mover: the old chunk's diff reports remove, the new chunk's add, one
        // cycle — the client must see one line at the arrival position, never the remove.
        collector.entityChange("remove", payload(7, 2.5, "100"));
        collector.entityChange("add", payload(7, 65.5, "100"));
        // The died-this-tick body: set then remove collapses to the remove.
        collector.entityChange("set", payload(8, 4.5, "50"));
        collector.entityChange("remove", payload(8, 4.5, "0"));

        var changes = collector.drainEntityChanges(128);
        assertEquals(2, changes.size(), "one line per id, final state wins");
        assertEquals(7L, changes.get(0).get("id"));
        assertEquals("add", changes.get(0).get("kind"));
        assertEquals(65.5, changes.get(0).get("x"));
        assertEquals(8L, changes.get(1).get("id"));
        assertEquals("remove", changes.get(1).get("kind"));
        assertTrue(collector.drainEntityChanges(128).isEmpty());
    }

    @Test
    @DisplayName("批量截断按合并后的条目计：同一 id 的合并条目不会被拆到两帧")
    void batchLimitCountsMergedEntriesNotRawLines() {
        var collector = new OcServerTickCollectorService();

        collector.entityChange("add", payload(1, 1, "100"));
        collector.entityChange("set", payload(1, 2, "100"));
        collector.entityChange("add", payload(2, 3, "100"));

        var first = collector.drainEntityChanges(1);
        assertEquals(1, first.size());
        assertEquals(1L, first.get(0).get("id"));
        assertEquals("set", first.get(0).get("kind"), "id 1 drains once, final state");
        assertEquals(2d, first.get(0).get("x"));

        var second = collector.drainEntityChanges(128);
        assertEquals(1, second.size());
        assertEquals(2L, second.get(0).get("id"));
    }

    @Test
    @DisplayName("实体行为瘦身行：只带运动/标量槽位，详情四槽位不随行（entity-changed 通道负责）")
    void entityLinesAreSlimMovementRows() {
        var collector = new OcServerTickCollectorService();

        var withComponents = payload(5, 2, "100");
        var factory = new OcServerApiEntity.Factory();
        factory.setId(91);
        factory.setBatchSize("1");
        factory.setSpeedMultiplier("1");
        withComponents.setFactory(factory);
        var inventory = new OcServerApiEntity.Inventory();
        inventory.setId(92);
        inventory.setItems(java.util.List.of());
        inventory.setTruncated(false);
        withComponents.setInventories(java.util.List.of(inventory));
        collector.entityChange("add", withComponents);
        collector.entityChange("add", payload(6, 3, "100"));

        var lines = collector.drainEntityChanges(128);
        assertEquals(2, lines.size());
        assertFalse(lines.get(0).containsKey("factory"));
        assertFalse(lines.get(0).containsKey("inventories"));
        assertFalse(lines.get(0).containsKey("carrier"));
        assertFalse(lines.get(0).containsKey("builder"));
        assertEquals("100", lines.get(0).get("health"));
        assertEquals(2.0, lines.get(0).get("x"));
        assertFalse(lines.get(1).containsKey("factory"));
        assertFalse(lines.get(1).containsKey("inventories"));
    }

    @Test
    @DisplayName("portal 更新帧：落点与目的地槽位按 OcServerApiPortal 字段名下发")
    void portalUpdatesTravelTheirOwnEvent() {
        var collector = new OcServerTickCollectorService();

        collector.portalChange(1, 33, "oc.testplugin.portal.gate", "add", 10, 11, 0L, 4L, 5L);
        collector.portalChange(0, 34, "oc.testplugin.portal.gate", "add", 4, 5, null, null, null);

        var frames = collector.drainBroadcastFrames();
        assertEquals(2, frames.size());
        assertEquals("portal-update", frames.get(0).get("event"));
        assertEquals(33L, frames.get(0).get(OcServerApiPortal.ID_FIELD));
        assertEquals(1L, frames.get(0).get(OcServerApiPortal.DIMENSION_ID_FIELD));
        assertEquals(10L, frames.get(0).get(OcServerApiPortal.X_FIELD));
        assertEquals(0L, frames.get(0).get(OcServerApiPortal.DESTINATION_DIMENSION_ID_FIELD));
        assertEquals(4L, frames.get(0).get(OcServerApiPortal.DESTINATION_X_FIELD));
        assertNull(frames.get(1).get(OcServerApiPortal.DESTINATION_DIMENSION_ID_FIELD));
    }

    private static void assertSameFactory(OcServerApiEntity.Factory factory, Object slot) {
        assertTrue(slot instanceof OcServerApiEntity.Factory, "the factory slot rides the line");
        assertEquals(factory.getId(), ((OcServerApiEntity.Factory) slot).getId());
    }

}
