package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.engine.gt.OcEngineAction;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineActionOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The order queue contract: pending order, current order and progress as one state machine —
// offer to pending, promotion to current (progress reset, start stamp), per tick progress
// increments with the fraction view, completion back to idle, and the timeout budget dropping a
// stalled order so the next pending one takes over. One behaviour group per @Test.
class OcEngineOrderQueueTest {

    private static OcEngineAction action(AtomicBoolean ran) {
        return new OcEngineAction("skill", "test skill", 0L, () -> ran.set(true));
    }

    @Test
    @DisplayName("纯状态机：新队列为空且 idle，offer 进 pending，start 提升为 current 并打点")
    void queueStateMachineWithoutTicking() {
        OcEngineOrderQueue<OcEngineApiOrder> queue = new OcEngineOrderQueue<>();
        assertTrue(queue.isEmpty());
        assertTrue(queue.getCurrent().get().isEmpty());
        assertEquals(-1L, queue.getStartedTick(), "idle: no start stamp");
        assertEquals(0d, queue.getProgressFraction(), "idle fraction is zero");

        OcEngineActionOrder order = new OcEngineActionOrder("test", OcEngineAmounts.natural(4L), 0L,
                new OcEngineAction("skill", "test skill", 0L, null));
        queue.offer(order);
        assertFalse(queue.isEmpty());
        assertTrue(queue.getCurrent().get().isEmpty(), "offered orders wait in pending");

        queue.start(order, 7L);
        assertSame(order, queue.getCurrent().get().orElse(null));
        assertEquals(7L, queue.getStartedTick(), "the start stamp is the timeout anchor");
        OcEngineTestSupport.assertAmount(0L, queue.getProgress().get().orElseThrow(),
                "promotion resets progress");
        assertEquals(0d, queue.getProgressFraction(), "zero work done, zero fraction");

        queue.addProgress(OcEngineAmounts.natural(2L));
        assertEquals(0.5d, queue.getProgressFraction(), "2 of 4 work units");
        queue.clearCurrent();
        assertTrue(queue.getCurrent().get().isEmpty());
        assertEquals(-1L, queue.getStartedTick());
        OcEngineTestSupport.assertAmount(0L, queue.getProgress().get().orElseThrow());
    }

    @Test
    @DisplayName("两单排队：第一单完成后下一单顶上，progress 流与 fraction 全程可观察")
    void queuedOrdersRunOneAfterAnother() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance worker = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("worker"), dimension, 4L, 4L);
        OcEngineApiOrderQueue<OcEngineApiOrder> queue = worker.getOrderQueue();
        AtomicBoolean firstRan = new AtomicBoolean(false);
        AtomicBoolean secondRan = new AtomicBoolean(false);
        OcEngineActionOrder first = new OcEngineActionOrder("test", OcEngineAmounts.natural(4L), 0L,
                action(firstRan));
        OcEngineActionOrder second = new OcEngineActionOrder("test", OcEngineAmounts.natural(2L), 0L,
                action(secondRan));
        queue.offer(first);
        queue.offer(second);

        engine.tick();
        assertSame(first, queue.getCurrent().get().orElse(null), "the first order became current");
        OcEngineTestSupport.assertAmount(1L, queue.getProgress().get().orElseThrow(),
                "one work unit per tick");
        assertEquals(0.25d, queue.getProgressFraction());
        assertFalse(firstRan.get(), "the effect runs on completion only");

        for (int i = 0; i < 3; i++) {
            engine.tick();
        }
        assertTrue(firstRan.get(), "four ticks, four units, the first order completed");
        assertTrue(queue.getCurrent().get().isEmpty(),
                "and the queue is idle until the next promotion pass");

        engine.tick();
        assertSame(second, queue.getCurrent().get().orElse(null),
                "the second order took over");
        OcEngineTestSupport.assertAmount(1L, queue.getProgress().get().orElseThrow(),
                "the second order's progress restarted at one");

        engine.tick();
        assertTrue(secondRan.get());
        assertTrue(queue.getCurrent().get().isEmpty(), "and the queue is idle again");
    }

    @Test
    @DisplayName("超时：timeoutTicks 内未完成被丢弃且不执行效果，下一个订单顶上")
    void timeoutDropsTheOrderAndPromotesTheNextOne() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance worker = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("worker"), dimension, 4L, 4L);
        OcEngineApiOrderQueue<OcEngineApiOrder> queue = worker.getOrderQueue();
        AtomicBoolean stalledRan = new AtomicBoolean(false);
        AtomicBoolean followUpRan = new AtomicBoolean(false);
        // A stalled order: four ticks of work to go, budget of three ticks.
        OcEngineActionOrder stalled = new OcEngineActionOrder("test", OcEngineAmounts.natural(100L), 3L,
                action(stalledRan));
        OcEngineActionOrder followUp = new OcEngineActionOrder("test", OcEngineAmounts.natural(1L), 0L,
                action(followUpRan));
        queue.offer(stalled);
        queue.offer(followUp);

        // Engine ticks 1-4 (pipeline ticks 0-3): the budget is not yet spent.
        for (int i = 0; i < 4; i++) {
            engine.tick();
            assertSame(stalled, queue.getCurrent().get().orElse(null),
                    "the order keeps its ticks until the budget is spent");
        }
        assertFalse(stalledRan.get(), "an unfinished order never runs its effect");

        // Engine tick 5 (pipeline tick 4): startedTick 0 + timeout 3 < 4 — the order is dropped
        // and the follow-up takes over immediately.
        engine.tick();
        assertTrue(queue.getCurrent().get().isEmpty(),
                "the follow-up (one unit) finished in the same tick it took over");
        assertFalse(stalledRan.get(), "the dropped order never ran");
        assertTrue(followUpRan.get(), "the next pending order took over and completed");
        assertTrue(queue.isEmpty());
    }

    @Test
    @DisplayName("timeoutTicks = 0 不限时：慢订单跑满工作量后才完成")
    void zeroTimeoutMeansUnlimited() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance worker = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("worker"), dimension, 4L, 4L);
        OcEngineApiOrderQueue<OcEngineApiOrder> queue = worker.getOrderQueue();
        AtomicBoolean ran = new AtomicBoolean(false);
        queue.offer(new OcEngineActionOrder("test", OcEngineAmounts.natural(6L), 0L, action(ran)));

        // Engine ticks 1-5: five of six work units, still current — no timeout interferes.
        for (int i = 0; i < 5; i++) {
            engine.tick();
            assertTrue(queue.getCurrent().get().isPresent(), "no timeout: the order stays current");
        }
        engine.tick();
        assertTrue(ran.get(), "six ticks, six units, completed by progress");
        assertTrue(queue.getCurrent().get().isEmpty());
    }

    @Test
    @DisplayName("fraction 计算：无 current 或 totalWork 为零返回 0，进度封顶在 1")
    void progressFractionCornerCases() {
        OcEngineOrderQueue<OcEngineApiOrder> queue = new OcEngineOrderQueue<>();
        assertEquals(0d, queue.getProgressFraction(), "idle");

        OcEngineActionOrder zeroWork = new OcEngineActionOrder("test", OcEngineAmounts.natural(0L), 0L,
                new OcEngineAction("skill", "test skill", 0L, null));
        queue.offer(zeroWork);
        queue.start(zeroWork, 0L);
        assertEquals(0d, queue.getProgressFraction(), "zero total work reads zero");

        OcEngineActionOrder over = new OcEngineActionOrder("test", OcEngineAmounts.natural(1L), 0L,
                new OcEngineAction("skill", "test skill", 0L, null));
        queue.clearCurrent();
        queue.offer(over);
        queue.start(over, 0L);
        queue.addProgress(OcEngineAmounts.natural(5L));
        assertEquals(1d, queue.getProgressFraction(), "overshooting progress clamps at one");
    }
}
