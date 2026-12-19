package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableQueue;
import io.github.sob1234509876.oc.collection.OccObservableValue;
import io.github.sob1234509876.oc.collection.OccSubscription;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Getter;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Iterator;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

// Implementation of OcEngineApiOrderQueue: a thin delegation — the pending side is an Occ queue
// (insertion ordered, so offer order is the execution order and every observable event carries
// over), the current order and its progress are Occ values. The engine-only extra is the
// startedTick stamp: the order progress system marks the tick an order became current, which is
// what the timeout budget counts from; it stays off the API face.
//
// O: the order family this queue mixes
public class OcEngineOrderQueue<O extends OcEngineApiOrder> implements OcEngineApiOrderQueue<O> {

    // The engine face of an API typed queue: the start/timeout/progress helpers live only here,
    // so every system reads them through this cast — a foreign queue implementation fails loudly
    // at the seam instead of silently skipping the engine bookkeeping.
    @NonNull
    public static <O extends OcEngineApiOrder> OcEngineOrderQueue<O> engine(
            @NonNull OcEngineApiOrderQueue<O> queue) {
        if (!(queue instanceof OcEngineOrderQueue<O> engineQueue)) {
            throw new IllegalStateException(
                    "order queue is not an engine queue: " + queue.getClass().getName());
        }
        return engineQueue;
    }

    @NonNull
    private final OccObservableQueue<@NonNull O> pending = Occ.queue();

    @NonNull
    private final OccObservableValue<@Nullable O> current = Occ.value(null);

    @NonNull
    private final OccObservableValue<@NonNull OcGggIntegerNumber> progress =
            Occ.value(OcEngineAmounts.ZERO);

    // Tick the current order became current; -1 while idle. Engine internal, not API. Engine side
    // only.
    @Getter
    private long startedTick = -1L;

    // Queue-wide pause (the pause-orders command): a paused queue stalls entirely — no
    // promotion, no timeout burn, no advance; the pending list and the current order are
    // untouched. Engine internal, not API. Engine side only.
    @Getter
    private boolean paused;

    // Engine-side pause/resume; the order progress system skips a paused queue wholesale.
    public void pause() {
        this.paused = true;
    }

    public void resume() {
        this.paused = false;
    }

    // ---------------------------------------------------------------------
    // Pending side delegation (every mutation goes through the observable queue)
    // ---------------------------------------------------------------------

    @Override
    public int size() {
        return pending.size();
    }

    @Override
    public boolean isEmpty() {
        return pending.isEmpty();
    }

    @Override
    public boolean contains(Object o) {
        return pending.contains(o);
    }

    @NonNull
    @Override
    public Iterator<@NonNull O> iterator() {
        return pending.iterator();
    }

    @NonNull
    @Override
    public Object[] toArray() {
        return pending.toArray();
    }

    @NonNull
    @Override
    public <T> T[] toArray(@NonNull T[] a) {
        return pending.toArray(a);
    }

    @Override
    public boolean add(@NonNull O o) {
        return pending.add(o);
    }

    @Override
    public boolean remove(Object o) {
        return pending.remove(o);
    }

    @Override
    public boolean containsAll(@NonNull Collection<?> c) {
        return pending.containsAll(c);
    }

    @Override
    public boolean addAll(@NonNull Collection<? extends O> c) {
        return pending.addAll(c);
    }

    @Override
    public boolean removeAll(@NonNull Collection<?> c) {
        return pending.removeAll(c);
    }

    @Override
    public boolean removeIf(@NonNull Predicate<? super O> filter) {
        return pending.removeIf(filter);
    }

    @Override
    public boolean retainAll(@NonNull Collection<?> c) {
        return pending.retainAll(c);
    }

    @Override
    public void clear() {
        pending.clear();
    }

    @Override
    public boolean offer(@NonNull O o) {
        return pending.offer(o);
    }

    @Override
    public O remove() {
        return pending.remove();
    }

    @Override
    public O poll() {
        return pending.poll();
    }

    @Override
    public O element() {
        return pending.element();
    }

    @Override
    public O peek() {
        return pending.peek();
    }

    @NonNull
    @Override
    public Consumer<@Nullable O> getOnAdd() {
        return pending.getOnAdd();
    }

    @NonNull
    @Override
    public Consumer<@NonNull O> getOnOffer() {
        return pending.getOnOffer();
    }

    @NonNull
    @Override
    public Runnable getOnPoll() {
        return pending.getOnPoll();
    }

    @NonNull
    @Override
    public OccSubscription subscribeOnAdd(@NonNull Consumer<? super O> listener) {
        return pending.subscribeOnAdd(listener);
    }

    @NonNull
    @Override
    public OccSubscription subscribeOnOffer(@NonNull Consumer<? super O> listener) {
        return pending.subscribeOnOffer(listener);
    }

    @NonNull
    @Override
    public OccSubscription subscribeOnPoll(@NonNull Runnable listener) {
        return pending.subscribeOnPoll(listener);
    }

    // ---------------------------------------------------------------------
    // Current order and progress
    // ---------------------------------------------------------------------

    @NonNull
    @Override
    public OccObservableValue<O> getCurrent() {
        return current;
    }

    @NonNull
    @Override
    public OccObservableValue<@NonNull OcGggIntegerNumber> getProgress() {
        return progress;
    }

    // Overrides the API default with the documented contract the default itself misses: a zero
    // total work order must read zero (the default falls through its total <= done branch into
    // 1), while an overshooting progress still clamps at one. The exact ratio math is the API
    // default's.
    @Override
    @org.jetbrains.annotations.Range(from = 0, to = 1)
    public double getProgressFraction() {
        var current = getCurrent().get().orElse(null);
        if (current == null) {
            return 0d;
        }
        OcGggIntegerNumber total = current.getTotalWork();
        OcGggIntegerNumber done = progress.get().orElse(OcEngineAmounts.ZERO);
        if (total.compareTo(done) <= 0) {
            return total.compareTo(OcEngineAmounts.ZERO) <= 0 ? 0d : 1d;
        }
        var totalExact = total.asBigIntegerNumber()
                .map(io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber::getBigInteger)
                .orElse(null);
        if (totalExact == null || totalExact.signum() <= 0) {
            // A beyond scale total dwarfs any exact done side; the ratio in (0, 1) is unknowable
            // from the current shapes, so report just-started until an approximation rule exists.
            return 0d;
        }
        var doneExact = done.asBigIntegerNumber()
                .map(io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber::getBigInteger)
                .orElseThrow(() -> new ArithmeticException("done work must be exact while it trails the total"));
        if (doneExact.signum() <= 0) {
            return 0d;
        }
        var quotient = new java.math.BigDecimal(doneExact)
                .divide(new java.math.BigDecimal(totalExact), 6, java.math.RoundingMode.DOWN);
        return Math.max(0d, Math.min(1d, quotient.doubleValue()));
    }

    // Promotes order to the executing one: resets progress, stamps the start tick (the timeout
    // budget counts from here) and publishes the order. The engine order progress system is the
    // sanctioned caller.
    public void start(@NonNull O order, long tick) {
        this.startedTick = tick;
        this.progress.set(OcEngineAmounts.ZERO);
        this.current.set(order);
    }

    // Stamps the start tick of an order that was published without going through start(order,
    // tick) (a cancellation face setting the current value directly); the timeout budget then
    // counts from this call instead of drifting on -1.
    public void markStarted(long tick) {
        this.startedTick = tick;
    }

    // Completes or drops the current order: idle again, progress reset, start stamp cleared.
    public void clearCurrent() {
        this.startedTick = -1L;
        this.progress.set(OcEngineAmounts.ZERO);
        this.current.set(null);
    }

    // Adds work units to the current order's progress and publishes the change.
    public void addProgress(@NonNull OcGggIntegerNumber amount) {
        progress.set(OcEngineAmounts.add(
                progress.get().orElse(OcEngineAmounts.ZERO), amount));
    }

    @Override
    public boolean equals(Object o) {
        // Queue identity is the pending side; the current/progress values are live state.
        if (this == o) {
            return true;
        }
        if (!(o instanceof OcEngineOrderQueue<?> other)) {
            return false;
        }
        return pending.equals(other.pending);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pending);
    }

}
