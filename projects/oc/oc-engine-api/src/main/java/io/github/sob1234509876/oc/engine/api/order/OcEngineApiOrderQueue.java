package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.collection.OccObservableQueue;
import io.github.sob1234509876.oc.collection.OccObservableValue;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;
import org.jetbrains.annotations.Range;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The order queue of one instance: the pending side inherits the Occ observable queue (events,
 * subscriptions and every queue primitive carry over unchanged), while the executing order and its
 * progress are observable values — {@code getCurrent().get()} empty means the instance is idle and
 * {@code getProgress().subscribeOnSet} is the progress stream of the current order.
 *
 * <p>There is deliberately no cancel contract on this face: an implementation (or the server batch
 * on top of it) cancels with the plain queue primitives — remove the pending order, or set the
 * current value to {@code null} and reset progress to abort the executing one.
 *
 * <p>Queue discipline: one order runs at a time, in offer order. An order becomes current when the
 * previous one completes, is dropped (timeout, failed planning) or is cancelled; its
 * {@code timeoutTicks} budget then counts from that moment.
 *
 * @param <O> the order family this queue mixes; pass {@link OcEngineApiOrder} for the fully mixed
 *            queues (entity move/attack/load/action, factory production/train) or a narrower
 *            subtype for single purpose queues
 */
public interface OcEngineApiOrderQueue<O extends OcEngineApiOrder> extends OccObservableQueue<O> {

    /**
     * The currently executing order; {@code get()} returns {@code Optional.empty()} while the
     * instance is idle. Systems set it when they promote a pending order and clear it on
     * completion, timeout or cancellation.
     */
    @NonNull
    OccObservableValue<O> getCurrent();

    /**
     * The work units already done on the current order; systems set it every tick, so a
     * subscription here is the live progress stream. Reset to zero when a new order becomes
     * current.
     */
    @NonNull
    OccObservableValue<@NonNull OcGggIntegerNumber> getProgress();

    /**
     * Convenience view of the progress: done work over the current order's total work. Returns
     * {@code 0} while idle or when the current order's total work is zero; the quotient is clamped
     * into the annotated range, so orders whose progress may overshoot their total (a chase, for
     * example) still report at most {@code 1}.
     */
    @Range(from = 0, to = 1)
    default double getProgressFraction() {
        var current = getCurrent().get().orElse(null);
        if (current == null) {
            return 0d;
        }
        var total = current.getTotalWork();
        var done = getProgress().get().orElse(null);
        if (done == null) {
            return 0d;
        }
        if (total.compareTo(done) <= 0) {
            return 1d;
        }
        var totalExact = total.asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .orElse(null);
        if (totalExact == null || totalExact.signum() <= 0) {
            // A beyond-scale total dwarfs any exact done side; the ratio in (0, 1) is unknowable
            // from the current shapes, so report just-started until an approximation rule exists.
            return 0d;
        }
        var doneExact = done.asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .orElseThrow(() -> new ArithmeticException("done work must be exact while it trails the total"));
        if (doneExact.signum() <= 0) {
            return 0d;
        }
        var quotient = new BigDecimal(doneExact).divide(new BigDecimal(totalExact), 6, RoundingMode.DOWN);
        return Math.max(0d, Math.min(1d, quotient.doubleValue()));
    }

    /**
     * Queue-wide pause: a paused queue stalls entirely — the order progress system skips it
     * wholesale, so the executing order freezes (no work accrues) and no pending order promotes.
     * Intended for production-class queues (a factory floor or a builder's construction job);
     * movement and combat orders are not expected on a paused queue. Resumed by {@link #resume()}.
     */
    void pause();

    /**
     * Lifts a queue-wide pause: the executing order and the pending side resume where they froze.
     * No-op on a queue that is not paused.
     */
    void resume();

    /**
     * Whether the queue is currently paused (see {@link #pause()}). The wire summary carries this
     * so clients can render the pause/resume controls.
     */
    boolean isPaused();

}
