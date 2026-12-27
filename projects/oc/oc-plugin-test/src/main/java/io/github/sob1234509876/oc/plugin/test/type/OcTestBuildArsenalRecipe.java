package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import lombok.NonNull;

// The arsenal's BUILD recipe: ten ingots and ten ore raise the military factory. Priced so the
// opening supplies (20 ingots, 50 ore) can raise it and still afford a first unit; the recipe
// users (the two construction arms) are wired by the factory like on every other building.
public final class OcTestBuildArsenalRecipe {

    public static final String KEY = "oc.testplugin.build-recipe.build-arsenal";

    private OcTestBuildArsenalRecipe() {
    }

    // Creates the build-arsenal recipe (registration stays with the factory).
    public static OcEngineBuildRecipe create(@NonNull OcTestTypeContext context) {
        var buildArsenal = new OcEngineBuildRecipe(KEY,
                "oc.testplugin.build-recipe.build-arsenal.description", 0L,
                context.get(OcTestArsenalBuilding.class, OcEngineBuilding.class));
        buildArsenal.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronIngotItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(10L)));
        buildArsenal.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronOreItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(10L)));
        return context.put(OcTestBuildArsenalRecipe.class, buildArsenal);
    }
}
