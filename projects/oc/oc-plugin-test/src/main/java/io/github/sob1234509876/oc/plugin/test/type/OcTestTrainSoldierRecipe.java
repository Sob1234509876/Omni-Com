package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import lombok.NonNull;

// The soldier's TRAIN recipe: three ingots arm one soldier, mounted on the smelter
// assembler next to the tank so an army assembles where the metal is smelted.
public final class OcTestTrainSoldierRecipe {

    public static final String KEY = "oc.testplugin.entity-recipe.train-soldier";

    private OcTestTrainSoldierRecipe() {
    }

    // Creates the train-soldier recipe (registration stays with the factory).
    public static OcEngineEntityRecipe create(@NonNull OcTestTypeContext context) {
        var trainSoldier = new OcEngineEntityRecipe(KEY,
                "oc.testplugin.entity-recipe.train-soldier.description", 0L,
                context.get(OcTestSoldierEntity.class, OcEngineEntity.class));
        trainSoldier.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronIngotItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(3L)));
        trainSoldier.getRecipeUsers().add(context.get(OcTestWarehouseAssembler.class, OcEngineFactory.class));
        return context.put(OcTestTrainSoldierRecipe.class, trainSoldier);
    }
}
