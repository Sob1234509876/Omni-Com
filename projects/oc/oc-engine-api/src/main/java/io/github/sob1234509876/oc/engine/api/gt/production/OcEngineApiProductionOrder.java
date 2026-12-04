package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

/**
 * One production job of {@code amount} batches: the factory consumes the recipe inputs per executed
 * batch from the {@code input} inventory and pushes the batch outputs into the {@code output}
 * inventory. The total work is the batch amount, so the queue progress reads directly in batches.
 */
public interface OcEngineApiProductionOrder extends OcEngineApiOrder {

    @NonNull
    OcEngineApiRecipe getRecipe();

    @NonNull
    NaturalNumber getAmount();

    @NonNull
    OcEngineApiInventoryInstance getOutput();

    @NonNull
    OcEngineApiInventoryInstance getInput();

}
