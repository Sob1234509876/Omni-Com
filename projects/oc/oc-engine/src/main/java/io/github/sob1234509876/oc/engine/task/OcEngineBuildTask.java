package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

/**
 * Build the recipe's output building at tile position {@code (x, y)}. The production system turns
 * this into a build order on the builder's queue, consumes the recipe inputs and places the finished
 * building into the builder's chunk.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEngineBuildTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEngineBuilderInstance builderInstance;

    @NonNull
    private final OcEngineBuildRecipe recipe;

    private final long x;

    private final long y;

    public OcEngineBuildTask(@NonNull String issuer, long creationTick,
            @NonNull OcEngineBuilderInstance builderInstance, @NonNull OcEngineBuildRecipe recipe,
            long x, long y) {
        super(issuer, creationTick);
        this.builderInstance = builderInstance;
        this.recipe = recipe;
        this.x = x;
        this.y = y;
    }
}
