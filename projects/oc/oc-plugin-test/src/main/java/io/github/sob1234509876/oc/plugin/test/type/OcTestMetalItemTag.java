package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemTag;
import lombok.NonNull;

// The metal half of the classic filter vocabulary: the item tag the ore, the ingot and the
// smelt recipe's goods carry.
public final class OcTestMetalItemTag {

    public static final String KEY = "oc.testplugin.item-tag.metal";

    private OcTestMetalItemTag() {
    }

    // Creates the metal filter tag (registration stays with the factory).
    public static OcEngineItemTag create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestMetalItemTag.class, new OcEngineItemTag(KEY,
                "oc.testplugin.item-tag.metal.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
