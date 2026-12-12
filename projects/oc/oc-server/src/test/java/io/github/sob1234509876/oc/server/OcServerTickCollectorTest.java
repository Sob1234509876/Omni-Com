package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.service.OcServerTickCollectorService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The tick collector: change lines queue up, the drain respects the batch limit, and broadcast
// frames (chunk loads, instruction lifecycle) drain in order.
class OcServerTickCollectorTest {

    @Test
    @DisplayName("批量截断：超过上限的变更行留到下一 tick")
    void drainRespectsBatchLimit() {
        var collector = new OcServerTickCollectorService();

        for (int i = 0; i < 3; i++) {
            collector.entityChange(0, i, "player", "add", i, i, 0, 0.3d, "100", "0");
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
    @DisplayName("广播帧（chunk 与指令）按序 draining，实体行互不混入")
    void broadcastFramesDrainInOrder() {
        var collector = new OcServerTickCollectorService();

        collector.entityChange(0, 1, "player", "add", 1, 1, 0, 0.3d, "100", "0");
        collector.chunkLoaded(0, 0, 0);
        collector.instructionChanged("flow", "registered");
        collector.buildingChange(0, 9, "warehouse", "set", 3, 3, 2, 2, "500", "0");

        assertEquals(2, collector.drainBroadcastFrames().size());
        assertEquals(2, collector.drainEntityChanges(128).size());

        assertTrue(collector.drainEntityChanges(128).isEmpty());
    }

    @Test
    @DisplayName("建筑行携带占地尺寸")
    void buildingLinesCarryFootprint() {
        var collector = new OcServerTickCollectorService();

        collector.buildingChange(0, 9, "warehouse", "add", 3, 3, 2, 2, "500", "0");
        collector.chunkLoaded(0, 1, 1);
        collector.instructionChanged("flow", "cancelled");

        var frames = collector.drainBroadcastFrames();
        assertEquals("chunk", frames.get(0).get("event"));
        assertEquals(0L, frames.get(0).get("dimensionId"));
        assertEquals("instruction-update", frames.get(1).get("event"));
        assertEquals("cancelled", frames.get(1).get("state"));
        assertTrue(frames.get(1).containsKey("name"));

        var lines = collector.drainEntityChanges(128);
        assertEquals(1, lines.size());
        assertEquals(2, lines.get(0).get("width"));
        assertEquals(2, lines.get(0).get("height"));
    }

    @Test
    @DisplayName("同 id 末态合并：先 remove 后 add（跨区块移动）只出一条 add，先 set 后 remove 只出一条 remove")
    void sameIdMergesToItsFinalState() {
        var collector = new OcServerTickCollectorService();

        // The cross chunk mover: the old chunk's diff reports remove, the new chunk's add, one
        // cycle — the client must see one line at the arrival position, never the remove.
        collector.entityChange(0, 7, "player", "remove", 2.5, 2.5, 0, 0.3d, "100", "0");
        collector.entityChange(0, 7, "player", "add", 65.5, 2.5, 0, 0.3d, "100", "0");
        // The died-this-tick body: set then remove collapses to the remove.
        collector.entityChange(0, 8, "player", "set", 4.5, 4.5, 0, 0.3d, "50", "0");
        collector.entityChange(0, 8, "player", "remove", 4.5, 4.5, 0, 0.3d, "0", "0");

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

        collector.entityChange(0, 1, "player", "add", 1, 1, 0, 0.3d, "100", "0");
        collector.entityChange(0, 1, "player", "set", 2, 1, 0, 0.3d, "100", "0");
        collector.entityChange(0, 2, "player", "add", 3, 1, 0, 0.3d, "100", "0");

        var first = collector.drainEntityChanges(1);
        assertEquals(1, first.size());
        assertEquals(1L, first.get(0).get("id"));
        assertEquals("set", first.get(0).get("kind"), "id 1 drains once, final state");
        assertEquals(2d, first.get(0).get("x"));

        var second = collector.drainEntityChanges(128);
        assertEquals(1, second.size());
        assertEquals(2L, second.get(0).get("id"));
    }

}
