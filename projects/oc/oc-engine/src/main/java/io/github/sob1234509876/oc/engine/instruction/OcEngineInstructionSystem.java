package io.github.sob1234509876.oc.engine.instruction;

import io.github.sob1234509876.oc.engine.api.OcEngineApiRegistry;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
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
 * Last in the pipeline: the standing instruction system. Every registered instruction is evaluated
 * once per tick and auto-issues concrete transfer tasks on its behalf — callers never schedule
 * those tasks themselves. The two lifecycle modes of {@link OcEngineApiInstructionMode}, both now
 * looping over {@link OcEngineApiInstruction#getLoops() rounds}:
 *
 * <ul>
 *   <li><b>KEEP_STOCKED</b>: for every item kind the source can supply and the filters allow, the
 *       target's stock plus this instruction's in-flight transfers must stay at {@code amount};
 *       below the watermark a replenishing transfer is issued. A round is counted when the last
 *       replenishment arrived (the watermark holds again with nothing in flight); after
 *       {@code loops} rounds (non zero) the instruction removes itself from the registry, with
 *       {@code loops == 0} it stays registered until cancelled by name.</li>
 *   <li><b>TRANSFER</b>: one task for the full amount per round; when the issued task comes back
 *       done, the round counts and — loops permitting — the next round dispatches back to back.
 *       {@code loops == 0} repeats forever, a reached loop count unregisters the instruction.</li>
 * </ul>
 *
 * <p>Rate limiting: {@link OcEngineApiInstruction#getIntervalTicks()} is the minimum tick distance
 * between two real dispatches. While the window is open the whole evaluation is skipped — a pure
 * check never consumes the rate window, only an actual dispatch stamps {@code lastIssuedTick}
 * (network rate limit semantics). The loop/rate bookkeeping lives in engine memory keyed by
 * instruction name: a restart forgets the counters and every instruction starts a fresh lifecycle —
 * persisting and restoring them is the server batch's extension.
 *
 * <p>Every auto-issued task carries the instruction name as its issuer marker, so work the engine
 * schedules on the instruction's behalf stays traceable back to the instruction that caused it.
 */
public final class OcEngineInstructionSystem implements OcEngineSimulationSystem {

    /** Per instruction loop and rate bookkeeping, keyed by instruction name. */
    private static final class LoopState {

        /** Last tick a task was actually dispatched for this instruction; {@code -1} = never. */
        private long lastIssuedTick = -1L;

        /** Completed dispatch-to-completion rounds. */
        private int completedLoops;

        /** KEEP_STOCKED only: a replenishment is in flight, waiting to count as a round. */
        private boolean roundActive;
    }

    /** In-flight transfers per instruction name, in issue order; done tasks are pruned lazily. */
    @NonNull
    private final Map<String, List<OcEngineTransferTask>> inFlight = new LinkedHashMap<>();

    /**
     * Loop and rate bookkeeping per instruction name, engine memory only: a restart clears it and
     * every instruction starts a fresh lifecycle (the registry is rebuilt by the caller anyway).
     */
    @NonNull
    private final Map<String, LoopState> loopStates = new LinkedHashMap<>();

    @Override
    public @NonNull String name() {
        return "instructions";
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        var instructions = engine.getInstructions();
        // Snapshot: an instruction can unregister itself mid loop, and removal from inside the
        // entry set iteration would be a concurrent modification.
        for (Map.Entry<String, OcEngineApiInstruction> entry : List.copyOf(instructions.entrySet())) {
            if (entry.getValue() instanceof OcEngineApiLogisticInstruction logistic) {
                evaluate(engine, instructions, entry.getKey(), logistic);
            }
        }
        // Entries cancelled by name leave stale bookkeeping behind; drop it so a re-registered
        // name starts fresh either way.
        inFlight.keySet().removeIf(key -> !instructions.containsKey(key));
        loopStates.keySet().removeIf(key -> !instructions.containsKey(key));
    }

    private void evaluate(@NonNull OcEngine engine,
            @NonNull OcEngineApiRegistry<OcEngineApiInstruction> instructions,
            @NonNull String key, @NonNull OcEngineApiLogisticInstruction instruction) {
        LoopState state = loopStates.computeIfAbsent(key, ignored -> new LoopState());
        // Rate limit gate: inside the interval the whole evaluation is skipped, round counting
        // included. The window was opened by the last real dispatch and is not extended by checks.
        long interval = instruction.getIntervalTicks();
        if (interval > 0L && state.lastIssuedTick >= 0L
                && engine.getTick() - state.lastIssuedTick < interval) {
            return;
        }
        List<OcEngineTransferTask> tracked = inFlight.computeIfAbsent(key, ignored -> new ArrayList<>());
        boolean hadOutstanding = !tracked.isEmpty();
        List<OcEngineTransferTask> outstanding = pruneDone(tracked);
        if (instruction.getMode() == OcEngineApiInstructionMode.TRANSFER) {
            evaluateTransfer(engine, instructions, key, instruction, state, hadOutstanding,
                    outstanding);
            return;
        }
        evaluateKeepStocked(engine, instructions, key, instruction, state, outstanding);
    }

    /**
     * TRANSFER: issue the full amount once per round; when the issued task comes back done the
     * round counts and loops decides between re-dispatch, self unregistration (the registry entry
     * disappears by itself) and — with loops {@code 0} — running forever. A zero amount completes
     * immediately; a source without a matching item kind waits until one appears.
     */
    private void evaluateTransfer(@NonNull OcEngine engine,
            @NonNull OcEngineApiRegistry<OcEngineApiInstruction> instructions,
            @NonNull String key, @NonNull OcEngineApiLogisticInstruction instruction,
            @NonNull LoopState state, boolean hadOutstanding,
            @NonNull List<OcEngineTransferTask> outstanding) {
        if (OcEngineAmounts.natural(instruction.getAmount()).isZero()) {
            unregister(instructions, key);
            return;
        }
        if (hadOutstanding && outstanding.isEmpty()) {
            // The issued transfer completed: one dispatch-to-completion round is done.
            state.completedLoops++;
            if (reachedLoops(instruction, state)) {
                unregister(instructions, key);
                return;
            }
            // More rounds to go (or loops 0): fall through and re-dispatch, the rate gate above
            // already measured the window from the last real dispatch.
        }
        if (!outstanding.isEmpty()) {
            return;
        }
        var item = firstMatchingItem(instruction);
        if (item == null) {
            return;
        }
        OcEngineTransferTask issued = issue(engine, instruction, item, state,
                OcEngineAmounts.natural(instruction.getAmount()));
        if (issued != null) {
            outstanding.add(issued);
        }
    }

    /**
     * KEEP_STOCKED: per item kind the source supplies and the filters allow, keep target stock plus
     * in-flight at the watermark; below it, replenish with up to what the source currently holds.
     * A round is counted once the previous replenishment arrived: nothing in flight and the
     * watermark holding again.
     */
    private void evaluateKeepStocked(@NonNull OcEngine engine,
            @NonNull OcEngineApiRegistry<OcEngineApiInstruction> instructions,
            @NonNull String key, @NonNull OcEngineApiLogisticInstruction instruction,
            @NonNull LoopState state, @NonNull List<OcEngineTransferTask> outstanding) {
        if (state.roundActive && outstanding.isEmpty() && watermarkSatisfied(instruction)) {
            // The last replenishment arrived: count the round, loops decides what is next.
            state.roundActive = false;
            state.completedLoops++;
            if (reachedLoops(instruction, state)) {
                unregister(instructions, key);
                return;
            }
        }
        // Distinct item kinds of the source, in inventory order, that pass the filter.
        List<OcEngineApiItem> kinds = new ArrayList<>();
        for (var stack : instruction.getSource().getItems()) {
            var item = stack.getType();
            if (itemMatches(item, instruction.getEntityWhiteList(), instruction.getEntityBlackList())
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
            OcEngineTransferTask issued = issue(engine, instruction, item, state, take);
            if (issued != null) {
                outstanding.add(issued);
                state.roundActive = true;
            }
        }
    }

    /**
     * Issues one transfer task with the instruction name as issuer; null for a zero amount. The
     * instruction's inventories are API typed, so the engine content cast below is the seam where
     * foreign implementations fail loudly instead of silently corrupting engine state. Only this
     * method stamps {@code lastIssuedTick} — a pure check never consumes the rate window.
     */
    private OcEngineTransferTask issue(@NonNull OcEngine engine,
            @NonNull OcEngineApiLogisticInstruction instruction,
            @NonNull OcEngineApiItem item, @NonNull LoopState state, @NonNull Natural amount) {
        if (amount.isZero()) {
            return null;
        }
        OcEngineTransferTask task = new OcEngineTransferTask(instruction.getName(), engine.getTick(),
                (OcEngineInventoryInstance) instruction.getSource(),
                (OcEngineInventoryInstance) instruction.getTarget(),
                OcEngineItemStack.of((OcEngineItem) item, amount));
        engine.getTaskQueue().offer(task);
        state.lastIssuedTick = engine.getTick();
        return task;
    }

    /** Whether the instruction's loop budget is spent (a zero budget means run forever). */
    private static boolean reachedLoops(@NonNull OcEngineApiLogisticInstruction instruction,
            @NonNull LoopState state) {
        return instruction.getLoops() != 0 && state.completedLoops >= instruction.getLoops();
    }

    /** Whether every filtered source kind already sits at the target watermark. */
    private boolean watermarkSatisfied(@NonNull OcEngineApiLogisticInstruction instruction) {
        boolean anyKind = false;
        for (var stack : instruction.getSource().getItems()) {
            var item = stack.getType();
            if (!itemMatches(item, instruction.getEntityWhiteList(), instruction.getEntityBlackList())) {
                continue;
            }
            anyKind = true;
            if (OcEngineAmounts.lessThan(OcEngineInventoryAccess.amountOf(instruction.getTarget(),
                    item.getName()), OcEngineAmounts.natural(instruction.getAmount()))) {
                return false;
            }
        }
        return anyKind;
    }

    /** Lifecycle exit: removes the instruction and its bookkeeping in one go. */
    private void unregister(@NonNull OcEngineApiRegistry<OcEngineApiInstruction> instructions,
            @NonNull String key) {
        instructions.remove(key);
        loopStates.remove(key);
        inFlight.remove(key);
    }

    /**
     * The first source item kind that passes the filters, in inventory order; null when the source
     * holds nothing the instruction may move.
     */
    private OcEngineApiItem firstMatchingItem(
            @NonNull OcEngineApiLogisticInstruction instruction) {
        for (var stack : instruction.getSource().getItems()) {
            var item = stack.getType();
            if (itemMatches(item, instruction.getEntityWhiteList(), instruction.getEntityBlackList())) {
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
