package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortal;
import io.github.sob1234509876.oc.server.service.OcServerTickCollectorService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The broadcast-frame collector: chunk loads, portal placements and instruction lifecycle
// frames queue up and drain in order. (Position/facing and detail changes alike travel as
// entity-changed ids, assembled in OcServerEngineService.pushFrames from the dirty tracker's
// per-tick diff — the former per-tick change lines retired with the entity-update frame.)
class OcServerTickCollectorTest {

    @Test
    @DisplayName("广播帧（chunk/指令生命周期）按序 draining")
    void broadcastFramesDrainInOrder() {
        var collector = new OcServerTickCollectorService();

        collector.chunkLoaded(0, 0, 0);
        collector.instructionChanged("flow", "registered");

        var frames = collector.drainBroadcastFrames();
        assertEquals(2, frames.size());
        assertEquals("chunk", frames.get(0).get("event"));
        assertEquals(0L, frames.get(0).get("dimensionId"));
        assertEquals(0L, frames.get(0).get("x"));
        assertEquals("instruction-update", frames.get(1).get("event"));
        assertEquals("registered", frames.get(1).get("state"));
        assertTrue(frames.get(1).containsKey("name"));

        assertTrue(collector.drainBroadcastFrames().isEmpty());
    }

    @Test
    @DisplayName("portal 更新帧：落点与目的地槽位按 OcServerApiPortal 字段名下发")
    void portalUpdatesTravelTheirOwnEvent() {
        var collector = new OcServerTickCollectorService();

        collector.portalChange(1, 33, "oc.testplugin.portal.gate", "add", 10, 11, 0L, 4L, 5L,
                "15", "20");
        collector.portalChange(0, 34, "oc.testplugin.portal.gate", "add", 4, 5, null, null, null,
                "20", "20");

        var frames = collector.drainBroadcastFrames();
        assertEquals(2, frames.size());
        assertEquals("portal-update", frames.get(0).get("event"));
        assertEquals(33L, frames.get(0).get(OcServerApiPortal.ID_FIELD));
        assertEquals(1L, frames.get(0).get(OcServerApiPortal.DIMENSION_ID_FIELD));
        assertEquals(10L, frames.get(0).get(OcServerApiPortal.X_FIELD));
        assertEquals(0L, frames.get(0).get(OcServerApiPortal.DESTINATION_DIMENSION_ID_FIELD));
        assertEquals(4L, frames.get(0).get(OcServerApiPortal.DESTINATION_X_FIELD));
        assertEquals("15", frames.get(0).get(OcServerApiPortal.FLOW_FIELD));
        assertEquals("20", frames.get(0).get(OcServerApiPortal.MAX_FLOW_FIELD));
        assertNull(frames.get(1).get(OcServerApiPortal.DESTINATION_DIMENSION_ID_FIELD));
        assertEquals("20", frames.get(1).get(OcServerApiPortal.FLOW_FIELD));
    }

}
