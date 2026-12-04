package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import lombok.NonNull;

/**
 * One construction job: consume the recipe inputs once from the {@code input} inventory, accumulate
 * the builder's work speed against the total work until the building stands at {@code location}.
 * The queue face (issuer, total work, timeout) comes from {@link OcEngineApiOrder}.
 */
public interface OcEngineApiBuildOrder extends OcEngineApiOrder {

    @NonNull
    OcEngineApiBuildRecipe getRecipe();

    @NonNull
    OcEngineApiLocation getLocation();

    @NonNull
    OcEngineApiInventoryInstance getOutput();

    @NonNull
    OcEngineApiInventoryInstance getInput();

}
