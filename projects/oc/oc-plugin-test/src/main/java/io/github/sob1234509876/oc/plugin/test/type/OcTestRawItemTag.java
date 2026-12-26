package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemTag;
import lombok.NonNull;

// The raw half of the classic filter vocabulary: the item tag that names the unsmelted ore.
public final class OcTestRawItemTag {

    public static final String KEY = "oc.testplugin.item-tag.raw";

    private OcTestRawItemTag() {
    }

    // Creates the raw filter tag (registration stays with the factory).
    public static OcEngineItemTag create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestRawItemTag.class, new OcEngineItemTag(KEY,
                "oc.testplugin.item-tag.raw.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
