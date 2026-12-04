package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiBoardOrder;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

/**
 * Implementation of {@link OcEngineApiBoardOrder}: the carrier to ride in. Total work defaults to
 * {@link Natural#BEYOND} — boarding is chase driven, the order progress system adds one work unit
 * per marching tick and completes on entering contact range — and the timeout defaults to 600 ticks
 * so a carrier that keeps moving away (or refuses the board) cannot wedge the queue forever.
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineBoardOrder extends OcEngineOrder implements OcEngineApiBoardOrder {

    @NonNull
    private final OcEngineApiCarrierInstance carrier;

    public OcEngineBoardOrder(@NonNull String issuer,
            @NonNull OcEngineApiCarrierInstance carrier) {
        this(issuer, carrier, 600L);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineBoardOrder(@NonNull String issuer,
            @NonNull OcEngineApiCarrierInstance carrier, long timeoutTicks) {
        super(issuer, Natural.BEYOND, timeoutTicks);
        this.carrier = carrier;
    }

}
