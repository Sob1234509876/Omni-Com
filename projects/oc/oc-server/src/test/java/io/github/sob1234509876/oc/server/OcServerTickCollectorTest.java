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

}
