package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// The water tile: it stays off the land and buildable tags — its water tag names it as the
// blocked surface the engine passability already keys on through the tile key. The draft
// artwork rides along as the texture URL.
public final class OcTestWaterTile {

    public static final String KEY = "oc.testplugin.tile.water";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "water";

    private OcTestWaterTile() {
    }

    // Creates the water tile (registration stays with the factory).
    public static OcEngineTile create(@NonNull OcTestTypeContext context) {
        var water = new OcEngineTile(KEY,
                "oc.testplugin.tile.water.description", 0L, "#2196f3");
        water.getTags().add(context.get(OcTestWaterTileTag.class, OcTestTileTag.class));
        water.setTexture(OcTestTypeResources.texture("tiles", NAME));
        return context.put(OcTestWaterTile.class, water);
    }
}
