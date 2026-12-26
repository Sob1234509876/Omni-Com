package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiActionOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.engine.gt.OcEngineAction;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerOrderFrameService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The queue discipline of the movement family (MOVE / ATTACK_MOVE / ATTACK / ENTER_PORTAL): the
// default right click interrupts — the executor's current and pending movement-class orders make
// way and the new order runs next — while append=true queues like every other order. Everything
// that is not movement-class (an action here, standing in for the production/construction/
// loading family on an entity's own queue) stays untouched, a paused queue stays paused, and a
// chase's implicit route goes with its attack order.
class OcServerInterruptTest {

    private static final long PLAYER = OcServerTestSupport.PLAYER;

    @Test
    @DisplayName("默认打断：当前移动与排队移动被清，新移动成为当前，非移动订单原样保留")
    void aPlainMoveInterruptsTheMovementOrdersOnly() {
        var fx = OcServerTestSupport.fixture();
        var unit = actor(fx, 12, 12);
        var queue = OcEngineOrderQueue.engine(unit.getOrderQueue());

        var first = move(fx, unit, 14, 12, null);
        var second = move(fx, unit, 14, 14, Boolean.TRUE);
        var keep = (OcEngineApiOrder) fx.engineService.submitCommand(action(fx, unit));
        fx.engine.tick();
        assertSame(first, queue.getCurrent().get().orElse(null), "the first move runs");
        assertEquals(2, queue.size(), "the second move and the action wait");

        var replacement = move(fx, unit, 12, 14, null);

        assertNull(queue.getCurrent().get().orElse(null), "the running move was interrupted");
        assertEquals("interrupted", outcome(first));
        assertEquals("interrupted", outcome(second), "the queued move was pulled too");
        assertNull(outcome(keep), "the non-movement order is untouched");
        assertEquals(List.of(keep, replacement), List.copyOf(queue), "the action keeps its place");

        // The next tick runs the replacement ahead of the waiting action.
        fx.engine.tick();
        assertSame(replacement, queue.getCurrent().get().orElse(null));
        assertEquals(List.of(keep), List.copyOf(queue));
    }

    @Test
    @DisplayName("append=true：不打断，按原有入队语义排到队尾")
    void appendKeepsTheQueueAndQueuesAtTheTail() {
        var fx = OcServerTestSupport.fixture();
        var unit = actor(fx, 12, 12);
        var queue = OcEngineOrderQueue.engine(unit.getOrderQueue());

        var first = move(fx, unit, 14, 12, Boolean.TRUE);
        var second = move(fx, unit, 14, 14, Boolean.TRUE);
        fx.engine.tick();
        var third = move(fx, unit, 12, 14, Boolean.TRUE);

        assertSame(first, queue.getCurrent().get().orElse(null), "the running move keeps running");
        assertNull(outcome(first));
        assertEquals(List.of(second, third), List.copyOf(queue), "the appended move waits at the tail");
    }

    @Test
    @DisplayName("暂停的队列：打断后仍然暂停，新移动停在队列里直到恢复")
    void aPausedQueueStaysPaused() {
        var fx = OcServerTestSupport.fixture();
        var unit = actor(fx, 12, 12);
        var queue = OcEngineOrderQueue.engine(unit.getOrderQueue());

        var first = move(fx, unit, 14, 12, null);
        fx.engine.tick();
        queue.pause();
        var replacement = move(fx, unit, 12, 14, null);

        assertTrue(queue.isPaused(), "the pause survives the interrupt");
        assertNull(queue.getCurrent().get().orElse(null), "the running move was interrupted");
        assertEquals(List.of(replacement), List.copyOf(queue), "the replacement waits");
        fx.engine.tick();
        fx.engine.tick();
        assertNull(queue.getCurrent().get().orElse(null), "nothing promotes while paused");

        queue.resume();
        fx.engine.tick();
        assertSame(replacement, queue.getCurrent().get().orElse(null), "it runs once resumed");
    }

    @Test
    @DisplayName("追击的隐式路线随攻击订单一起清掉，不留孤儿")
    void theChaseRouteGoesWithTheInterruptedAttack() {
        var fx = OcServerTestSupport.fixture();
        var unit = actor(fx, 30, 30);
        var prey = actor(fx, 40, 40);
        var queue = OcEngineOrderQueue.engine(unit.getOrderQueue());

        var attackCommand = fx.command(OcServerApiCommandType.ATTACK);
        attackCommand.setEntityId(OcServerEngineService.apiId(unit.getId()));
        attackCommand.setDimensionId(0L);
        attackCommand.setX(prey.getLocation().getX());
        attackCommand.setY(prey.getLocation().getY());
        var attack = (OcEngineApiAttackOrder) fx.engineService.submitCommand(attackCommand);
        fx.engine.tick();
        fx.engine.tick();
        assertSame(attack, queue.getCurrent().get().orElse(null));
        assertTrue(fx.engine.getCombatSystem().isChasing(unit), "the attack laid its chase route");

        var replacement = move(fx, unit, 30, 34, null);

        assertEquals("interrupted", outcome(attack));
        fx.engine.tick();
        assertFalse(fx.engine.getCombatSystem().isChasing(unit), "the implicit route was swept");
        assertSame(replacement, queue.getCurrent().get().orElse(null));
    }

    @Test
    @DisplayName("订单帧：被打断的订单报 interrupted，非法目标照旧 400")
    void theFramesReportTheInterruption() {
        var fx = OcServerTestSupport.fixture();
        var unit = actor(fx, 12, 12);
        var first = move(fx, unit, 14, 12, null);
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        fx.orderFrameService.drainFrames();

        move(fx, unit, 12, 14, null);
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        var states = statesOf(fx, unit);
        assertTrue(states.contains("interrupted"), "the interrupted order is reported: " + states);

        // The interrupt does not loosen the payload checks: a missing destination still fails.
        var broken = fx.command(OcServerApiCommandType.MOVE);
        broken.setEntityId(OcServerEngineService.apiId(unit.getId()));
        broken.setAppend(true);
        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(broken));
        assertEquals(400, rejected.getStatus());
    }

    // ---------- helpers ----------

    private OcEngineApiMoveOrder move(OcServerTestSupport.Fixture fx, OcEngineEntityInstance unit,
            long x, long y, Boolean append) {
        var command = fx.command(OcServerApiCommandType.MOVE);
        command.setEntityId(OcServerEngineService.apiId(unit.getId()));
        command.setDimensionId(0L);
        var spot = spot(fx, x, y);
        command.setX(spot[0] + 0.5);
        command.setY(spot[1] + 0.5);
        command.setAppend(append);
        return (OcEngineApiMoveOrder) fx.engineService.submitCommand(command);
    }

    // The passable tile at or nearest to the preferred one: an outward spiral, first passable wins.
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

    private OcServerApiCommand action(OcServerTestSupport.Fixture fx, OcEngineEntityInstance unit) {
        var command = fx.command(OcServerApiCommandType.ACTION);
        command.setEntityId(OcServerEngineService.apiId(unit.getId()));
        command.setActionName("scout");
        return command;
    }

    private String outcome(OcEngineApiOrder order) {
        return order instanceof OcEngineOrder engineOrder ? engineOrder.getOutcome() : null;
    }

    // Every order-update frame state of the unit's own queue after one scan.
    private List<String> statesOf(OcServerTestSupport.Fixture fx, OcEngineEntityInstance unit) {
        long hostId = OcServerEngineService.apiId(unit.getId());
        return fx.orderFrameService.drainFrames().stream()
                .map(OcServerOrderFrameService.OrderFrame::frame)
                .filter(frame -> "entity".equals(frame.get("hostKind"))
                        && ((Number) frame.get("hostId")).longValue() == hostId)
                .map(frame -> (String) frame.get("state"))
                .toList();
    }

    // A fast body with one mounted action (the non-movement stand-in order).
    private OcEngineEntityInstance actor(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("interrupt-actor-" + tileX + "_" + tileY + "_" + fx.engine.nextInstanceId(),
                "test actor", 0L);
        type.setMaxSpeed(1d);
        type.setRadius(0.3d);
        type.getActions().add(new OcEngineAction("scout", "Reveals the surroundings.", 0L, () -> {
        }));
        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), PLAYER);
        return instance;
    }

    static <T> T assertInstanceOf(Class<T> type, Object value) {
        assertTrue(type.isInstance(value), "expected a " + type.getSimpleName());
        return type.cast(value);
    }

}
