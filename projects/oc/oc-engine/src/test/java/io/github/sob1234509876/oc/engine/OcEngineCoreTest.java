package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.instruction.OcEngineLogisticInstruction;
import io.github.sob1234509876.oc.engine.api.OcEngineApiRegistry;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstruction;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiEmptyTask;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.task.OcEngineMoveTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Engine lifecycle: init contract, registry access, task handoff routing, chunk contract and the
 * dimension clock. One behaviour group per @Test.
 */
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
        assertEquals("clear", engine.dimensions().get(0).getWeather().getName());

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
        assertEquals(1, engine.registryOf(OcEngineApiEntity.class).size());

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
        OcEngineApiTask foreign = () -> ran.set(true);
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
    @DisplayName("区块契约：loadChunk 幂等、64x64、setTile/getTile、越界抛异常")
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
        first.setTile(5, 7, tile);
        assertSame(tile, first.getTile(5, 7));
        assertTrue(tile.getTexture().isEmpty(), "tiles carry no texture by default");
        var instruction = assertInstanceOf(OcEngineApiSingleColorRenderInstruction.class,
                tile.getRender().getInstruction(0d, 0d, null));
        assertEquals(OcEngineApiSingleColorRenderInstruction.TYPE, instruction.getType());
        assertEquals("#7a5230", instruction.getColor());
        assertSame(tile.getRender(), tile.getRender(), "the per color render is shared");
        assertThrows(IndexOutOfBoundsException.class, () -> first.getTile(64, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> first.setTile(-1, 0, tile));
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
        });
        assertThrows(IllegalArgumentException.class, engine::tick);
    }

    @Test
    @DisplayName("引擎已知任务基类的 run() 直接抛异常：路由责任在任务系统")
    void abstractTaskRunFailsLoudly() {
        OcEngine engine = OcEngineTestSupport.engine(11L);
        OcEngineEntityInstance walker = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("routed"), OcEngineTestSupport.dimension(engine), 2L, 2L);
        OcEngineMoveTask task = new OcEngineMoveTask("test", 0L, walker, 5d, 5d);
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
}
