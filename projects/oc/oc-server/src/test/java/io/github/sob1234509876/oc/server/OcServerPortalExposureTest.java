package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortal;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

    @Test
    @DisplayName("传送门流量 DTO：区块视图与 portal-update 帧带 flow/maxFlow（十进制字符串）")
    void portalPayloadsCarryTheFlowBudget() {
        var fx = OcServerTestSupport.fixture();
        var gate = placeGate(fx, false);
        budget(gate, 100);
        gate.setFlow(OcEngineAmounts.natural(40L));

        long chunkX = Math.floorDiv(GATE_X, OcEngineApiChunk.DEFAULT_WIDTH);
        long chunkY = Math.floorDiv(GATE_Y, OcEngineApiChunk.DEFAULT_WIDTH);
        OcServerApiPortal payload = fx.engineService.chunkView(0, chunkX, chunkY).getPortals().get(0);
        assertEquals("40", payload.getFlow());
        assertEquals("100", payload.getMaxFlow());

        fx.dirtyTracker.afterTick(fx.engine);
        var add = portalUpdateFrames(fx);
        assertEquals(1, add.size());
        assertEquals("40", add.get(0).get(OcServerApiPortal.FLOW_FIELD));
        assertEquals("100", add.get(0).get(OcServerApiPortal.MAX_FLOW_FIELD));
    }

    @Test
    @DisplayName("流量跨档才报：档内回充不报，跨档报一次 set，回满报一次后保持静默")
    void flowFramesFollowTheWireStep() {
        var fx = OcServerTestSupport.fixture();
        var gate = placeGate(fx, false);
        budget(gate, 100);
        gate.setFlow(OcEngineAmounts.natural(40L));
        fx.dirtyTracker.afterTick(fx.engine);
        assertEquals(1, portalUpdateFrames(fx).size(), "the placement pushes the add frame");

        // Within the 5-unit step: the payload is unchanged, no frame.
        gate.setFlow(OcEngineAmounts.natural(44L));
        fx.dirtyTracker.afterTick(fx.engine);
        assertTrue(portalUpdateFrames(fx).isEmpty(), "a refill inside the step reports nothing");

        // The step crossing: one set frame carrying the new step value.
        gate.setFlow(OcEngineAmounts.natural(45L));
        fx.dirtyTracker.afterTick(fx.engine);
        var crossed = portalUpdateFrames(fx);
        assertEquals(1, crossed.size(), "the step crossing reports once");
        assertEquals("set", crossed.get(0).get("kind"));
        assertEquals("45", crossed.get(0).get(OcServerApiPortal.FLOW_FIELD));

        // Full: the last crossing reports the exact maximum once, then the gate stays quiet.
        gate.setFlow(OcEngineAmounts.natural(100L));
        fx.dirtyTracker.afterTick(fx.engine);
        var full = portalUpdateFrames(fx);
        assertEquals(1, full.size());
        assertEquals("100", full.get(0).get(OcServerApiPortal.FLOW_FIELD));
        for (int scan = 0; scan < 5; scan++)
            fx.dirtyTracker.afterTick(fx.engine);
        assertTrue(portalUpdateFrames(fx).isEmpty(), "a full gate reports nothing");
    }

    @Test
    @DisplayName("流量自愈：每 20 次扫描把已知的门整体重发一次 set（丢帧不会让条永久停错），其余周期不重发")
    void placedPortalsAreResentPeriodically() {
        var fx = OcServerTestSupport.fixture();
        var gate = placeGate(fx, false);
        budget(gate, 100);
        gate.setFlow(OcEngineAmounts.natural(40L));
        fx.dirtyTracker.afterTick(fx.engine);
        portalUpdateFrames(fx);

        // Scans 2..19 resend nothing; scan 20 resends the unchanged gate as a set.
        for (int scan = 2; scan <= 20; scan++) {
            fx.dirtyTracker.afterTick(fx.engine);
            var frames = portalUpdateFrames(fx);
            if (scan < 20) {
                assertTrue(frames.isEmpty(), "scan " + scan + " is not a resync");
            } else {
                assertEquals(1, frames.size(), "the 20th scan resends the gate");
                assertEquals("set", frames.get(0).get("kind"));
                assertEquals("40", frames.get(0).get(OcServerApiPortal.FLOW_FIELD));
            }
        }

        for (int scan = 21; scan < 40; scan++) {
            fx.dirtyTracker.afterTick(fx.engine);
            assertTrue(portalUpdateFrames(fx).isEmpty(), "scan " + scan + " is not a resync");
        }
        fx.dirtyTracker.afterTick(fx.engine);
        assertEquals(1, portalUpdateFrames(fx).size(), "the 40th scan resends again");
    }

    @Test
    @DisplayName("宿主行：实体挂载的传送门组件随行带 flow/maxFlow；档内回充不变行不报 id，跨档报一次")
    void hostRowsCarryTheirPortalFlow() {
        var fx = OcServerTestSupport.fixture();
        var host = fx.spawnPlayer(2, 2);
        var plain = fx.spawnPlayer(4, 4);
        var type = new OcEnginePortal("oc.servertest.portal.mounted", "the rig gate", 0L);
        type.setMaxFlow(OcEngineAmounts.natural(100L));
        var mounted = OcEngineInstances.instantiate(fx.engine, type);
        host.getPortals().add(mounted);
        ((OcEnginePortalInstance) mounted).setFlow(OcEngineAmounts.natural(40L));

        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDetailChangedEntityIds(256);
        fx.dirtyTracker.drainDirty();

        long hostId = OcServerEngineService.apiId(host.getId());
        var row = (OcServerApiEntity) fx.engineService.entityViewById(hostId);
        assertNotNull(row.getPortals());
        assertEquals(1, row.getPortals().size(), "one entry per mounted portal");
        assertEquals(OcServerEngineService.apiId(mounted.getId()), row.getPortals().get(0).getId());
        assertEquals("40", row.getPortals().get(0).getFlow());
        assertEquals("100", row.getPortals().get(0).getMaxFlow());
        assertNull(((OcServerApiEntity) fx.engineService.entityViewById(
                OcServerEngineService.apiId(plain.getId()))).getPortals(),
                "a host without portal components carries null");

        // Inside the step: the row is unchanged — no id, no dirty document.
        ((OcEnginePortalInstance) mounted).setFlow(OcEngineAmounts.natural(44L));
        fx.dirtyTracker.afterTick(fx.engine);
        assertTrue(fx.dirtyTracker.drainDetailChangedEntityIds(256).isEmpty());
        assertTrue(fx.dirtyTracker.drainDirty().isEmpty());

        // The step crossing: the id rides entity-changed once.
        ((OcEnginePortalInstance) mounted).setFlow(OcEngineAmounts.natural(45L));
        fx.dirtyTracker.afterTick(fx.engine);
        var ids = fx.dirtyTracker.drainDetailChangedEntityIds(256);
        assertEquals(1, ids.size());
        assertEquals(hostId, ids.get(0));
        assertEquals("45", ((OcServerApiEntity) fx.engineService.entityViewById(hostId))
                .getPortals().get(0).getFlow());
    }

    @Test
    @DisplayName("quantizedFlow：步长 = max(上限的 5%, 1)，向下取档；满额、零上限与小上限原值下发")
    void flowStepIsFivePercentOrOneUnit() {
        assertEquals("95", exact(OcServerEngineService.quantizedFlow(
                OcEngineAmounts.natural(99L), OcEngineAmounts.natural(100L))));
        assertEquals("0", exact(OcServerEngineService.quantizedFlow(
                OcEngineAmounts.natural(4L), OcEngineAmounts.natural(100L))));
        assertEquals("100", exact(OcServerEngineService.quantizedFlow(
                OcEngineAmounts.natural(100L), OcEngineAmounts.natural(100L))), "full reports exactly");
        // 5% of 30 is 1.5 → the step rounds down to 1, so every unit is a step.
        assertEquals("7", exact(OcServerEngineService.quantizedFlow(
                OcEngineAmounts.natural(7L), OcEngineAmounts.natural(30L))));
        // A budget below 20 steps moves in units already larger than 5%: exact.
        assertEquals("7", exact(OcServerEngineService.quantizedFlow(
                OcEngineAmounts.natural(7L), OcEngineAmounts.natural(10L))));
        assertEquals("0", exact(OcServerEngineService.quantizedFlow(
                OcEngineAmounts.ZERO, OcEngineAmounts.ZERO)), "a zero budget reports exactly");
    }

    // Gives the rig gate a budget of the given size (the type defaults to one unit of flow).
    private static void budget(OcEnginePortalInstance gate, long maxFlow) {
        gate.getType().setMaxFlow(OcEngineAmounts.natural(maxFlow));
    }

    private static String exact(OcGggIntegerNumber value) {
        return value.asBigIntegerNumber().orElseThrow().getBigInteger().toString();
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
