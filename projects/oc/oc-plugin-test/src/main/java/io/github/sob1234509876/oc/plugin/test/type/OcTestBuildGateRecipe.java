package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import lombok.NonNull;

// The gate's BUILD recipe (recipe #7): 20 ingots + 20 ore raise the gate site. The
// portalSite/portalType pair makes advanceBuild's completion branch tear the site down
// and spawnPortal the gate instead (unpaired → FIFO pairing with the oldest unpaired
// gate).
public final class OcTestBuildGateRecipe {

    public static final String KEY = "oc.testplugin.build-recipe.build-gate";

    private OcTestBuildGateRecipe() {
    }

    // Creates the build-gate recipe; the construction arms are its users, like on the
    // other buildings (registration stays with the factory).
    public static OcEngineBuildRecipe create(@NonNull OcTestTypeContext context) {
        var buildGate = new OcEngineBuildRecipe(KEY,
                "oc.testplugin.build-recipe.build-gate.description", 0L,
                context.get(OcTestGateSiteBuilding.class, OcEngineBuilding.class));
        buildGate.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronIngotItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(20L)));
        buildGate.getInput()
                .add(OcEngineItemStack.of(context.get(OcTestIronOreItem.class, OcEngineItem.class),
                        OcEngineAmounts.natural(20L)));
        buildGate.setPortalSite(true);
        buildGate.setPortalType(context.get(OcTestGatePortal.class, OcEnginePortal.class));
        buildGate.getRecipeUsers().add(context.get(OcTestPlayerBuilderArm.class, OcEngineBuilder.class));
        buildGate.getRecipeUsers().add(context.get(OcTestBuilderUnitArm.class, OcEngineBuilder.class));
        return context.put(OcTestBuildGateRecipe.class, buildGate);
    }
}
