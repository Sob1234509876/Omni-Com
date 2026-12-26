package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import lombok.NonNull;

// The turret post's BUILD recipe: ten ingots raise a turret post (the fortress's gun).
public final class OcTestBuildTurretPostRecipe {

    public static final String KEY = "oc.testplugin.build-recipe.build-turret-post";

    private OcTestBuildTurretPostRecipe() {
    }

    // Creates the build-turret-post recipe (registration stays with the factory).
    public static OcEngineBuildRecipe create(@NonNull OcTestTypeContext context) {
        var buildTurretPost = new OcEngineBuildRecipe(KEY,
                "oc.testplugin.build-recipe.build-turret-post.description", 0L,
                context.get(OcTestTurretPostBuilding.class, OcEngineBuilding.class));
        buildTurretPost.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronIngotItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(10L)));
        return context.put(OcTestBuildTurretPostRecipe.class, buildTurretPost);
    }
}
