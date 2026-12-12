package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

// The core promise of the engine: the same seed and the same order/task script produce byte
// identical world snapshots.
class OcEngineDeterminismTest {

    // One scripted run: two spawned entities, one move order each, one transfer, then 25 ticks.
    // All content creation times are fixed at zero, so every observable byte is a function of the
    // seed.
    private String scriptedRun(long seed) {
        OcEngine engine = new OcEngine(seed);
        engine.init();
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);

        OcEngineEntity type = OcEngineTestSupport.entity("soldier");
        type.setMaxSpeed(1.0d);
        OcEngineEntityInstance walker = OcEngineInstances.spawn(engine, type, dimension, 4L, 4L);
        OcEngineEntityInstance hauler = OcEngineInstances.spawn(engine, type, dimension, 6L, 7L);
        var ore = OcEngineTestSupport.item("ore");
        OcEngineInventoryAccess.put(walker.getInventories().get(0), ore, OcEngineAmounts.natural(9L));

        walker.getOrderQueue().offer(new OcEngineMoveOrder("script",
                new OcEngineLocation(dimension, 14L, 9L)));
        engine.submit(new OcEngineTransferTask("script", 0L,
                (OcEngineInventoryInstance) walker.getInventories().get(0),
                (OcEngineInventoryInstance) hauler.getInventories().get(0),
                OcEngineItemStack.of(ore, OcEngineAmounts.natural(3L))));
        hauler.getOrderQueue().offer(new OcEngineMoveOrder("script",
                new OcEngineLocation(dimension, 12L, 12L)));

        for (int i = 0; i < 25; i++) {
            engine.tick();
        }
        // The terrain fingerprint: the recalibrated land heavy thresholds keep the scripted walk
        // inside the open band around the origin, so the entity snapshot alone no longer probes
        // the noise field — the generated tiles themselves join the observable signature.
        long terrain = 0L;
        for (int y = -64; y < 64; y++) {
            for (int x = -64; x < 64; x++) {
                terrain = terrain * 31 + dimension.getGenerator().tileFor(x, y).getNameKey().hashCode();
            }
        }
        return engine.snapshot().stream().map(Object::toString).collect(Collectors.joining("\n"))
                + "|tick=" + engine.getTick()
                + "|walker=" + walker.getLocation().getX() + "," + walker.getLocation().getY()
                + "|haulerOre=" + OcEngineInventoryAccess.amountOf(
                        hauler.getInventories().get(0), "ore")
                + "|terrain=" + terrain;
    }

    @Test
    @DisplayName("确定性：同种子同任务序列跑两遍，最终快照逐字节相等")
    void sameSeedSameScriptProducesIdenticalSnapshots() {
        assertEquals(scriptedRun(42L), scriptedRun(42L));
    }

    @Test
    @DisplayName("确定性：同脚本不同种子产生不同世界（种子化噪声生效）")
    void differentSeedsDiverge() {
        // Hundreds of tiles sample the hash field over the scripted area, so two different seeds
        // agreeing on every tile would require a hash collision of a completely different order.
        String seedA = scriptedRun(1L);
        String seedB = scriptedRun(2L);
        assertEquals(seedA, scriptedRun(1L), "and each run is still self consistent");
        assertNotEquals(seedA, seedB, "the world seed must shape the generated world");
    }

    @Test
    @DisplayName("确定性：指令驱动的补给同样可重放")
    void instructionDrivenRunsReplay() {
        String first = instructionRun(9L);
        assertEquals(first, instructionRun(9L));
    }

    private String instructionRun(long seed) {
        OcEngine engine = new OcEngine(seed);
        engine.init();
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntity type = OcEngineTestSupport.entity("keeper");
        OcEngineEntityInstance from = OcEngineInstances.spawn(engine, type, dimension, 4L, 4L);
        OcEngineEntityInstance to = OcEngineInstances.spawn(engine, type, dimension, 8L, 4L);
        var ore = OcEngineTestSupport.item("ore");
        OcEngineInventoryAccess.put(from.getInventories().get(0), ore, OcEngineAmounts.natural(8L));
        engine.register(OcEngineTestSupport.keepStocked("replay-stock",
                (OcEngineInventoryInstance) from.getInventories().get(0),
                (OcEngineInventoryInstance) to.getInventories().get(0), 5L));
        for (int i = 0; i < 6; i++) {
            engine.tick();
        }
        return engine.snapshot().stream().map(Object::toString).collect(Collectors.joining("\n"))
                + "|targetOre=" + OcEngineInventoryAccess.amountOf(to.getInventories().get(0), "ore");
    }
}
