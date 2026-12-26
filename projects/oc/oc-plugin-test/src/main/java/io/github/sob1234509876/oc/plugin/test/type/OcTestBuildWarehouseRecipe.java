package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import lombok.NonNull;

// The warehouse's BUILD recipe: two ore raise the storage hall. The recipe users (the two
// construction arms) are wired by the factory once both arms exist.
public final class OcTestBuildWarehouseRecipe {

    public static final String KEY = "oc.testplugin.build-recipe.build-warehouse";

    private OcTestBuildWarehouseRecipe() {
    }

    // Creates the build-warehouse recipe (registration stays with the factory).
    public static OcEngineBuildRecipe create(@NonNull OcTestTypeContext context) {
        var buildWarehouse = new OcEngineBuildRecipe(KEY,
                "oc.testplugin.build-recipe.build-warehouse.description", 0L,
                context.get(OcTestWarehouseBuilding.class, OcEngineBuilding.class));
        buildWarehouse.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronOreItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(2L)));
        return context.put(OcTestBuildWarehouseRecipe.class, buildWarehouse);
    }
}
