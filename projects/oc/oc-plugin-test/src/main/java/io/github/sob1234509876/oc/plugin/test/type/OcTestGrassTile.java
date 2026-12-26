package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// The grass tile: it carries the land tag and alone among the content tiles adds the
// buildable one; the draft artwork rides along as the texture URL.
public final class OcTestGrassTile {

    public static final String KEY = "oc.testplugin.tile.grass";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "grass";

    private OcTestGrassTile() {
    }

    // Creates the grass tile (registration stays with the factory).
    public static OcEngineTile create(@NonNull OcTestTypeContext context) {
        var grass = new OcEngineTile(KEY,
                "oc.testplugin.tile.grass.description", 0L, "#7cb342");
        grass.getTags().add(context.get(OcTestLandTileTag.class, OcTestTileTag.class));
        grass.getTags().add(context.get(OcTestBuildableTileTag.class, OcTestTileTag.class));
        grass.setTexture(OcTestTypeResources.texture("tiles", NAME));
        return context.put(OcTestGrassTile.class, grass);
    }
}
