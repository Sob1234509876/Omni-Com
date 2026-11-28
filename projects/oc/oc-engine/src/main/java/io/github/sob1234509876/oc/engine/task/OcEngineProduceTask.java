package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

/**
 * Run {@code amount} batches of the recipe in the factory. The production system turns this into a
 * production order on the factory's queue, consumes the inputs and pushes the outputs into the
 * order's output inventory.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEngineProduceTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEngineFactoryInstance factoryInstance;

    @NonNull
    private final OcEngineRecipe recipe;

    @NonNull
    private final NaturalNumber amount;

    public OcEngineProduceTask(@NonNull String issuer, long creationTick,
            @NonNull OcEngineFactoryInstance factoryInstance, @NonNull OcEngineRecipe recipe,
            @NonNull NaturalNumber amount) {
        super(issuer, creationTick);
        this.factoryInstance = factoryInstance;
        this.recipe = recipe;
        this.amount = amount;
    }
}
