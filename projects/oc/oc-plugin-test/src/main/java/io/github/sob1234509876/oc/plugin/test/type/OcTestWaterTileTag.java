package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// The water tag: names the blocked surface the engine passability already keys on through
// the tile key.
public final class OcTestWaterTileTag {

    public static final String KEY = "oc.testplugin.tile-tag.water";

    private OcTestWaterTileTag() {
    }

    // Creates the water surface tag (registration stays with the factory).
    public static OcTestTileTag create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestWaterTileTag.class, new OcTestTileTag(KEY,
                "oc.testplugin.tile-tag.water.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
