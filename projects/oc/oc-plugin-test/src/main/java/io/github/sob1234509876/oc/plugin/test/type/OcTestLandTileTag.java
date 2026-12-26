package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// The land tag: names a tile as walkable ground, the surface semantics the content tiles and
// the noise generator bands carry.
public final class OcTestLandTileTag {

    public static final String KEY = "oc.testplugin.tile-tag.land";

    private OcTestLandTileTag() {
    }

    // Creates the land surface tag (registration stays with the factory).
    public static OcTestTileTag create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestLandTileTag.class, new OcTestTileTag(KEY,
                "oc.testplugin.tile-tag.land.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
