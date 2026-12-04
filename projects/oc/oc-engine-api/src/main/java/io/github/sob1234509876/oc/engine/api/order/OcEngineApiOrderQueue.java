package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.collection.OccObservableQueue;
import io.github.sob1234509876.oc.collection.OccObservableValue;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;
import org.jetbrains.annotations.Range;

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
    OccObservableValue<@NonNull NaturalNumber> getProgress();

    /**
     * Convenience view of the progress: done work over the current order's total work. Returns
     * {@code 0} while idle or when the current order's total work is zero; the quotient is clamped
     * into the annotated range, so orders whose progress may overshoot their total (a chase, for
     * example) still report at most {@code 1}.
     */
    @Range(from = 0, to = 1)
    default double getProgressFraction() {
        O order = getCurrent().get().orElse(null);
        if (order == null) {
            return 0d;
        }
        long total = order.getTotalWork().toLongSaturated();
        if (total <= 0L) {
            return 0d;
        }
        long done = getProgress().get().map(NaturalNumber::toLongSaturated).orElse(0L);
        return Math.max(0d, Math.min(1d, done / (double) total));
    }

}
