package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackMoveOrder;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

/**
 * Implementation of {@link OcEngineApiAttackMoveOrder}: a move order with fight-on-the-way
 * semantics, no extra payload. The timeout defaults to 600 ticks so a stalled engagement cannot
 * wedge the queue forever; a walk with no enemy in range behaves exactly like a plain move.
 */
@EqualsAndHashCode(callSuper = true)
public class OcEngineAttackMoveOrder extends OcEngineMoveOrder implements OcEngineApiAttackMoveOrder {

    public OcEngineAttackMoveOrder(@NonNull String issuer,
            @NonNull OcEngineApiLocation destination) {
        this(issuer, destination, 600L);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineAttackMoveOrder(@NonNull String issuer,
            @NonNull OcEngineApiLocation destination, long timeoutTicks) {
        super(issuer, destination, timeoutTicks);
    }

    public OcEngineAttackMoveOrder(@NonNull String issuer,
            @NonNull OcEngineApiLocation destination, long timeoutTicks, double arrivalRadius) {
        super(issuer, destination, timeoutTicks, arrivalRadius);
    }

}
