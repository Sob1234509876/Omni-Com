package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiDebarkOrder;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

// Implementation of OcEngineApiDebarkOrder: no payload — the passengers live in the executing
// vehicle's carrier components. One work unit, so the pop sweep runs on the next order progress
// tick; the timeout defaults to 600 ticks like the other chase family orders (the vehicle may
// have to stop first, so a budget still applies).
@EqualsAndHashCode(callSuper = true)
public class OcEngineDebarkOrder extends OcEngineOrder implements OcEngineApiDebarkOrder {

    public OcEngineDebarkOrder(@NonNull String issuer) {
        this(issuer, OcEngineAmounts.ONE, 600L);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineDebarkOrder(@NonNull String issuer, @NonNull OcGggIntegerNumber totalWork,
            long timeoutTicks) {
        super(issuer, totalWork, timeoutTicks);
    }

}
