package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.engine.order.OcEnginePortalOrder;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerOrderFrameService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The ENTER_PORTAL command: every listed entity of the player walks up to the gate's footprint
// ring and goes through it. The order is an engine order (walk half, then send half), so it
// follows the interrupt semantics and never fails silently — the order frames carry its end
// state (done / failed / timeout / interrupted).
class OcServerEnterPortalTest {

    private static final long GATE_X = 8L;
    private static final long GATE_Y = 8L;
    private static final long DEST_X = 3L;
    private static final long DEST_Y = 4L;

    @Test
    @DisplayName("走到门边 → 传送成功：多实体分到不同格子，流量按 rate 扣")
    void entitiesWalkUpToTheRingAndGoThrough() {
        var fx = OcServerTestSupport.fixture();
        var gate = gate(fx, true);
        var a = unit(fx, 12, 12);
        var b = unit(fx, 14, 12);
        var c = unit(fx, 12, 14);

        var orders = enter(fx, gate, null, a, b, c);

        var targets = new HashSet<List<Long>>();
        for (var order : orders) {
            assertNotNull(order.getTarget(), "an open gate hands every entity a ring tile");
            targets.add(List.of(order.getTarget().getX(), order.getTarget().getY()));
            assertTrue(isRingTile(order.getTarget()), "the target lies in the gate's ring: " + order.getTarget());
        }
        assertEquals(3, targets.size(), "the group spreads over three different tiles");
        assertEquals(List.of(orders.get(0)), List.copyOf(a.getOrderQueue()),
                "the entry is the unit's only pending order");

        tick(fx, 60);
        assertTrue(atDestination(a) && atDestination(b) && atDestination(c), "all three went through");
        assertEquals(0L, gate.getFlow().compareTo(OcEngineAmounts.natural(5L)),
                "three entities cost three rates (20 - 15)");
        assertTrue(statesOf(fx, a).contains("done"), "the order completed: " + statesOf(fx, a));
    }

    @Test
    @DisplayName("流量不足时等待回充，回充后传送成功")
    void anEmptyBudgetWaitsForTheRecharge() {
        var fx = OcServerTestSupport.fixture();
        var gate = gate(fx, true);
        gate.getType().setFlowRegenerationRate(OcEngineAmounts.natural(2L));
        gate.setFlow(OcEngineAmounts.ZERO);
        var a = unit(fx, 12, 12);

        enter(fx, gate, null, a);
        // The walk takes a few ticks; the budget needs three regenerations to afford the rate 5.
        tickUntil(fx, 40, () -> atDestination(a));

        assertTrue(atDestination(a), "the entity went through once the budget recharged");
        assertTrue(gate.getFlow().compareTo(OcEngineAmounts.natural(20L)) < 0,
                "the budget paid the rate from the recharged stock");
    }

    @Test
    @DisplayName("流量永不回充：等满上限后以 timeout 结束，实体留在门边")
    void aBudgetThatNeverRechargesEndsInTimeout() {
        var fx = OcServerTestSupport.fixture();
        var gate = gate(fx, true);
        gate.setFlow(OcEngineAmounts.ZERO);
        var a = unit(fx, 12, 12);

        enter(fx, gate, null, a);
        // Well past the walk plus the 600 tick wait bound.
        tick(fx, 700);

        assertFalse(atDestination(a), "the entity never went through");
        assertNull(current(a), "the order left the queue");
        assertTrue(statesOf(fx, a).contains("timeout"), "the wait ended as timeout: " + statesOf(fx, a));
    }

    @Test
    @DisplayName("门没有目的地：订单以 failed 结束，实体不被传送")
    void aGateWithoutADestinationFailsTheOrder() {
        var fx = OcServerTestSupport.fixture();
        var gate = gate(fx, false);
        var a = unit(fx, 10, 10);

        enter(fx, gate, null, a);
        tick(fx, 10);

        assertEquals(0L, dimId(fx, a));
        assertNull(current(a), "the order left the queue");
        assertTrue(statesOf(fx, a).contains("failed"), "the refusal is reported: " + statesOf(fx, a));
        assertEquals(0L, gate.getFlow().compareTo(OcEngineAmounts.natural(20L)), "no flow was spent");
    }

    @Test
    @DisplayName("被打断后不再传送：移动命令打断进门前订单，流量不扣")
    void anInterruptedEntryNeverSends() {
        var fx = OcServerTestSupport.fixture();
        var gate = gate(fx, true);
        var a = unit(fx, 12, 12);
        enter(fx, gate, null, a);

        var away = fx.command(OcServerApiCommandType.MOVE);
        away.setEntityId(OcServerEngineService.apiId(a.getId()));
        away.setDimensionId(0L);
        var here = spot(fx, 12, 12);
        away.setX(here[0] + 0.5);
        away.setY(here[1] + 0.5);
        fx.engineService.submitCommand(away);

        for (int i = 0; i < 60; i++)
            fx.engine.tick();

        assertEquals(0L, dimId(fx, a));
        assertEquals(0L, gate.getFlow().compareTo(OcEngineAmounts.natural(20L)), "no flow was spent");
        assertEquals(here[0] + 0.5d, a.getLocation().getX(), 1e-6, "the unit went where the move sent it");
    }

    @Test
    @DisplayName("字段名：客户端发的 portalId 与服务端惯例的 componentId 指同一个门槽位")
    void portalIdNamesTheGateSlotToo() {
        var fx = OcServerTestSupport.fixture();
        var gate = gate(fx, true);
        var byPortalId = unit(fx, 12, 12);
        var byComponentId = unit(fx, 13, 13);

        // The client addresses the gate directly as portalId; the older PORTAL command (and the
        // first cut of this test) name the same slot componentId. Both must reach the gate.
        var client = fx.command(OcServerApiCommandType.ENTER_PORTAL);
        client.setPortalId(OcServerEngineService.apiId(gate.getId()));
        client.setEntityIds(List.of(OcServerEngineService.apiId(byPortalId.getId())));
        assertDoesNotThrow(() -> fx.engineService.submitCommand(client));

        var classic = fx.command(OcServerApiCommandType.ENTER_PORTAL);
        classic.setComponentId(OcServerEngineService.apiId(gate.getId()));
        classic.setEntityIds(List.of(OcServerEngineService.apiId(byComponentId.getId())));
        assertDoesNotThrow(() -> fx.engineService.submitCommand(classic));

        // With neither name the gate slot is missing: the shared 400 contract.
        var nameless = fx.command(OcServerApiCommandType.ENTER_PORTAL);
        nameless.setEntityIds(List.of(OcServerEngineService.apiId(byPortalId.getId())));
        assertEquals(400, assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(nameless)).getStatus());
    }

    @Test
    @DisplayName("校验：缺 entityIds / 组件不是门 400，实体不存在 404，append=true 追加到队尾")
    void thePayloadIsValidated() {
        var fx = OcServerTestSupport.fixture();
        var gate = gate(fx, true);
        var a = unit(fx, 12, 12);
        var other = unit(fx, 13, 13);
        fx.engineService.getEntityOwners().remove(OcServerEngineService.apiId(other.getId()));

        var missing = fx.command(OcServerApiCommandType.ENTER_PORTAL);
        missing.setComponentId(OcServerEngineService.apiId(gate.getId()));
        assertEquals(400, assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(missing)).getStatus());

        var notAPortal = fx.command(OcServerApiCommandType.ENTER_PORTAL);
        notAPortal.setComponentId(OcServerEngineService.apiId(a.getId()));
        notAPortal.setEntityIds(List.of(OcServerEngineService.apiId(a.getId())));
        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(notAPortal));
        assertEquals(400, rejected.getStatus());
        assertEquals("component i" + OcServerEngineService.apiId(a.getId())
                + " is not a portal", rejected.getMessage());

        var gone = enterCommand(fx, gate, null, 999_999L);
        assertEquals(404, assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(gone)).getStatus());

        var foreign = enterCommand(fx, gate, null, OcServerEngineService.apiId(other.getId()));
        assertEquals(403, assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(foreign)).getStatus());

        // append=true: the entry waits behind the running order instead of replacing it.
        var running = move(fx, a, 12, 14);
        fx.engine.tick();
        var appended = enter(fx, gate, Boolean.TRUE, a).get(0);
        assertSame(running, current(a), "the running move keeps running");
        assertEquals(List.of(appended), List.copyOf(a.getOrderQueue()), "the entry waits at the tail");
    }

    // ---------- helpers ----------

    // Stands one test gate with rate 5, no recharge and a full budget of 20, linked on request.
    private OcEnginePortalInstance gate(OcServerTestSupport.Fixture fx, boolean linked) {
        var type = new OcEnginePortal("oc.servertest.portal.gate", "the rig gate", 0L);
        type.setMaxFlow(OcEngineAmounts.natural(20L));
        type.setRate(5);
        var gate = OcEngineInstances.spawnPortal(fx.engine, fx.engine.dimensions().get(0),
                type, GATE_X, GATE_Y);
        if (linked)
            gate.setDestination(new OcEngineLocation(fx.engine.dimensions().get(0), DEST_X, DEST_Y));
        return gate;
    }

    private OcEngineEntityInstance unit(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var spot = spot(fx, tileX, tileY);
        return fx.spawnPlayer(spot[0], spot[1]);
    }

    private List<OcEnginePortalOrder> enter(OcServerTestSupport.Fixture fx,
            OcEnginePortalInstance gate, Boolean append, OcEngineEntityInstance... entities) {
        var ids = new ArrayList<Long>();
        for (var entity : entities)
            ids.add(OcServerEngineService.apiId(entity.getId()));
        @SuppressWarnings("unchecked")
        var orders = (List<OcEnginePortalOrder>) fx.engineService.submitCommand(
                enterCommand(fx, gate, append, ids.toArray(new Long[0])));
        return orders;
    }

    private OcServerApiCommand enterCommand(OcServerTestSupport.Fixture fx,
            OcEnginePortalInstance gate, Boolean append, Long... ids) {
        var command = fx.command(OcServerApiCommandType.ENTER_PORTAL);
        command.setComponentId(OcServerEngineService.apiId(gate.getId()));
        command.setEntityIds(List.of(ids));
        command.setAppend(append);
        return command;
    }

    private OcEngineApiOrder move(OcServerTestSupport.Fixture fx, OcEngineEntityInstance unit,
            long x, long y) {
        var spot = spot(fx, x, y);
        var command = fx.command(OcServerApiCommandType.MOVE);
        command.setEntityId(OcServerEngineService.apiId(unit.getId()));
        command.setDimensionId(0L);
        command.setX(spot[0] + 0.5);
        command.setY(spot[1] + 0.5);
        return (OcEngineApiOrder) fx.engineService.submitCommand(command);
    }

    // Ticks the engine with the order frame scan after every tick (the scan is the push pass's
    // own step in production; here it is what records the order states the tests read).
    private void tick(OcServerTestSupport.Fixture fx, int ticks) {
        tickUntil(fx, ticks, null);
    }

    private void tickUntil(OcServerTestSupport.Fixture fx, int maxTicks,
            java.util.function.BooleanSupplier done) {
        for (int i = 0; i < maxTicks; i++) {
            fx.engine.tick();
            fx.orderFrameService.afterTick(fx.engine);
            if (done != null && done.getAsBoolean())
                return;
        }
    }

    // The passable tile at or nearest to the preferred one (the walk family plans only from and
    // to walkable ground): an outward spiral of the preferred tile, the first passable wins.
    private long[] spot(OcServerTestSupport.Fixture fx, long x, long y) {
        var passability = fx.engine.passability(fx.engine.dimensions().get(0));
        for (int radius = 0; radius < 8; radius++) {
            for (long dy = -radius; dy <= radius; dy++) {
                for (long dx = -radius; dx <= radius; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != radius)
                        continue;
                    if (passability.passable((int) (x + dx), (int) (y + dy)))
                        return new long[]{x + dx, y + dy};
                }
            }
        }
        throw new AssertionError("no passable tile near (" + x + ", " + y + ")");
    }

    private boolean atDestination(OcEngineEntityInstance entity) {
        return entity.getLocation().getX() == DEST_X + 0.5d && entity.getLocation().getY() == DEST_Y + 0.5d;
    }

    private boolean isRingTile(OcEngineApiLocation location) {
        return location.getX() >= GATE_X - 1 && location.getX() <= GATE_X + 2
                && location.getY() >= GATE_Y - 1 && location.getY() <= GATE_Y + 2
                && !(location.getX() >= GATE_X && location.getX() < GATE_X + 2
                        && location.getY() >= GATE_Y && location.getY() < GATE_Y + 2);
    }

    private long dimId(OcServerTestSupport.Fixture fx, OcEngineEntityInstance entity) {
        return fx.engineService.dimensionIdOf((OcEngineDimension) entity.getLocation().getDimension());
    }

    private OcEngineApiOrder current(OcEngineEntityInstance entity) {
        return entity.getOrderQueue().getCurrent().get().orElse(null);
    }

    private List<String> statesOf(OcServerTestSupport.Fixture fx, OcEngineEntityInstance unit) {
        long hostId = OcServerEngineService.apiId(unit.getId());
        return fx.orderFrameService.drainFrames().stream()
                .map(OcServerOrderFrameService.OrderFrame::frame)
                .filter(frame -> "entity".equals(frame.get("hostKind"))
                        && ((Number) frame.get("hostId")).longValue() == hostId)
                .map(frame -> (String) frame.get("state"))
                .toList();
    }

    static void assertFalse(boolean value, String message) {
        assertTrue(!value, message);
    }

}
