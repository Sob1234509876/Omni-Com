package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

/**
 * Base contract of every procedural operation: move, attack move, attack, build, produce, train,
 * load, unload and action all ride on an instance's order queue as one of these. An order says
 * <em>who</em> asked for it, <em>how much work</em> it needs and <em>how long</em> it may take;
 * the execution semantics live with the engine systems that consume the queue.
 */
public interface OcEngineApiOrder {

    /** Who placed the order: a player name or an engine system name, for traceability. */
    @NonNull
    String getIssuer();

    /**
     * The total workload in work units. Most orders fix it at offer time; a move order starts at
     * zero and the engine writes the planned path segment count when the order becomes current.
     */
    @NonNull
    OcGggIntegerNumber getTotalWork();

    /**
     * Maximum number of ticks the order may run <em>after it became current</em> (queued waiting
     * time does not count). {@code 0} means no time limit. An order that exceeds its budget is
     * dropped by the engine and the next pending order takes over.
     */
    long getTimeoutTicks();

}
