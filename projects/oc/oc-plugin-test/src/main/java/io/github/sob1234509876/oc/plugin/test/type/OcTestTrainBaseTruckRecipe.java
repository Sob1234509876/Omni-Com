package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import lombok.NonNull;

// The base truck's TRAIN recipe: ten ingots and twenty ore assemble one base truck — the
// supply hauler was the one existing unit without a recipe, and the arsenal assembler now
// mounts it together with the player, engineer, soldier and tank.
public final class OcTestTrainBaseTruckRecipe {

    public static final String KEY = "oc.testplugin.entity-recipe.train-base-truck";

    private OcTestTrainBaseTruckRecipe() {
    }

    // Creates the train-base-truck recipe (registration stays with the factory).
    public static OcEngineEntityRecipe create(@NonNull OcTestTypeContext context) {
        var trainBaseTruck = new OcEngineEntityRecipe(KEY,
                "oc.testplugin.entity-recipe.train-base-truck.description", 0L,
                context.get(OcTestBaseTruckEntity.class, OcEngineEntity.class));
        trainBaseTruck.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronIngotItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(10L)));
        trainBaseTruck.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronOreItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(20L)));
        trainBaseTruck.getRecipeUsers().add(context.get(OcTestArsenalAssembler.class, OcEngineFactory.class));
        return context.put(OcTestTrainBaseTruckRecipe.class, trainBaseTruck);
    }
}
