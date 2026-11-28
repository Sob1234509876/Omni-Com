package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiProductionOrder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;

import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiProductionOrder}:
 * one production job of {@code amount} batches. The engine keeps its progression state (batches
 * completed, whether inputs were consumed) as extra implementation fields; the API face stays a
 * pure data carrier.
 */
@Data
@RequiredArgsConstructor
public class OcEngineProductionOrder
        implements OcEngineApiProductionOrder {

    @NonNull
    private final OcEngineApiRecipe recipe;

    @NonNull
    private final NaturalNumber amount;

    @NonNull
    private final OcEngineInventoryInstance output;

    @NonNull
    private final OcEngineInventoryInstance input;

    /** Batches already completed; excluded from the API face but part of the engine state. */
    @EqualsAndHashCode.Exclude
    @NonNull
    private Natural progress = Natural.ZERO;

    /** Whether the inputs for the whole order were consumed from {@code input}; engine state. */
    @EqualsAndHashCode.Exclude
    private boolean started;
}
