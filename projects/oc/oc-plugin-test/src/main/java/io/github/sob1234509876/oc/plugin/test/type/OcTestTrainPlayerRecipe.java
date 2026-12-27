package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import lombok.NonNull;

// The TRAIN recipe slot: free training of one player unit, mounted on the arsenal
// assembler — the recipe user contract that makes the assembly line offer it. The
// warehouse is pure storage and trains nothing.
public final class OcTestTrainPlayerRecipe {

    public static final String KEY = "oc.testplugin.entity-recipe.train-player";

    private OcTestTrainPlayerRecipe() {
    }

    // Creates the train-player recipe (registration stays with the factory).
    public static OcEngineEntityRecipe create(@NonNull OcTestTypeContext context) {
        var trainPlayer = new OcEngineEntityRecipe(KEY,
                "oc.testplugin.entity-recipe.train-player.description", 0L,
                context.get(OcTestPlayerEntity.class, OcEngineEntity.class));
        trainPlayer.getRecipeUsers().add(context.get(OcTestArsenalAssembler.class, OcEngineFactory.class));
        return context.put(OcTestTrainPlayerRecipe.class, trainPlayer);
    }
}
