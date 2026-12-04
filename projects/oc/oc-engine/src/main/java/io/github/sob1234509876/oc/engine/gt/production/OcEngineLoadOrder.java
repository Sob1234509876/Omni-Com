package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiLoadOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Implementation of {@link OcEngineApiLoadOrder}: one goods pickup at a location — take the items
 * out of the {@code output} inventory and deliver them into the {@code input} inventory. This
 * milestone ships the value object only; the logistic system does not consume load orders yet.
 */
@Data
@RequiredArgsConstructor
public class OcEngineLoadOrder
        implements OcEngineApiLoadOrder {

    @NonNull
    private final OcEngineApiLocation location;

    @NonNull
    private final OcEngineInventoryInstance output;

    @NonNull
    private final OcEngineInventoryInstance input;
}
