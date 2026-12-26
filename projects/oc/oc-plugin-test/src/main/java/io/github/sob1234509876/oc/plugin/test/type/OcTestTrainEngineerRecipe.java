package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import lombok.NonNull;

// The engineer's TRAIN recipe: five ore batches train one builder unit — the missing
// production path the warehouse assembler mounts, so the storage hall trains engineers
// the same way it trains players.
public final class OcTestTrainEngineerRecipe {

    public static final String KEY = "oc.testplugin.entity-recipe.train-engineer";

    private OcTestTrainEngineerRecipe() {
    }

    // Creates the train-engineer recipe (registration stays with the factory).
    public static OcEngineEntityRecipe create(@NonNull OcTestTypeContext context) {
        var trainEngineer = new OcEngineEntityRecipe(KEY,
                "oc.testplugin.entity-recipe.train-engineer.description", 0L,
                context.get(OcTestBuilderUnitEntity.class, OcEngineEntity.class));
        trainEngineer.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronOreItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(5L)));
        trainEngineer.getRecipeUsers().add(context.get(OcTestWarehouseAssembler.class, OcEngineFactory.class));
        return context.put(OcTestTrainEngineerRecipe.class, trainEngineer);
    }
}
