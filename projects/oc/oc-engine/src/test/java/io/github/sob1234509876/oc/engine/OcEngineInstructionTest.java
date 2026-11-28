package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.instruction.OcEngineInstructionSystem;
import io.github.sob1234509876.oc.engine.instruction.OcEngineLogisticInstruction;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.googology.Natural;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The standing instruction system: KEEP_STOCKED watermark semantics, TRANSFER self unregistration,
 * cancellation by name and the item tag filters. One behaviour group per @Test.
 */
class OcEngineInstructionTest {

    /** A source inventory with {@code oreCount} ore and {@code woodCount} wood items. */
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
            OcEngineInventoryAccess.put(source, ore, Natural.of(oreCount));
        }
        if (woodCount > 0) {
            OcEngineInventoryAccess.put(source, wood, Natural.of(woodCount));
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
        assertEquals(Natural.of(5L), task.getStack().getAmount());
        assertEquals(1, instructionSystem(engine).inFlightCount("stock-ore"));

        // Tick 2: the task system routes it, the logistic phase executes it.
        engine.tick();
        assertTrue(task.isDone());
        assertEquals(Natural.of(5L), OcEngineInventoryAccess.amountOf(pair.target(), "ore"));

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
        assertEquals(Natural.of(4L), OcEngineInventoryAccess.amountOf(pair.target(), "ore"));

        OcEngineInventoryAccess.take(pair.target(), "ore", Natural.of(3L));
        engine.tick();
        OcEngineTransferTask task = findIssuedTask(engine, "stock");
        assertNotNull(task, "the drop below the watermark triggers a replenishment");
        assertEquals(Natural.of(3L), task.getStack().getAmount());
        engine.tick();
        assertEquals(Natural.of(4L), OcEngineInventoryAccess.amountOf(pair.target(), "ore"));
    }

    @Test
    @DisplayName("TRANSFER：发一次总量转移，完成后自注销（注册表条目消失）")
    void transferUnregistersItselfOnCompletion() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        Pair pair = pair(engine, 10L, 0L);
        engine.register(OcEngineTestSupport.transfer("one-shot", pair.source(), pair.target(), 4L));

        engine.tick();
        OcEngineTransferTask task = findIssuedTask(engine, "one-shot");
        assertNotNull(task);
        assertEquals(Natural.of(4L), task.getStack().getAmount());
        assertNotNull(engine.getInstructions().get("one-shot"), "still registered while in flight");

        engine.tick();
        assertTrue(task.isDone());
        assertEquals(Natural.of(4L), OcEngineInventoryAccess.amountOf(pair.target(), "ore"));

        engine.tick();
        assertNull(engine.getInstructions().get("one-shot"), "the entry removed itself");
        assertTrue(engine.getTaskQueue().isEmpty(), "and nothing is issued again");
    }

    @Test
    @DisplayName("cancelInstruction 后停发")
    void cancellationStopsTheInstruction() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        Pair pair = pair(engine, 10L, 0L);
        engine.register(OcEngineTestSupport.keepStocked("cancel-me", pair.source(), pair.target(), 6L));
        engine.tick();
        engine.tick();
        assertEquals(Natural.of(6L), OcEngineInventoryAccess.amountOf(pair.target(), "ore"));

        OcEngineInventoryAccess.take(pair.target(), "ore", Natural.of(6L));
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
        OcEngineInventoryAccess.put(source, ore, Natural.of(5L));
        OcEngineInventoryAccess.put(source, wood, Natural.of(5L));

        OcEngineLogisticInstruction whitelisted =
                OcEngineTestSupport.keepStocked("metals-only", source, target, 3L);
        whitelisted.getItemWhiteList().add(metal);
        engine.register(whitelisted);
        engine.tick();
        OcEngineTransferTask task = findIssuedTask(engine, "metals-only");
        assertNotNull(task);
        assertEquals("ore", task.getStack().getType().getName(),
                "the white list selects only the metal item");
        assertEquals(Natural.of(3L), task.getStack().getAmount());

        engine.getInstructions().clear();
        engine.getTaskQueue().clear();
        OcEngineInstructionSystem system = instructionSystem(engine);

        // Black list on the same pair, target emptied again: only ore survives the filter.
        OcEngineInventoryAccess.take(target, "ore", Natural.BEYOND);
        OcEngineLogisticInstruction blacklisted =
                OcEngineTestSupport.keepStocked("no-wood", source, target, 2L);
        blacklisted.getItemBlackList().add(organic);
        engine.register(blacklisted);
        engine.tick();
        OcEngineTransferTask filtered = findIssuedTask(engine, "no-wood");
        assertNotNull(filtered, "the ore still passes the black list");
        assertEquals("ore", filtered.getStack().getType().getName(), "wood is blacklisted");
        assertTrue(system.itemMatches(ore, blacklisted.getItemWhiteList(),
                blacklisted.getItemBlackList()));
        assertFalse(system.itemMatches(wood, blacklisted.getItemWhiteList(),
                blacklisted.getItemBlackList()));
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
