package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiTrainOrder;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

// Implementation of OcEngineApiTrainOrder: the training recipe to execute plus the optional rally
// point. Total work defaults to one work unit — with the factory batch capacity of at least one
// the unit trains in a single tick; callers pass a larger total work for real training times. The
// paid flag mirrors the build order's started: the recipe inputs are consumed from the factory
// owner's input pack once, when first affordable.
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineTrainOrder extends OcEngineOrder implements OcEngineApiTrainOrder {

    @NonNull
    private final OcEngineApiEntityRecipe recipe;

    @Nullable
    private final OcEngineApiLocation rally;

    // Whether the recipe inputs were already consumed; engine state.
    @EqualsAndHashCode.Exclude
    private boolean paid;

    public OcEngineTrainOrder(@NonNull String issuer, @NonNull OcEngineApiEntityRecipe recipe,
            @Nullable OcEngineApiLocation rally) {
        this(issuer, OcEngineAmounts.ONE, 0L, recipe, rally);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineTrainOrder(@NonNull String issuer, @NonNull OcGggIntegerNumber totalWork,
            long timeoutTicks, @NonNull OcEngineApiEntityRecipe recipe,
            @Nullable OcEngineApiLocation rally) {
        super(issuer, totalWork, timeoutTicks);
        this.recipe = recipe;
        this.rally = rally;
    }

}
