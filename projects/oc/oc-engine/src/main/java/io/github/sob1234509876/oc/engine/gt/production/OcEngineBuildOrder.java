package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineOrder;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

/**
 * Implementation of {@link OcEngineApiBuildOrder}: one construction job anchored at a tile
 * {@link OcEngineApiLocation} inside one dimension. The total work defaults to
 * {@link #BUILD_WORK}; the queue carries the live progress, so the order only keeps the
 * {@code started} flag (whether the recipe inputs were already consumed) as engine state.
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineBuildOrder extends OcEngineOrder implements OcEngineApiBuildOrder {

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

    /** Whether the inputs were consumed from {@code input}; engine state. */
    @EqualsAndHashCode.Exclude
    private boolean started;

    public OcEngineBuildOrder(@NonNull String issuer, @NonNull OcEngineBuildRecipe recipe,
            @NonNull OcEngineApiLocation location, @NonNull OcEngineInventoryInstance output,
            @NonNull OcEngineInventoryInstance input) {
        this(issuer, Natural.of(BUILD_WORK), 0L, recipe, location, output, input);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineBuildOrder(@NonNull String issuer, @NonNull Natural totalWork,
            long timeoutTicks, @NonNull OcEngineBuildRecipe recipe,
            @NonNull OcEngineApiLocation location, @NonNull OcEngineInventoryInstance output,
            @NonNull OcEngineInventoryInstance input) {
        super(issuer, totalWork, timeoutTicks);
        this.recipe = recipe;
        this.location = location;
        this.output = output;
        this.input = input;
    }

}
