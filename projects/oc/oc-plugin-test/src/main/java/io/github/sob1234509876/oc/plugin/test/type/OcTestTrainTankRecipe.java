package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import lombok.NonNull;

// The tank's TRAIN recipe: ten ingots assemble one tank — the warehouse assembler mounts it,
// together with the soldier, player and engineer training; the smelter only smelts.
public final class OcTestTrainTankRecipe {

    public static final String KEY = "oc.testplugin.entity-recipe.train-tank";

    private OcTestTrainTankRecipe() {
    }

    // Creates the train-tank recipe (registration stays with the factory).
    public static OcEngineEntityRecipe create(@NonNull OcTestTypeContext context) {
        var trainTank = new OcEngineEntityRecipe(KEY,
                "oc.testplugin.entity-recipe.train-tank.description", 0L,
                context.get(OcTestTankEntity.class, OcEngineEntity.class));
        trainTank.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronIngotItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(10L)));
        trainTank.getRecipeUsers().add(context.get(OcTestWarehouseAssembler.class, OcEngineFactory.class));
        return context.put(OcTestTrainTankRecipe.class, trainTank);
    }
}
