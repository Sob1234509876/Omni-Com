package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.instruction.OcEngineInstructionSystem;
import io.github.sob1234509876.oc.engine.instruction.OcEngineLogisticInstruction;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The standing instruction system: KEEP_STOCKED watermark semantics, TRANSFER self unregistration,
// cancellation by name and the item tag filters. One behaviour group per @Test.
class OcEngineInstructionTest {

    // A source inventory with oreCount ore and woodCount wood items.
    private record Pair(OcEngineEntityInstance from, OcEngineEntityInstance to,
            OcEngineInventoryInstance source, OcEngineInventoryInstance target) {
    }

    private static Pair pair(OcEngine engine, long oreCount, long woodCount) {
        OcEngineEntityInstance from = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("store"), OcEngineTestSupport.dimension(engine), 4L, 4L);
        OcEngineEntityInstance to = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("demand"), OcEngineTestSupport.dimension(engine), 8L, 8L);
        OcEngineInventoryInstance source = (OcEngineInventoryInstance) from.getInventories().get(0);
        OcEngineInventoryInstance target = (OcEngineInventoryInstance) to.getInventories().get(0);
        var ore = OcEngineTestSupport.item("ore");
        var wood = OcEngineTestSupport.item("wood");
        if (oreCount > 0) {
            OcEngineInventoryAccess.put(source, ore, OcEngineAmounts.natural(oreCount));
        }
        if (woodCount > 0) {
            OcEngineInventoryAccess.put(source, wood, OcEngineAmounts.natural(woodCount));
        }
        return new Pair(from, to, source, target);
    }

    @Test
    @DisplayName("KEEP_STOCKED：低于水位发补货 TransferTask，补满后停发且指令仍在注册表")
    void keepStockedIssuesUntilTheWatermark() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        Pair pair = pair(engine, 10L, 0L);
        OcEngineLogisticInstruction instruction =
                OcEngineTestSupport.keepStocked("stock-ore", pair.source(), pair.target(), 5L);
        engine.register(instruction);

        // Tick 1: the instruction system issues one transfer of 5 ore.
        engine.tick();
        OcEngineTransferTask task = findIssuedTask(engine, "stock-ore");
        assertNotNull(task);
        OcEngineTestSupport.assertAmount(5L, task.getStack().getAmount());
        assertEquals(1, instructionSystem(engine).inFlightCount("stock-ore"));

        // Tick 2: the task system routes it, the logistic phase executes it.
        engine.tick();
        assertTrue(task.isDone());
        OcEngineTestSupport.assertAmount(5L, OcEngineInventoryAccess.amountOf(pair.target(), "ore"));

        // Tick 3: the watermark is satisfied, no further task is issued.
        engine.tick();
        assertEquals(0, instructionSystem(engine).inFlightCount("stock-ore"));
        assertTrue(engine.getTaskQueue().isEmpty());
        assertNotNull(engine.getInstructions().get("stock-ore"),
                "KEEP_STOCKED stays registered until cancelled");
    }

    @Test
    @DisplayName("KEEP_STOCKED 被消耗后再次补货：目标库存回落会触发下一轮补给")
    void keepStockedReissuesWhenStockDrops() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        Pair pair = pair(engine, 10L, 0L);
        engine.register(OcEngineTestSupport.keepStocked("stock", pair.source(), pair.target(), 4L));
        engine.tick();
        engine.tick();
        OcEngineTestSupport.assertAmount(4L, OcEngineInventoryAccess.amountOf(pair.target(), "ore"));

        OcEngineInventoryAccess.take(pair.target(), "ore", OcEngineAmounts.natural(3L));
        engine.tick();
        OcEngineTransferTask task = findIssuedTask(engine, "stock");
        assertNotNull(task, "the drop below the watermark triggers a replenishment");
        OcEngineTestSupport.assertAmount(3L, task.getStack().getAmount());
        engine.tick();
        OcEngineTestSupport.assertAmount(4L, OcEngineInventoryAccess.amountOf(pair.target(), "ore"));
    }

    @Test
    @DisplayName("TRANSFER loops=1：发一次总量转移，一轮完成后自注销（注册表条目消失）")
    void transferUnregistersItselfOnCompletion() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        Pair pair = pair(engine, 10L, 0L);
        engine.register(OcEngineTestSupport.transfer("one-shot", pair.source(), pair.target(),
                4L, 1, 0L));

        engine.tick();
        OcEngineTransferTask task = findIssuedTask(engine, "one-shot");
        assertNotNull(task);
        OcEngineTestSupport.assertAmount(4L, task.getStack().getAmount());
        assertNotNull(engine.getInstructions().get("one-shot"), "still registered while in flight");

        engine.tick();
        assertTrue(task.isDone());
        OcEngineTestSupport.assertAmount(4L, OcEngineInventoryAccess.amountOf(pair.target(), "ore"));

        engine.tick();
        assertNull(engine.getInstructions().get("one-shot"), "the entry removed itself");
        assertTrue(engine.getTaskQueue().isEmpty(), "and nothing is issued again");
    }

    @Test
    @DisplayName("速率限制：interval=5 时 5 tick 内不重复派发，第 6 tick 才派发下一轮")
    void intervalThrottlesDispatchUntilElapsed() {
        OcEngine engine = OcEngineTestSupport.engine(6L);
        Pair pair = pair(engine, 20L, 0L);
        engine.register(OcEngineTestSupport.transfer("throttled", pair.source(), pair.target(),
                2L, 0, 5L));

        engine.tick(); // engine tick 0: first dispatch opens the rate window
        OcEngineTransferTask task = findIssuedTask(engine, "throttled");
        assertNotNull(task);
        engine.tick(); // engine tick 1: routed and executed
        OcEngineTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(pair.target(), "ore"));

        // Engine ticks 2..4: the window is still open, the whole evaluation is skipped.
        engine.tick();
        engine.tick();
        engine.tick();
        assertTrue(engine.getTaskQueue().isEmpty(), "no re-dispatch inside the interval");
        OcEngineTestSupport.assertAmount(18L, OcEngineInventoryAccess.amountOf(pair.source(), "ore"));

        engine.tick(); // engine tick 5: window elapsed, the second round dispatches
        OcEngineTransferTask again = findIssuedTask(engine, "throttled");
        assertNotNull(again, "the sixth tick dispatches again");
        assertNotSame(task, again, "a fresh task, not the consumed first one");
    }

    @Test
    @DisplayName("循环：loops=2 的 TRANSFER 跑满两轮后自注销")
    void transferRunsTwoRoundsThenUnregisters() {
        OcEngine engine = OcEngineTestSupport.engine(7L);
        Pair pair = pair(engine, 10L, 0L);
        engine.register(OcEngineTestSupport.transfer("twice", pair.source(), pair.target(),
                3L, 2, 0L));

        engine.tick(); // round 1 dispatch
        OcEngineTransferTask first = findIssuedTask(engine, "twice");
        assertNotNull(first);
        engine.tick(); // executed; the instruction phase counts round 1 (1/2) and re-dispatches
        OcEngineTransferTask second = findIssuedTask(engine, "twice");
        assertNotNull(second, "loops=2 re-dispatches after round 1");
        assertNotSame(first, second, "a fresh round 2 task, not the consumed first one");
        engine.tick(); // round 2 executed and counted (2/2): self unregistration
        assertNull(engine.getInstructions().get("twice"), "two rounds reached, the entry removed itself");
        OcEngineTestSupport.assertAmount(6L, OcEngineInventoryAccess.amountOf(pair.target(), "ore"));
        OcEngineTestSupport.assertAmount(4L, OcEngineInventoryAccess.amountOf(pair.source(), "ore"));
        assertTrue(engine.getTaskQueue().isEmpty(), "and nothing is issued again");
    }

    @Test
    @DisplayName("循环：KEEP_STOCKED loops=1 补满到位即自注销")
    void keepStockedLoopsOneUnregistersWhenStocked() {
        OcEngine engine = OcEngineTestSupport.engine(8L);
        Pair pair = pair(engine, 10L, 0L);
        engine.register(OcEngineTestSupport.keepStocked("once", pair.source(), pair.target(),
                4L, 1, 0L));

        engine.tick(); // replenishment dispatch
        assertNotNull(findIssuedTask(engine, "once"));
        engine.tick(); // executed: the watermark holds
        engine.tick(); // the arrival counts as the one allowed round: self unregistration
        assertNull(engine.getInstructions().get("once"), "stocked and done, the entry removed itself");
        OcEngineTestSupport.assertAmount(4L, OcEngineInventoryAccess.amountOf(pair.target(), "ore"));
        assertTrue(engine.getTaskQueue().isEmpty());
    }

    @Test
    @DisplayName("叠加：loops=2 且 interval=3，两轮按间隔跑完后自注销")
    void intervalAndLoopsCompose() {
        OcEngine engine = OcEngineTestSupport.engine(9L);
        Pair pair = pair(engine, 10L, 0L);
        engine.register(OcEngineTestSupport.transfer("paced", pair.source(), pair.target(),
                2L, 2, 3L));

        engine.tick(); // engine tick 0: round 1 dispatch stamps the window
        assertNotNull(findIssuedTask(engine, "paced"));
        engine.tick(); // executed
        engine.tick(); // engine tick 2: 2 < 3, the whole evaluation (round counting) skips
        engine.tick(); // engine tick 3: window elapsed, round 1 counted, round 2 dispatches
        assertNotNull(findIssuedTask(engine, "paced"), "round 2 dispatches after the interval");
        engine.tick(); // executed
        engine.tick(); // engine tick 5: 2 < 3, skip
        engine.tick(); // engine tick 6: window elapsed, round 2 counted (2/2): unregistered
        assertNull(engine.getInstructions().get("paced"));
        OcEngineTestSupport.assertAmount(4L, OcEngineInventoryAccess.amountOf(pair.target(), "ore"));
    }

    @Test
    @DisplayName("cancelInstruction 后停发")
    void cancellationStopsTheInstruction() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        Pair pair = pair(engine, 10L, 0L);
        engine.register(OcEngineTestSupport.keepStocked("cancel-me", pair.source(), pair.target(), 6L));
        engine.tick();
        engine.tick();
        OcEngineTestSupport.assertAmount(6L, OcEngineInventoryAccess.amountOf(pair.target(), "ore"));

        OcEngineInventoryAccess.take(pair.target(), "ore", OcEngineAmounts.natural(6L));
        engine.cancelInstruction("cancel-me");
        engine.tick();
        assertTrue(engine.getInstructions().isEmpty(), "cancelled before this tick's evaluation");
        assertTrue(engine.getTaskQueue().isEmpty(), "nothing issued for the cancelled name");
    }

    @Test
    @DisplayName("白名单为空放行全部，白名单按 tag 名匹配，黑名单否决")
    void whiteAndBlackListsFilterByTagName() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        var metal = OcEngineTestSupport.itemTag("metal");
        var organic = OcEngineTestSupport.itemTag("organic");
        var ore = OcEngineTestSupport.item("ore", metal);
        var wood = OcEngineTestSupport.item("wood", organic);
        OcEngineEntityInstance from = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("store"), OcEngineTestSupport.dimension(engine), 4L, 4L);
        OcEngineEntityInstance to = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("demand"), OcEngineTestSupport.dimension(engine), 8L, 8L);
        OcEngineInventoryInstance source = (OcEngineInventoryInstance) from.getInventories().get(0);
        OcEngineInventoryInstance target = (OcEngineInventoryInstance) to.getInventories().get(0);
        OcEngineInventoryAccess.put(source, ore, OcEngineAmounts.natural(5L));
        OcEngineInventoryAccess.put(source, wood, OcEngineAmounts.natural(5L));

        OcEngineLogisticInstruction whitelisted =
                OcEngineTestSupport.keepStocked("metals-only", source, target, 3L);
        whitelisted.getEntityWhiteList().add(metal);
        engine.register(whitelisted);
        engine.tick();
        OcEngineTransferTask task = findIssuedTask(engine, "metals-only");
        assertNotNull(task);
        assertEquals("ore", task.getStack().getType().getNameKey(),
                "the white list selects only the metal item");
        OcEngineTestSupport.assertAmount(3L, task.getStack().getAmount());

        engine.getInstructions().clear();
        engine.getTaskQueue().clear();
        OcEngineInstructionSystem system = instructionSystem(engine);

        // Black list on the same pair, target emptied again: only ore survives the filter.
        OcEngineInventoryAccess.take(target, "ore", OcEngineAmounts.BEYOND);
        OcEngineLogisticInstruction blacklisted =
                OcEngineTestSupport.keepStocked("no-wood", source, target, 2L);
        blacklisted.getEntityBlackList().add(organic);
        engine.register(blacklisted);
        engine.tick();
        OcEngineTransferTask filtered = findIssuedTask(engine, "no-wood");
        assertNotNull(filtered, "the ore still passes the black list");
        assertEquals("ore", filtered.getStack().getType().getNameKey(), "wood is blacklisted");
        assertTrue(OcEngineInstructionSystem.itemMatches(ore, blacklisted.getEntityWhiteList(),
                blacklisted.getEntityBlackList()));
        assertFalse(OcEngineInstructionSystem.itemMatches(wood, blacklisted.getEntityWhiteList(),
                blacklisted.getEntityBlackList()));
        // Silence the unused warning path: the instruction system reference is the diagnostics seam.
        assertTrue(system.inFlightCount("no-wood") >= 0);
    }

    private static OcEngineTransferTask findIssuedTask(OcEngine engine, String issuer) {
        for (Object candidate : engine.getTaskQueue()) {
            if (candidate instanceof OcEngineTransferTask task && task.getIssuer().equals(issuer)) {
                return task;
            }
        }
        return null;
    }

    private static OcEngineInstructionSystem instructionSystem(OcEngine engine) {
        return (OcEngineInstructionSystem) engine.getPipeline().getSystems().stream()
                .filter(system -> system.name().equals("instructions"))
                .findFirst()
                .orElseThrow();
    }
}
