package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemTag;
import lombok.NonNull;

// Items: the engine ships the ore/ingot pair as built-in starting goods, so the plugin
// enriches those registry entries in place — the filter tags and the approved draft
// icons — instead of replacing them with its own copies. This class holds the ore.
public final class OcTestIronOreItem {

    // The engine's built-in key: the plugin enriches the registry entry in place.
    public static final String KEY = OcEngine.IRON_ORE_ITEM_KEY;

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = OcEngine.IRON_ORE_ITEM_NAME;

    private OcTestIronOreItem() {
    }

    // Enriches the engine's built-in ore entry with the filter tags and the draft icon;
    // the entry stays the registry's own object.
    public static OcEngineItem create(@NonNull OcTestTypeContext context) {
        var ironOre = (OcEngineItem) context.getEngine().registryOf(OcEngineApiItem.class)
                .get(KEY);
        ironOre.getTags().add(context.get(OcTestMetalItemTag.class, OcEngineItemTag.class));
        ironOre.getTags().add(context.get(OcTestRawItemTag.class, OcEngineItemTag.class));
        ironOre.setIcon(OcTestTypeResources.texture("items", NAME));
        return context.put(OcTestIronOreItem.class, ironOre);
    }
}
