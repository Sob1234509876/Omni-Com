package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiUnloadOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

// Implementation of OcEngineApiUnloadOrder: the delivery side of a goods handover, shaped as the
// mirror of the load order — the goods come out of the output pack (the carrier side) and flow
// into the host at location (its input bus packs first, see the contract).
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineUnloadOrder extends OcEngineOrder implements OcEngineApiUnloadOrder {

    @NonNull
    private final OcEngineApiLocation location;

    @NonNull
    private final OcEngineInventoryInstance output;

    @NonNull
    private final OcEngineInventoryInstance input;

    public OcEngineUnloadOrder(@NonNull String issuer, @NonNull OcEngineApiLocation location,
            @NonNull OcEngineInventoryInstance output,
            @NonNull OcEngineInventoryInstance input) {
        this(issuer, OcEngineAmounts.ONE, 0L, location, output, input);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineUnloadOrder(@NonNull String issuer, @NonNull OcGggIntegerNumber totalWork,
            long timeoutTicks, @NonNull OcEngineApiLocation location,
            @NonNull OcEngineInventoryInstance output,
            @NonNull OcEngineInventoryInstance input) {
        super(issuer, totalWork, timeoutTicks);
        this.location = location;
        this.output = output;
        this.input = input;
    }

}
