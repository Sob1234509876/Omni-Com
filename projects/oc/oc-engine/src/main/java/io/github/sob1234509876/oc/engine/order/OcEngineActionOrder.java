package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiActionOrder;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

// Implementation of OcEngineApiActionOrder: the action to run on completion. Defaults to one work
// unit, so the plain action executes on the next order progress tick.
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineActionOrder extends OcEngineOrder implements OcEngineApiActionOrder {

    @NonNull
    private final OcEngineApiAction action;

    public OcEngineActionOrder(@NonNull String issuer, @NonNull OcEngineApiAction action) {
        this(issuer, OcEngineAmounts.ONE, 0L, action);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineActionOrder(@NonNull String issuer, @NonNull OcGggIntegerNumber totalWork,
            long timeoutTicks, @NonNull OcEngineApiAction action) {
        super(issuer, totalWork, timeoutTicks);
        this.action = action;
    }

}
