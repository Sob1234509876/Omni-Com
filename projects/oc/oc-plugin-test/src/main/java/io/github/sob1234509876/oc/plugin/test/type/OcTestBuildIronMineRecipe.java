package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import lombok.NonNull;

// The iron mine's BUILD recipe: two ingots sink a mine (the ore source of the whole
// economy). The mine is paid in ingots on purpose — ore only comes out of mines, so a
// mine priced in ore would lock the economy for good the moment the opening ore ran out.
public final class OcTestBuildIronMineRecipe {

    public static final String KEY = "oc.testplugin.build-recipe.build-iron-mine";

    private OcTestBuildIronMineRecipe() {
    }

    // Creates the build-iron-mine recipe (registration stays with the factory).
    public static OcEngineBuildRecipe create(@NonNull OcTestTypeContext context) {
        var buildIronMine = new OcEngineBuildRecipe(KEY,
                "oc.testplugin.build-recipe.build-iron-mine.description", 0L,
                context.get(OcTestIronMineBuilding.class, OcEngineBuilding.class));
        buildIronMine.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronIngotItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(2L)));
        return context.put(OcTestBuildIronMineRecipe.class, buildIronMine);
    }
}
