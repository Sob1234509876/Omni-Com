package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortal;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The placed portal exposure: a gate that went through the engine's spawn entry is resolvable
// through the PORTAL command's componentId slot, answers in the chunk view of its anchor chunk,
// and pushes portal-update frames on placement and destination changes. One behaviour group per
// @Test.
class OcServerPortalExposureTest {

    // The pinned open origin ground of the surface dimension is all land; (8, 8) is a safe
    // standable 2x2 anchor for the rig.
    private static final long GATE_X = 8L;
    private static final long GATE_Y = 8L;

    @Test
    @DisplayName("PORTAL 命令：placed gate 的组件 id 经 resolveComponent 命中并保持 PortalTask 路径")
    void placedGateIsResolvableThroughThePortalCommand() {
        var fx = OcServerTestSupport.fixture();
        var gate = placeGate(fx, false);
        var traveller = fx.spawnPlayer(12, 12);

        var command = fx.command(OcServerApiCommandType.PORTAL);
        command.setEntityId(OcServerEngineService.apiId(traveller.getId()));
        command.setComponentId(OcServerEngineService.apiId(gate.getId()));

        var task = assertInstanceOf(OcEnginePortalTask.class, fx.engineService.submitCommand(command));
        assertSame(traveller, task.getEntityInstance());
        assertSame(gate, task.getPortalInstance());
    }

    @Test
    @DisplayName("区块视图：gate 出现在锚点区块的 portals 列表，字段携带目的地")
    void chunkViewCarriesThePlacedGate() {
        var fx = OcServerTestSupport.fixture();
        var gate = placeGate(fx, true);

        long chunkX = Math.floorDiv(GATE_X, OcEngineApiChunk.DEFAULT_WIDTH);
        long chunkY = Math.floorDiv(GATE_Y, OcEngineApiChunk.DEFAULT_WIDTH);
        var view = fx.engineService.chunkView(0, chunkX, chunkY);
        assertEquals(1, view.getPortals().size());
        OcServerApiPortal payload = view.getPortals().get(0);
        assertEquals(OcServerEngineService.apiId(gate.getId()), payload.getId());
        assertEquals(GATE_X, payload.getX());
        assertEquals(GATE_Y, payload.getY());
        assertEquals(0L, payload.getDestinationDimensionId());
        assertEquals(3L, payload.getDestinationX());
        assertEquals(4L, payload.getDestinationY());
    }

    @Test
    @DisplayName("portal-update 帧：放置与改目的地各推一帧，字段名与 DTO 契约一致")
    void placementAndDestinationChangesPushPortalFrames() {
        var fx = OcServerTestSupport.fixture();
        placeGate(fx, false);
        fx.dirtyTracker.afterTick(fx.engine);
        var addFrames = portalUpdateFrames(fx);
        assertEquals(1, addFrames.size(), "the placement pushes one add frame");
        assertEquals("add", addFrames.get(0).get("kind"));
        assertNull(addFrames.get(0).get(OcServerApiPortal.DESTINATION_DIMENSION_ID_FIELD),
                "the unlinked gate carries null destination slots");

        // Link the gate afterwards: the next scan emits the set frame with the destination.
        var gate = fx.engine.dimensions().get(0).getPortals().get(0);
        gate.setDestination(new OcEngineLocation(fx.engine.dimensions().get(0), 3L, 4L));
        fx.dirtyTracker.afterTick(fx.engine);
        var setFrames = portalUpdateFrames(fx);
        assertEquals(1, setFrames.size());
        assertEquals("set", setFrames.get(0).get("kind"));
        assertEquals(0L, setFrames.get(0).get(OcServerApiPortal.DESTINATION_DIMENSION_ID_FIELD));
        assertEquals(3L, setFrames.get(0).get(OcServerApiPortal.DESTINATION_X_FIELD));
    }

    // Stands one test gate through the engine's own spawn entry (the site rule validates the
    // pinned origin ground), optionally with a destination already linked.
    private OcEnginePortalInstance placeGate(OcServerTestSupport.Fixture fx, boolean linked) {
        var gateType = new OcEnginePortal("oc.servertest.portal.gate", "the rig gate", 0L);
        var gate = OcEngineInstances.spawnPortal(fx.engine, fx.engine.dimensions().get(0),
                gateType, GATE_X, GATE_Y);
        if (linked) {
            gate.setDestination(new OcEngineLocation(fx.engine.dimensions().get(0), 3L, 4L));
        }
        return gate;
    }

    // The portal-update frames of one scan, drained once so later scans start clean.
    private static List<Map<String, Object>> portalUpdateFrames(
            OcServerTestSupport.Fixture fx) {
        return fx.tickCollector.drainBroadcastFrames().stream()
                .filter(frame -> "portal-update".equals(frame.get("event")))
                .map(frame -> (Map<String, Object>) frame)
                .toList();
    }

    private static <T> T assertInstanceOf(Class<T> expected, Object actual) {
        assertTrue(expected.isInstance(actual), "unexpected payload type " + actual.getClass());
        return expected.cast(actual);
    }
}
