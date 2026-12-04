package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;

/**
 * Base implementation of {@link OcEngineApiOrder}: issuer, total work and timeout budget as plain
 * data. The total work is deliberately mutable — a move order starts at zero and the engine writes
 * the planned segment count when the order becomes current.
 */
@Data
public abstract class OcEngineOrder implements OcEngineApiOrder {

    @NonNull
    private final String issuer;

    @NonNull
    private NaturalNumber totalWork;

    private final long timeoutTicks;

    protected OcEngineOrder(@NonNull String issuer, @NonNull NaturalNumber totalWork,
            long timeoutTicks) {
        this.issuer = issuer;
        this.totalWork = totalWork;
        this.timeoutTicks = timeoutTicks;
    }

}
