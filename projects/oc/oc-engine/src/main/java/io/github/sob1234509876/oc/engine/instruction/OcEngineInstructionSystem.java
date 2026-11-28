package io.github.sob1234509876.oc.engine.instruction;

import io.github.sob1234509876.oc.engine.api.OcEngineApiRegistry;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstruction;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstructionMode;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiLogisticInstruction;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.sim.OcEngineSimulationSystem;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Phase 900: the standing instruction system. Every registered instruction is evaluated once per
 * tick and auto-issues concrete transfer tasks on its behalf — callers never schedule those tasks
 * themselves. The two lifecycle modes of {@link OcEngineApiInstructionMode}:
 *
 * <ul>
 *   <li><b>KEEP_STOCKED</b>: for every item kind the source can supply and the filters allow, the
 *       target's stock plus this instruction's in-flight transfers must stay at {@code amount};
 *       below the watermark a replenishing transfer is issued. The instruction stays registered
 *       until cancelled by name.</li>
 *   <li><b>TRANSFER</b>: one task for the full amount is issued; once the logistic system marks it
 *       done, the instruction unregisters itself from the instruction registry.</li>
 * </ul>
 *
 * <p>Every auto-issued task carries the instruction name as its issuer marker, so work the engine
 * schedules on the instruction's behalf stays traceable back to the instruction that caused it.
 */
public final class OcEngineInstructionSystem implements OcEngineSimulationSystem {

    /** In-flight transfers per instruction name, in issue order; done tasks are pruned lazily. */
    @NonNull
    private final Map<String, List<OcEngineTransferTask>> inFlight = new LinkedHashMap<>();

    @Override
    public @NonNull String name() {
        return "instructions";
    }

    @Override
    public int order() {
        return 900;
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        var instructions = engine.getInstructions();
        // Snapshot: a TRANSFER instruction unregisters itself mid loop, and removal from inside the
        // entry set iteration would be a concurrent modification.
        for (Map.Entry<String, OcEngineApiInstruction> entry : List.copyOf(instructions.entrySet())) {
            if (entry.getValue() instanceof OcEngineApiLogisticInstruction logistic) {
                evaluate(engine, instructions, entry.getKey(), logistic);
            }
        }
    }

    private void evaluate(@NonNull OcEngine engine,
            @NonNull OcEngineApiRegistry<OcEngineApiInstruction> instructions,
            @NonNull String key, @NonNull OcEngineApiLogisticInstruction instruction) {
        List<OcEngineTransferTask> tracked = inFlight.computeIfAbsent(key, ignored -> new ArrayList<>());
        boolean hadOutstanding = !tracked.isEmpty();
        List<OcEngineTransferTask> outstanding = pruneDone(tracked);
        if (instruction.getMode() == OcEngineApiInstructionMode.TRANSFER) {
            if (hadOutstanding && outstanding.isEmpty()) {
                // The issued transfer completed: self unregistration, the registry entry disappears
                // by itself, exactly the lifecycle contract of the TRANSFER mode.
                instructions.remove(key);
                inFlight.remove(key);
                return;
            }
            evaluateTransfer(engine, instructions, key, instruction, outstanding);
            return;
        }
        evaluateKeepStocked(engine, instruction, outstanding);
    }

    /**
     * TRANSFER: issue the full amount once; when the issued task comes back done, remove the
     * instruction from the registry (self unregistration, the entry disappears by itself). A zero
     * amount completes immediately; a source without a matching item kind waits until one appears.
     */
    private void evaluateTransfer(@NonNull OcEngine engine,
            @NonNull OcEngineApiRegistry<OcEngineApiInstruction> instructions,
            @NonNull String key, @NonNull OcEngineApiLogisticInstruction instruction,
            @NonNull List<OcEngineTransferTask> outstanding) {
        if (OcEngineAmounts.natural(instruction.getAmount()).isZero()) {
            instructions.remove(key);
            return;
        }
        if (!outstanding.isEmpty()) {
            return;
        }
        var item = firstMatchingItem(instruction);
        if (item == null) {
            return;
        }
        OcEngineTransferTask issued = issue(engine, instruction, item,
                OcEngineAmounts.natural(instruction.getAmount()));
        if (issued != null) {
            outstanding.add(issued);
        }
    }

    /**
     * KEEP_STOCKED: per item kind the source supplies and the filters allow, keep target stock plus
     * in-flight at the watermark; below it, replenish with up to what the source currently holds.
     */
    private void evaluateKeepStocked(@NonNull OcEngine engine,
            @NonNull OcEngineApiLogisticInstruction instruction,
            @NonNull List<OcEngineTransferTask> outstanding) {
        // Distinct item kinds of the source, in inventory order, that pass the filter.
        List<OcEngineApiItem> kinds = new ArrayList<>();
        for (var stack : instruction.getSource().getItems()) {
            var item = stack.getType();
            if (itemMatches(item, instruction.getItemWhiteList(), instruction.getItemBlackList())
                    && kinds.stream().noneMatch(known -> known.getName().equals(item.getName()))) {
                kinds.add(item);
            }
        }
        for (var item : kinds) {
            Natural targetStock = OcEngineInventoryAccess.amountOf(instruction.getTarget(),
                    item.getName());
            Natural pending = Natural.ZERO;
            for (OcEngineTransferTask task : outstanding) {
                if (task.getStack().getType().getName().equals(item.getName())) {
                    pending = pending.add(OcEngineAmounts.natural(task.getStack().getAmount()));
                }
            }
            Natural needed = OcEngineAmounts.subtractClamped(instruction.getAmount(),
                    targetStock.add(pending));
            if (needed.isZero()) {
                continue;
            }
            Natural available = OcEngineInventoryAccess.amountOf(instruction.getSource(),
                    item.getName());
            Natural take = needed.min(available);
            if (take.isZero()) {
                continue;
            }
            OcEngineTransferTask issued = issue(engine, instruction, item, take);
            if (issued != null) {
                outstanding.add(issued);
            }
        }
    }

    /**
     * Issues one transfer task with the instruction name as issuer; null for a zero amount. The
     * instruction's inventories are API typed, so the engine content cast below is the seam where
     * foreign implementations fail loudly instead of silently corrupting engine state.
     */
    private OcEngineTransferTask issue(@NonNull OcEngine engine,
            @NonNull OcEngineApiLogisticInstruction instruction,
            @NonNull OcEngineApiItem item, @NonNull Natural amount) {
        if (amount.isZero()) {
            return null;
        }
        OcEngineTransferTask task = new OcEngineTransferTask(instruction.getName(), engine.getTick(),
                (OcEngineInventoryInstance) instruction.getSource(),
                (OcEngineInventoryInstance) instruction.getTarget(),
                OcEngineItemStack.of((OcEngineItem) item, amount));
        engine.getTaskQueue().offer(task);
        return task;
    }

    /**
     * The first source item kind that passes the filters, in inventory order; null when the source
     * holds nothing the instruction may move.
     */
    private OcEngineApiItem firstMatchingItem(
            @NonNull OcEngineApiLogisticInstruction instruction) {
        for (var stack : instruction.getSource().getItems()) {
            var item = stack.getType();
            if (itemMatches(item, instruction.getItemWhiteList(), instruction.getItemBlackList())) {
                return item;
            }
        }
        return null;
    }

    @NonNull
    private List<OcEngineTransferTask> pruneDone(@NonNull List<OcEngineTransferTask> outstanding) {
        List<OcEngineTransferTask> live = new ArrayList<>(outstanding.size());
        for (OcEngineTransferTask task : outstanding) {
            if (!task.isDone()) {
                live.add(task);
            }
        }
        outstanding.clear();
        outstanding.addAll(live);
        return outstanding;
    }

    /**
     * Item eligibility by tag name: an empty white list allows everything; a black listed tag
     * rejects the item; otherwise the item needs at least one whitelisted tag.
     */
    public static boolean itemMatches(@NonNull OcEngineApiItem item,
            @NonNull Iterable<OcEngineApiItemTag> whiteList,
            @NonNull Iterable<OcEngineApiItemTag> blackList) {
        List<String> tagNames = new ArrayList<>();
        for (var tag : item.getTags()) {
            tagNames.add(tag.getName());
        }
        for (var black : blackList) {
            if (tagNames.contains(black.getName())) {
                return false;
            }
        }
        boolean whiteEmpty = !whiteList.iterator().hasNext();
        if (whiteEmpty) {
            return true;
        }
        for (var white : whiteList) {
            if (tagNames.contains(white.getName())) {
                return true;
            }
        }
        return false;
    }

    /** Exposed for diagnostics: the live in-flight task count of one instruction. */
    public int inFlightCount(@NonNull String instructionName) {
        List<OcEngineTransferTask> outstanding = inFlight.get(instructionName);
        return outstanding == null ? 0 : pruneDone(outstanding).size();
    }
}
