package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.OcEngineApiRegistry;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstruction;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiEmptyTask;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.engine.instruction.OcEngineLogisticInstruction;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Engine lifecycle: init contract, registry access, task handoff routing, chunk contract and the
// dimension clock. One behaviour group per @Test.
class OcEngineCoreTest {

    @Test
    @DisplayName("引擎生命周期：init 幂等，未 init 时 tick 抛 IllegalStateException")
    void initIsIdempotentAndTickRequiresInit() {
        OcEngine engine = new OcEngine(1L);
        engine.init();
        assertTrue(engine.isInit());
        OcEngineMap first = (OcEngineMap) engine.getMaps().iterator().next();
        engine.init();
        assertSame(first, engine.getMaps().iterator().next(), "init must not rebuild the world");
        assertFalse(engine.dimensions().isEmpty());
        assertEquals("clear", engine.dimensions().get(0).getWeather().getNameKey());

        OcEngine cold = new OcEngine(1L);
        assertThrows(IllegalStateException.class, cold::tick);
        assertThrows(IllegalStateException.class, cold::snapshot);
    }

    @Test
    @DisplayName("注册表：getByClass 命中预登记内容注册表，getInstructions 默认方法走通")
    void registriesExposeContentKindsAndInstructions() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        var entities = engine.getRegistries().getByClass(OcEngineApiEntity.class);
        assertTrue(entities.isPresent());
        entities.get().put("soldier", new OcEngineEntity("soldier", "s", 0L));
        assertSame(entities.get(), engine.registryOf(OcEngineApiEntity.class));
        // The built-in player and creative player ride the registry from init(), so the test's
        // own entry makes three.
        assertEquals(3, engine.registryOf(OcEngineApiEntity.class).size());

        OcEngineApiRegistry<OcEngineApiInstruction> instructions = engine.getInstructions();
        assertSame(engine.registryOf(OcEngineApiInstruction.class), instructions);

        OcEngine cold = new OcEngine(1L);
        assertThrows(IllegalStateException.class, cold::getInstructions);
    }

    @Test
    @DisplayName("nextTick 递增 tick；getTaskQueue 返回可观察队列")
    void nextTickAdvancesTickCounter() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        assertEquals(0L, engine.getTick());
        engine.nextTick();
        engine.nextTick();
        assertEquals(2L, engine.getTick());
        assertTrue(engine.getTaskQueue().isEmpty());
        engine.getTaskQueue().offer(OcEngineApiEmptyTask.getInstance());
        assertEquals(1, engine.getTaskQueue().size());
    }

    @Test
    @DisplayName("任务路由：外部 Runnable 任务被引擎线程直接 run()")
    void foreignTasksRunDirectly() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        AtomicBoolean ran = new AtomicBoolean(false);
        OcEngineApiTask foreign = new OcEngineApiTask() {
            @Override
            public void run() {
                ran.set(true);
            }

            @Override
            public void cancel() {
                // foreign tasks own their cancel semantics; nothing to do here
            }
        };
        engine.submit(foreign);
        assertFalse(ran.get(), "handoff tasks wait for the tick");
        engine.tick();
        assertTrue(ran.get());
        assertTrue(engine.getTaskQueue().isEmpty(), "the task system drains the queue");
    }

    @Test
    @DisplayName("任务路由：EmptyTask 直接 run 不抛异常")
    void emptyTaskIsANoOp() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        engine.submit(OcEngineApiEmptyTask.getInstance());
        engine.tick();
        assertEquals(1L, engine.getTick());
    }

    @Test
    @DisplayName("区块契约：loadChunk 幂等、64x64、setTile 换实例、越界抛异常")
    void chunkContract() {
        OcEngine engine = OcEngineTestSupport.engine(6L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        assertFalse(dimension.isLoadedChunk(2L, 3L));
        OcEngineChunk first = dimension.loadChunk(2L, 3L);
        assertTrue(dimension.isLoadedChunk(2L, 3L));
        assertSame(first, dimension.loadChunk(2L, 3L), "loadChunk must be idempotent");

        assertEquals(64, OcEngineChunk.DEFAULT_WIDTH);
        assertEquals(64, OcEngineChunk.DEFAULT_HEIGHT);
        assertEquals(2L, first.getX());
        assertEquals(3L, first.getY());

        OcEngineTile tile = new OcEngineTile("road", "test road", 0L, "#7a5230");
        OcEngineApiTileInstance before = first.getTileInstance(5, 7);
        first.setTile(5, 7, tile);
        OcEngineApiTileInstance after = first.getTileInstance(5, 7);
        assertNotSame(before, after, "setTile replaces the cell with a fresh instance");
        assertSame(tile, after.getType(), "the instance carries the assigned tile type");
        assertTrue(after.getId().matches("t\\d+"), "tile instance ids are minted as t<n>");
        assertTrue(after.getBuilding().isEmpty(), "a fresh cell holds no building");

        first.setTile(5, 7, tile);
        long replaced = Long.parseLong(after.getId().substring(1));
        long again = Long.parseLong(first.getTileInstance(5, 7).getId().substring(1));
        assertEquals(replaced + 1, again, "ids mint in sequence per chunk");

        assertNull(tile.getTexture(), "tiles carry no texture by default");
        var instruction = assertInstanceOf(OcEngineApiSingleColorRenderInstruction.class,
                tile.getRender().getInstruction(null));
        assertEquals(OcEngineApiSingleColorRenderInstruction.TYPE, instruction.getType());
        assertEquals("#7a5230", instruction.getColor());
        assertSame(tile.getRender(), tile.getRender(), "the per color render is shared");
        assertThrows(IndexOutOfBoundsException.class, () -> first.getTileInstance(64, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> first.setTile(-1, 0, tile));
    }

    @Test
    @DisplayName("绝对阵营语义：ally 对谁都是 ally，enemy 对非自身是 enemy，neutral 对谁都中立")
    void absoluteTeamsFollowTheContract() {
        var ally = OcEngineTeams.ALLY;
        var enemy = OcEngineTeams.ENEMY;
        var neutral = OcEngineTeams.NEUTRAL;
        assertTrue(ally.isAlly(ally));
        assertTrue(ally.isAlly(enemy), "an ally team is allied with everyone");
        assertFalse(ally.isEnemy(ally));
        assertFalse(ally.isNeutral(ally));
        assertTrue(enemy.isEnemy(ally));
        assertTrue(enemy.isEnemy(neutral), "an enemy team is hostile to every non enemy team");
        assertFalse(enemy.isEnemy(enemy));
        assertTrue(enemy.isAlly(enemy));
        assertTrue(neutral.isNeutral(ally));
        assertTrue(neutral.isNeutral(enemy));
        assertFalse(neutral.isEnemy(ally), "neutral is never hostile");
        assertTrue(neutral.isAlly(neutral));
        assertEquals(0xff00ff00, ally.getColor(), "ally green");
        assertEquals(0xffff0000, enemy.getColor(), "enemy red");
        assertEquals(0xffffffff, neutral.getColor(), "neutral white");
    }

    @Test
    @DisplayName("已取消的任务被任务系统跳过，不触发任何系统状态")
    void cancelledTasksAreSkipped() {
        OcEngine engine = OcEngineTestSupport.engine(12L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance holder = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("quitter"), dimension, 4L, 4L);
        OcEngineInventoryInstance source =
                (OcEngineInventoryInstance) holder.getInventories().get(0);
        OcEngineTransferTask task = new OcEngineTransferTask("test", 0L, source, source,
                OcEngineTestSupport.stack(OcEngineTestSupport.item("ore"), 1L));
        task.cancel();
        assertTrue(task.isCancelled());
        engine.submit(task);
        engine.tick();
        assertFalse(task.isDone(), "the cancelled transfer task never reached the logistic phase");
        assertTrue(engine.getTaskQueue().isEmpty(), "the task was dropped at drain time");
    }

    @Test
    @DisplayName("维度时钟：每个 tick 前进一格，由区块加载系统推进")
    void dimensionClockAdvancesPerTick() {
        OcEngine engine = OcEngineTestSupport.engine(7L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        long before = dimension.getTime();
        engine.tick();
        engine.tick();
        assertEquals(before + 2, dimension.getTime());
    }

    @Test
    @DisplayName("指令交接：register/cancelInstruction 经 ConcurrentLinkedQueue 在 tick 生效")
    void instructionHandoffAppliesAtTickStart() {
        OcEngine engine = OcEngineTestSupport.engine(8L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance holder = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("holder"), dimension, 4, 4);
        OcEngineInventoryInstance source =
                (OcEngineInventoryInstance) holder.getInventories().get(0);
        OcEngineInventoryInstance target =
                (OcEngineInventoryInstance) holder.getInventories().get(0);
        OcEngineLogisticInstruction instruction =
                OcEngineTestSupport.keepStocked("stock", source, target, 0L);
        engine.register(instruction);
        assertTrue(engine.getInstructions().isEmpty(), "registration waits for the tick");
        engine.tick();
        assertSame(instruction, engine.getInstructions().get("stock"));
        engine.cancelInstruction("stock");
        engine.tick();
        assertFalse(engine.getInstructions().containsKey("stock"));
    }

    @Test
    @DisplayName("非指令对象注册被拒绝，避免无名字的常驻策略进入注册表")
    void registeringAnUnnamedInstructionIsRejected() {
        OcEngine engine = OcEngineTestSupport.engine(9L);
        engine.register(new OcEngineApiInstruction() {
            @Override
            public int getLoops() {
                return 0;
            }

            @Override
            public long getIntervalTicks() {
                return 0L;
            }
        });
        assertThrows(IllegalArgumentException.class, engine::tick);
    }

    @Test
    @DisplayName("引擎已知任务基类的 run() 直接抛异常：路由责任在任务系统")
    void abstractTaskRunFailsLoudly() {
        OcEngine engine = OcEngineTestSupport.engine(11L);
        OcEngineEntityInstance holder = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("routed"), OcEngineTestSupport.dimension(engine), 2L, 2L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) holder.getInventories().get(0);
        OcEngineTransferTask task = new OcEngineTransferTask("test", 0L, bag, bag,
                OcEngineTestSupport.stack(OcEngineTestSupport.item("ore"), 1L));
        assertThrows(UnsupportedOperationException.class, task::run);
        assertEquals("", OcEngineApiEmptyTask.getInstance().toString());
    }

    @Test
    @DisplayName("两个引擎实例互不共享世界状态")
    void enginesAreIndependent() {
        OcEngine first = OcEngineTestSupport.engine(10L);
        OcEngine second = OcEngineTestSupport.engine(11L);
        assertNotSame(OcEngineTestSupport.dimension(first), OcEngineTestSupport.dimension(second));
        first.tick();
        assertEquals(1L, first.getTick());
        assertEquals(0L, second.getTick());
    }

    @Test
    @DisplayName("流式加载：移动订单下一段 waypoint 所在区块被预取载入")
    void streamingPreloadLoadsTheNextWaypointChunk() {
        OcEngine engine = OcEngineTestSupport.engine(13L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance walker = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("walker"), dimension, 4L, 4L);
        OcEngineMoveOrder move = new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 200L, 200L));
        // Hand planned route: the A* passability walk must not load the far chunk as a side
        // effect, so only the chunk loading system's prefetch can be responsible.
        move.getWaypoints().add(new OcEnginePreciseLocation(dimension, 200.5d, 200.5d));
        OcEngineOrderQueue<OcEngineApiOrder> queue =
                OcEngineOrderQueue.engine(walker.getOrderQueue());
        queue.start(move, 0L);
        assertFalse(dimension.isLoadedChunk(3L, 3L), "the far chunk starts unloaded");
        engine.tick();
        assertTrue(dimension.isLoadedChunk(3L, 3L), "the prefetch pulled the waypoint chunk in");
    }

    @Test
    @DisplayName("流式加载：攻击订单目标所在区块同样被预取")
    void streamingPreloadFetchesTheAttackTargetChunk() {
        OcEngine engine = OcEngineTestSupport.engine(14L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance attacker = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("attacker"), dimension, 4L, 4L);
        OcEngineEntityInstance prey = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("prey"));
        prey.setLocation(new OcEnginePreciseLocation(dimension, 130.5d, 130.5d)); // chunk (2,2)
        OcEngineOrderQueue<OcEngineApiOrder> queue =
                OcEngineOrderQueue.engine(attacker.getOrderQueue());
        queue.start(new OcEngineAttackOrder("test", prey), 0L);
        assertFalse(dimension.isLoadedChunk(2L, 2L), "the target chunk starts unloaded");
        engine.tick();
        assertTrue(dimension.isLoadedChunk(2L, 2L), "the attack target's chunk was prefetched");
    }

    @Test
    @DisplayName("LRU：超预算时最旧的无实体区块被摘除，有实体的区块幸存")
    void lruEvictsTheOldestEmptyChunkBeyondBudget() {
        OcEngine engine = new OcEngine(15L, 2);
        engine.init();
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineInstances.spawn(engine, OcEngineTestSupport.entity("keeper"), dimension, 4L, 4L);
        dimension.loadChunk(1L, 0L);
        dimension.loadChunk(0L, 1L);
        dimension.loadChunk(1L, 1L);
        assertEquals(4, dimension.getLoadedChunks().size());
        engine.tick();
        assertTrue(dimension.isLoadedChunk(0L, 0L), "the entity holding chunk survives");
        assertFalse(dimension.isLoadedChunk(0L, 1L), "oldest first (stamp, then x, y)");
        assertFalse(dimension.isLoadedChunk(1L, 0L));
        assertTrue(dimension.isLoadedChunk(1L, 1L), "the budget keeps the last candidate");
        assertEquals(2, dimension.getLoadedChunks().size());
    }

    @Test
    @DisplayName("LRU：预取/使用中的区块持续保鲜，陈旧区块先被逐出")
    void lruEvictsTheStaleChunkBeforeTheFreshlyUsedOne() {
        OcEngine engine = new OcEngine(16L, 3);
        engine.init();
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance walker = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("walker"), dimension, 4L, 4L);
        OcEngineMoveOrder move = new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 4L, 68L));
        move.getWaypoints().add(new OcEnginePreciseLocation(dimension, 4.5d, 68.5d)); // chunk (0,1)
        OcEngineOrderQueue<OcEngineApiOrder> queue =
                OcEngineOrderQueue.engine(walker.getOrderQueue());
        queue.start(move, 0L);
        dimension.loadChunk(1L, 0L); // stale from now on: never touched by a system again
        engine.tick();
        dimension.loadChunk(1L, 1L); // filler to push the total over the budget
        assertEquals(4, dimension.getLoadedChunks().size());
        engine.tick();
        assertFalse(dimension.isLoadedChunk(1L, 0L), "the stale chunk ages out first");
        assertTrue(dimension.isLoadedChunk(0L, 1L),
                "the prefetched waypoint chunk stays fresh (x/y order alone would evict it)");
        assertTrue(dimension.isLoadedChunk(1L, 1L), "the filler was loaded later than the stale one");
        assertTrue(dimension.isLoadedChunk(0L, 0L), "the entity holding chunk survives");
        assertEquals(3, dimension.getLoadedChunks().size());
    }

    @Test
    @DisplayName("LRU：预算内不逐出任何区块")
    void lruKeepsEverythingInsideTheBudget() {
        OcEngine engine = new OcEngine(17L, 8);
        engine.init();
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        dimension.loadChunk(1L, 0L);
        dimension.loadChunk(0L, 1L);
        engine.tick();
        engine.tick();
        assertTrue(dimension.isLoadedChunk(1L, 0L));
        assertTrue(dimension.isLoadedChunk(0L, 1L));
        assertEquals(3, dimension.getLoadedChunks().size());
    }

    @Test
    @DisplayName("maxLoadedChunks：默认 256，预算构造器可显式设置，单参构造器委托默认值")
    void maxLoadedChunksBudgetWiring() {
        assertEquals(256, OcEngine.DEFAULT_MAX_LOADED_CHUNKS);
        OcEngine defaultEngine = new OcEngine(18L);
        assertEquals(OcEngine.DEFAULT_MAX_LOADED_CHUNKS, defaultEngine.getMaxLoadedChunks());
        OcEngine tight = new OcEngine(18L, 4);
        assertEquals(4, tight.getMaxLoadedChunks());
    }
}
