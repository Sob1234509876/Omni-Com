package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// The buildable tag: the ground constraint buildings want — the engine's order progress
// system drops any of its build orders whose anchor tile carries none of these tags.
public final class OcTestBuildableTileTag {

    public static final String KEY = "oc.testplugin.tile-tag.buildable";

    private OcTestBuildableTileTag() {
    }

    // Creates the buildable surface tag (registration stays with the factory).
    public static OcTestTileTag create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestBuildableTileTag.class, new OcTestTileTag(KEY,
                "oc.testplugin.tile-tag.buildable.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
