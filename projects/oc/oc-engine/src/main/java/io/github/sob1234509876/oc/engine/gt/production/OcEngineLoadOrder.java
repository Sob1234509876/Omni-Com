package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiLoadOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineOrder;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

// Implementation of OcEngineApiLoadOrder: one goods pickup at a location — the engine takes the
// goods out of the source pack (output, the location side) and delivers them into the carrier
// pack (input), moving whatever fits. Defaults to one work unit, so the pickup executes on the
// next order progress tick.
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineLoadOrder extends OcEngineOrder implements OcEngineApiLoadOrder {

    @NonNull
    private final OcEngineApiLocation location;

    @NonNull
    private final OcEngineInventoryInstance output;

    @NonNull
    private final OcEngineInventoryInstance input;

    public OcEngineLoadOrder(@NonNull String issuer, @NonNull OcEngineApiLocation location,
            @NonNull OcEngineInventoryInstance output,
            @NonNull OcEngineInventoryInstance input) {
        this(issuer, OcEngineAmounts.ONE, 0L, location, output, input);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineLoadOrder(@NonNull String issuer, @NonNull OcGggIntegerNumber totalWork,
            long timeoutTicks, @NonNull OcEngineApiLocation location,
            @NonNull OcEngineInventoryInstance output,
            @NonNull OcEngineInventoryInstance input) {
        super(issuer, totalWork, timeoutTicks);
        this.location = location;
        this.output = output;
        this.input = input;
    }

}
