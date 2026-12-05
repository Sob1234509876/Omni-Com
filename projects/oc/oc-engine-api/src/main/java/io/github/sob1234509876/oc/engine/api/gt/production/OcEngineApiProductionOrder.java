package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiInventoryHasEndpoints;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

/**
 * One production job of {@code amount} batches: the factory consumes the recipe inputs per executed
 * batch from the {@code input} inventory and pushes the batch outputs into the {@code output}
 * inventory. The total work is the batch amount, so the queue progress reads directly in batches.
 */
public interface OcEngineApiProductionOrder extends OcEngineApiOrder,
        OcEngineApiInventoryHasEndpoints {

    @NonNull
    OcEngineApiRecipe getRecipe();

    @NonNull
    OcGggIntegerNumber getAmount();

}
