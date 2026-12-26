package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// The dirt road tile: it carries the land tag and the draft artwork rides along as the
// texture URL, like on every content tile.
public final class OcTestRoadTile {

    public static final String KEY = "oc.testplugin.tile.road";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "road";

    private OcTestRoadTile() {
    }

    // Creates the road tile (registration stays with the factory).
    public static OcEngineTile create(@NonNull OcTestTypeContext context) {
        var road = new OcEngineTile(KEY,
                "oc.testplugin.tile.road.description", 0L, "#8b6f47");
        road.getTags().add(context.get(OcTestLandTileTag.class, OcTestTileTag.class));
        road.setTexture(OcTestTypeResources.texture("tiles", NAME));
        return context.put(OcTestRoadTile.class, road);
    }
}
