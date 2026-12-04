package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildOrder;

import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildOrder}:
 * one construction job anchored at a tile {@link OcEngineApiLocation} inside one dimension. The
 * engine keeps its progression state (accumulated work, whether inputs were consumed) as extra
 * implementation fields.
 */
@Data
@RequiredArgsConstructor
public class OcEngineBuildOrder
        implements OcEngineApiBuildOrder {

    /**
     * Work units one build needs. The builder's {@code speed} accumulates per tick; with the default
     * speed of one a build takes {@value #BUILD_WORK} ticks. Tying the constant here keeps build
     * duration deterministic and independent of the footprint size.
     */
    public static final long BUILD_WORK = 10L;

    @NonNull
    private final OcEngineBuildRecipe recipe;

    @NonNull
    private final OcEngineApiLocation location;

    @NonNull
    private final OcEngineInventoryInstance output;

    @NonNull
    private final OcEngineInventoryInstance input;

    /** Accumulated work units; excluded from the API face but part of the engine state. */
    @EqualsAndHashCode.Exclude
    @NonNull
    private Natural progress = Natural.ZERO;

    /** Whether the inputs were consumed from {@code input}; engine state. */
    @EqualsAndHashCode.Exclude
    private boolean started;
}
