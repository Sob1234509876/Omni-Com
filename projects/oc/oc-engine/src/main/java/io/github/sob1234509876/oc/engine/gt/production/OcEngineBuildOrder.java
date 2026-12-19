package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineOrder;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

// Implementation of OcEngineApiBuildOrder: one construction job anchored at a tile
// OcEngineApiLocation inside one dimension. The total work defaults to BUILD_WORK; the queue
// carries the live progress, so the order only keeps the started flag (whether the recipe inputs
// were already consumed) as engine state.
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineBuildOrder extends OcEngineOrder implements OcEngineApiBuildOrder {

    // Work units one build needs. The builder's speed accumulates per tick; with the default
    // speed of one a build takes ten ticks. Tying the constant here keeps build duration
    // deterministic and independent of the footprint size.
    public static final long BUILD_WORK = 10L;

    @NonNull
    private final OcEngineBuildRecipe recipe;

    @NonNull
    private final OcEngineApiLocation location;

    @NonNull
    private final OcEngineInventoryInstance output;

    @NonNull
    private final OcEngineInventoryInstance input;

    // Whether the inputs were consumed from input; engine state.
    @EqualsAndHashCode.Exclude
    private boolean started;

    // The construction-site body (isBuilding ghost) instantiated at start; null until started.
    // Engine state, not identity — the same lesson as the started flag: the order is not
    // persisted, so the reference must not leak into equals/hashCode (mutable chunk keys).
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineBuildingInstance building;

    public OcEngineBuildOrder(@NonNull String issuer, @NonNull OcEngineBuildRecipe recipe,
            @NonNull OcEngineApiLocation location, @NonNull OcEngineInventoryInstance output,
            @NonNull OcEngineInventoryInstance input) {
        this(issuer, OcEngineAmounts.natural(BUILD_WORK), 0L, recipe, location, output, input);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineBuildOrder(@NonNull String issuer, @NonNull OcGggIntegerNumber totalWork,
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
