package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

// Base implementation of OcEngineApiOrder: issuer, total work and timeout budget as plain data.
// The total work is deliberately mutable — a move order starts at zero and the engine writes the
// planned segment count when the order becomes current.
@Data
@RequiredArgsConstructor
public abstract class OcEngineOrder implements OcEngineApiOrder {

    @NonNull
    private final String issuer;

    @NonNull
    private OcGggIntegerNumber totalWork;

    private final long timeoutTicks;

    // How the order left its queue other than by completing: "interrupted" (a preemptive order
    // took its place), "failed" (the engine refused or could not finish it) or "timeout" (the
    // budget ran out). Null while it runs and after a normal completion. Engine internal: the
    // order queue files the ended order and the server's order frames read the value off it.
    @EqualsAndHashCode.Exclude
    private String outcome;

}
