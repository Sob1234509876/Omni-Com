package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import lombok.NonNull;

// The smelter's BUILD recipe: ten ore raise one smelter — the engineer's construction
// menu grows past the warehouse.
public final class OcTestBuildSmelterRecipe {

    public static final String KEY = "oc.testplugin.build-recipe.build-smelter";

    private OcTestBuildSmelterRecipe() {
    }

    // Creates the build-smelter recipe (registration stays with the factory).
    public static OcEngineBuildRecipe create(@NonNull OcTestTypeContext context) {
        var buildSmelter = new OcEngineBuildRecipe(KEY,
                "oc.testplugin.build-recipe.build-smelter.description", 0L,
                context.get(OcTestSmelterBuilding.class, OcEngineBuilding.class));
        buildSmelter.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronOreItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(10L)));
        return context.put(OcTestBuildSmelterRecipe.class, buildSmelter);
    }
}
