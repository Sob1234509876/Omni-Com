package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import lombok.NonNull;

// The classic smelt: two ore in, one ingot out. The recipe user (the smelter's assembly
// line) is wired by the factory after the smelter exists.
public final class OcTestSmeltIronRecipe {

    public static final String KEY = "oc.testplugin.recipe.smelt-iron";

    private OcTestSmeltIronRecipe() {
    }

    // Creates the smelt-iron recipe (registration stays with the factory).
    public static OcEngineRecipe create(@NonNull OcTestTypeContext context) {
        var smeltIron = new OcEngineRecipe(KEY,
                "oc.testplugin.recipe.smelt-iron.description", 0L);
        smeltIron.getInput().add(OcEngineItemStack.of(
                context.get(OcTestIronOreItem.class, OcEngineItem.class), OcEngineAmounts.natural(2L)));
        smeltIron.getOutput().add(OcEngineItemStack.of(
                context.get(OcTestIronIngotItem.class, OcEngineItem.class), OcEngineAmounts.natural(1L)));
        return context.put(OcTestSmeltIronRecipe.class, smeltIron);
    }
}
