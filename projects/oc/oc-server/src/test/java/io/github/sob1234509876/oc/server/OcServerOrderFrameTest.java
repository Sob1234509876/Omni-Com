package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.gt.OcEngineAction;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineActionOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.engine.order.OcEngineTrainOrder;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

// The order-update frame construction: a current change always pushes a frame, an unchanged
// current only pushes on the throttle stride, a cleared queue reports done (timeout when the
// cleared order's budget already ran out), and the GET /private/oc/orders snapshot carries the
// pending summaries. Driven over a real engine with deterministic one-work-per-tick orders
// (action on the entity queue, train on the factory queue) — no pathing nondeterminism.
class OcServerOrderFrameTest {

    private static final AtomicLong TYPE_IDS = new AtomicLong();

    @Test
    @DisplayName("current 变化触发 entity 帧帧：running、进度与 fraction 摘要齐全")
    void currentChangeEmitsRunningEntityFrame() {
        var fx = OcServerTestSupport.fixture();
        var player = spawnActor(fx, 2, 2);
        player.getOrderQueue().offer(new OcEngineActionOrder("42", OcGggBigIntegerNumber.of(BigInteger.valueOf(5L)), 0L,
                new OcEngineAction("scout", "test action", 0L, () -> {
                })));

        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);

        var frames = fx.orderFrameService.drainFrames();
        assertEquals(1, frames.size());
        var frame = frames.get(0);
        assertEquals(0L, frame.dimensionId());
        assertEquals("order-update", frame.frame().get("event"));
        assertEquals("entity", frame.frame().get("hostKind"));
        assertEquals(OcServerEngineService.apiId(player.getId()), frame.frame().get("hostId"));
        assertEquals("running", frame.frame().get("state"));
        assertEquals("1", frame.frame().get("progress"));

        @SuppressWarnings("unchecked")
        var current = (Map<String, Object>) frame.frame().get("current");
        assertEquals("action", current.get("type"));
        assertEquals("42", current.get("issuer"));
        assertEquals("5", current.get("totalWork"));
        assertEquals("scout", current.get("actionName"));

        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        // In-tick 1: no stride (default stride 10), progress change alone pushes nothing.
        assertEquals(0, fx.orderFrameService.drainFrames().size());
    }

    @Test
    @DisplayName("清空触发 done 帧（current=null），factory hostKind 带对的组件 id")
    void clearEmitsDoneFrameWithFactoryHostKind() {
        var fx = OcServerTestSupport.fixture();
        var worker = spawnFactory(fx, 2, 2);
        var factory = (OcEngineFactoryInstance) worker.getFactories().get(0);
        factory.getOrderQueue().offer(new OcEngineTrainOrder("42", OcGggBigIntegerNumber.of(BigInteger.valueOf(5L)),
                0L, fx.playerRecipe(), null));

        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        var frames = fx.orderFrameService.drainFrames();
        assertEquals(1, frames.size());
        assertEquals("factory", frames.get(0).frame().get("hostKind"));
        assertEquals(OcServerEngineService.apiId(factory.getId()), frames.get(0).frame().get("hostId"));
        assertEquals("running", frames.get(0).frame().get("state"));

        // Ticks 2..4 advance silently; tick 5 completes the 5-work train and reports done.
        for (var i = 0; i < 3; i++) {
            fx.engine.tick();
            fx.orderFrameService.afterTick(fx.engine);
            fx.orderFrameService.drainFrames();
        }
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);

        frames = fx.orderFrameService.drainFrames();
        assertEquals(1, frames.size());
        assertNull(frames.get(0).frame().get("current"));
        assertEquals("done", frames.get(0).frame().get("state"));
    }

    @Test
    @DisplayName("progress 每 stride tick 节流：第 10 个 in-tick 才补发进度帧")
    void progressThrottlesToStride() {
        var fx = OcServerTestSupport.fixture();
        var worker = spawnFactory(fx, 2, 2);
        worker.getFactories().get(0).getOrderQueue()
                .offer(new OcEngineTrainOrder("42", OcGggBigIntegerNumber.of(BigInteger.valueOf(50L)), 0L,
                        fx.playerRecipe(), null));

        // Tick 1: the current change frame. Ticks 2..10: progress moved, stride did not fire.
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        assertEquals(1, fx.orderFrameService.drainFrames().size());
        for (var i = 0; i < 9; i++) {
            fx.engine.tick();
            fx.orderFrameService.afterTick(fx.engine);
            assertEquals(0, fx.orderFrameService.drainFrames().size());
        }

        // Tick 11 (in-tick 10): the throttled progress refresh arrives.
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        var frames = fx.orderFrameService.drainFrames();
        assertEquals(1, frames.size());
        assertEquals("running", frames.get(0).frame().get("state"));
        assertEquals("11", frames.get(0).frame().get("progress"));
    }

    @Test
    @DisplayName("清空时预算已耗尽报 timeout（startedTick 引擎私面的尽力推断）")
    void clearedOrderWithExhaustedBudgetReportsTimeout() {
        var fx = OcServerTestSupport.fixture();
        var worker = spawnFactory(fx, 2, 2);
        worker.getFactories().get(0).getOrderQueue()
                .offer(new OcEngineTrainOrder("42", OcGggBigIntegerNumber.of(BigInteger.valueOf(50L)), 2L,
                        fx.playerRecipe(), null));

        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        assertEquals("running", fx.orderFrameService.drainFrames().get(0).frame().get("state"));

        // Ticks 2..3 stay silent; tick 4 (in-tick 3) expires the 2-tick budget.
        for (var i = 0; i < 2; i++) {
            fx.engine.tick();
            fx.orderFrameService.afterTick(fx.engine);
            fx.orderFrameService.drainFrames();
        }
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);

        var frames = fx.orderFrameService.drainFrames();
        assertEquals(1, frames.size());
        assertNull(frames.get(0).frame().get("current"));
        assertEquals("timeout", frames.get(0).frame().get("state"));
    }

    @Test
    @DisplayName("未完成即清除补发 dropped 帧：上次扫描进度未达 totalWork 判丢单")
    void clearedBelowTotalWorkReportsDropped() {
        var fx = OcServerTestSupport.fixture();
        var player = spawnActor(fx, 2, 2);
        player.getOrderQueue().offer(new OcEngineActionOrder("42", OcGggBigIntegerNumber.of(BigInteger.valueOf(5L)), 0L,
                new OcEngineAction("scout", "test action", 0L, () -> {
                })));

        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        assertEquals("running", fx.orderFrameService.drainFrames().get(0).frame().get("state"));

        // The engine drops orders exactly like this (the build tile gate, a vanished chase
        // target): the current order leaves while its progress still trails the total work.
        OcEngineOrderQueue.engine(player.getOrderQueue()).clearCurrent();

        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);

        var frames = fx.orderFrameService.drainFrames();
        assertEquals(1, frames.size());
        assertNull(frames.get(0).frame().get("current"));
        assertEquals("dropped", frames.get(0).frame().get("state"));
    }

    @Test
    @DisplayName("正常完成的清空仍报 done（上次进度已贴齐 totalWork 的一个执行 tick 内）")
    void clearedAtCompletableProgressReportsDone() {
        var fx = OcServerTestSupport.fixture();
        var player = spawnActor(fx, 2, 2);
        player.getOrderQueue().offer(new OcEngineActionOrder("42", OcGggBigIntegerNumber.of(BigInteger.valueOf(5L)),
                0L, new OcEngineAction("scout", "test action", 0L, () -> {
        })));

        // Ticks 1..4 advance silently past the first frame; tick 5 completes the order.
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        fx.orderFrameService.drainFrames();
        for (var i = 0; i < 3; i++) {
            fx.engine.tick();
            fx.orderFrameService.afterTick(fx.engine);
            fx.orderFrameService.drainFrames();
        }
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);

        var frames = fx.orderFrameService.drainFrames();
        assertEquals(1, frames.size());
        assertNull(frames.get(0).frame().get("current"));
        assertEquals("done", frames.get(0).frame().get("state"));
    }

    @Test
    @DisplayName("移动订单完成报 done：行进一次消耗多个路点，跳过剩余工作上界（修复抵达误报 dropped）")
    void movementCompletionNeverReportsDropped() {
        var fx = OcServerTestSupport.fixture();
        var player = spawnActor(fx, 2, 2);
        var dimension = fx.engine.dimensions().get(0);
        var move = new OcEngineMoveOrder("42", new OcEngineLocation(dimension, 6L, 2L));
        // Mimic planRoute: five tile-center waypoints, total work = five.
        move.getWaypoints().clear();
        for (long wx = 2L; wx <= 6L; wx++) {
            move.getWaypoints().add(new OcEnginePreciseLocation(dimension, wx, 2.5d));
        }
        move.setTotalWork(OcEngineAmounts.natural(5L));
        player.getOrderQueue().offer(move);

        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        assertEquals("running", fx.orderFrameService.drainFrames().get(0).frame().get("state"));

        // The walker consumed two waypoints across the scans (progress 2 of 5) ...
        OcEngineOrderQueue.engine(player.getOrderQueue()).addProgress(OcEngineAmounts.natural(2L));
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        fx.orderFrameService.drainFrames();

        // ... and its arrival tick finished the last three and cleared in the same breath —
        // exactly the movement system's final step, which the one-unit gain bound cannot read.
        OcEngineOrderQueue.engine(player.getOrderQueue()).addProgress(OcEngineAmounts.natural(3L));
        OcEngineOrderQueue.engine(player.getOrderQueue()).clearCurrent();
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);

        var frames = fx.orderFrameService.drainFrames();
        assertEquals(1, frames.size());
        assertNull(frames.get(0).frame().get("current"));
        assertEquals("done", frames.get(0).frame().get("state"),
                "a completed march must not toast the owner's task as dropped");
    }

    @Test
    @DisplayName("按批推进的 factory 清空仍报 done：批容量进入 dropped 判定的单 tick 上界")
    void batchedCompletionStillReportsDone() {
        var fx = OcServerTestSupport.fixture();
        var worker = spawnFactory(fx, 2, 2, BigInteger.valueOf(5L));
        worker.getFactories().get(0).getOrderQueue()
                .offer(new OcEngineTrainOrder("42", OcGggBigIntegerNumber.of(BigInteger.valueOf(10L)), 0L,
                        fx.playerRecipe(), null));

        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);
        assertEquals("5", fx.orderFrameService.drainFrames().get(0).frame().get("progress"));

        // Tick 2 pays the second batch and completes: remaining work 5 within the batch capacity.
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);

        var frames = fx.orderFrameService.drainFrames();
        assertEquals(1, frames.size());
        assertNull(frames.get(0).frame().get("current"));
        assertEquals("done", frames.get(0).frame().get("state"));
    }

    @Test
    @DisplayName("GET /private/oc/orders 快照：current、progress、pending 摘要与属主校验")
    void orderSnapshotCarriesPendingAndChecksOwnership() {
        var fx = OcServerTestSupport.fixture();
        var player = spawnActor(fx, 2, 2);
        player.getOrderQueue().offer(new OcEngineActionOrder("42", OcGggBigIntegerNumber.of(BigInteger.valueOf(5L)),
                0L, new OcEngineAction("scout", "test action", 0L, () -> {
        })));
        player.getOrderQueue().offer(new OcEngineActionOrder("42", OcGggBigIntegerNumber.of(BigInteger.valueOf(5L)),
                0L, new OcEngineAction("scout", "test action", 0L, () -> {
        })));

        // One tick promotes the first order: current runs with progress 1, the second stays pending.
        fx.engine.tick();

        var snapshot = fx.engineService.orderSnapshot(OcServerTestSupport.PLAYER,
                OcServerEngineService.apiId(player.getId()));
        assertEquals("running", snapshot.get("state"));
        assertEquals("1", snapshot.get("progress"));
        assertEquals(0.2, snapshot.get("fraction"));

        @SuppressWarnings("unchecked")
        var current = (Map<String, Object>) snapshot.get("current");
        assertEquals("action", current.get("type"));

        @SuppressWarnings("unchecked")
        var pending = (java.util.List<Map<String, Object>>) snapshot.get("pending");
        assertEquals(1, pending.size());
        assertEquals("action", pending.get(0).get("type"));

        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.orderSnapshot(OcServerTestSupport.PLAYER + 1,
                        OcServerEngineService.apiId(player.getId())));
        assertEquals(403, rejected.getStatus());
    }

    // ---------- helpers ----------

    private OcEngineEntityInstance spawnActor(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("frame-actor-" + TYPE_IDS.incrementAndGet(), "test actor", 0L);
        var bag = new OcEngineInventory("frame-bag", "test bag", 0L);
        type.getInventories().add(bag);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    private OcEngineEntityInstance spawnFactory(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        return spawnFactory(fx, tileX, tileY, BigInteger.ONE);
    }

    private OcEngineEntityInstance spawnFactory(OcServerTestSupport.Fixture fx, long tileX, long tileY,
            BigInteger batchSize) {
        var type = new OcEngineEntity("frame-factory-" + TYPE_IDS.incrementAndGet(), "test factory", 0L);
        var bag = new OcEngineInventory("frame-factory-bag", "test bag", 0L);
        type.getInventories().add(bag);
        var factory = new OcEngineFactory("frame-assembler", "test factory", 0L);
        factory.setBatchSize(OcGggBigIntegerNumber.of(batchSize));
        factory.setSpeedMultiplier(OcGggBigIntegerNumber.of(BigInteger.ONE));
        type.getFactories().add(factory);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        ((OcEngineFactoryInstance) instance.getFactories().get(0)).setOwner(instance);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    @Test
    @DisplayName("builder hostKind 的 order-update 帧 hostId = 建造者实体 id（客户端按实体画建造线）")
    void builderFramesAreHostedByTheOwnerEntity() {
        var fx = OcServerTestSupport.fixture();
        var type = new OcEngineEntity("frame-builder-host", "test builder host", 0L);
        var arm = new io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder(
                "frame-arm", "test arm", 0L);
        arm.setSpeed(OcEngineAmounts.ONE);
        type.getBuilders().add(arm);
        var bag = new OcEngineInventory("frame-bag", "test bag", 0L);
        type.getInventories().add(bag);
        var worker = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), 2L, 2L);
        var armInstance = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                worker.getBuilders().get(0);
        armInstance.setOwner(worker);
        var building = new io.github.sob1234509876.oc.engine.gt.OcEngineBuilding(
                "frame-hut", "test hut", 0L);
        var recipe = new io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe(
                "frame-hut-recipe", "test hut recipe", 0L, building);
        var order = new io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder(
                "t", recipe, new OcEngineLocation(fx.engine.dimensions().get(0), 6L, 6L),
                (io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance) worker.getInventories().get(0),
                (io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance) worker.getInventories().get(0));
        armInstance.getOrderQueue().offer(order);

        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);

        var builderFrames = fx.orderFrameService.drainFrames().stream()
                .filter(f -> "builder".equals(f.frame().get("hostKind"))).toList();
        assertEquals(1, builderFrames.size(), "the build order produced one builder frame");
        assertEquals(OcServerEngineService.apiId(worker.getId()), builderFrames.get(0).frame().get("hostId"),
                "the host is the builder ENTITY, not the arm component");
    }

}
