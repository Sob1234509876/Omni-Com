package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiProductionOrder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineOrder;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

/**
 * Implementation of {@link OcEngineApiProductionOrder}: one production job of {@code amount}
 * batches. The total work is the batch amount, so the queue progress reads directly in batches;
 * per batch consumption and output push happen in the order progress system as the batches execute.
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineProductionOrder extends OcEngineOrder
        implements OcEngineApiProductionOrder {

    @NonNull
    private final OcEngineApiRecipe recipe;

    @NonNull
    private final NaturalNumber amount;

    @NonNull
    private final OcEngineInventoryInstance output;

    @NonNull
    private final OcEngineInventoryInstance input;

    public OcEngineProductionOrder(@NonNull String issuer, @NonNull OcEngineApiRecipe recipe,
            @NonNull NaturalNumber amount, @NonNull OcEngineInventoryInstance output,
            @NonNull OcEngineInventoryInstance input) {
        this(issuer, amount, 0L, recipe, amount, output, input);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineProductionOrder(@NonNull String issuer, @NonNull NaturalNumber totalWork,
            long timeoutTicks, @NonNull OcEngineApiRecipe recipe,
            @NonNull NaturalNumber amount, @NonNull OcEngineInventoryInstance output,
            @NonNull OcEngineInventoryInstance input) {
        super(issuer, totalWork, timeoutTicks);
        this.recipe = recipe;
        this.amount = amount;
        this.output = output;
        this.input = input;
    }

}
