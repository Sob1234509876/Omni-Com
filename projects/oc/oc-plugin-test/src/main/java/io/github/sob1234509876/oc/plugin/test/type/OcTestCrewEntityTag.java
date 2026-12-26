package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityTag;
import lombok.NonNull;

// The entity tag the carrier and portal filters match on.
public final class OcTestCrewEntityTag {

    public static final String KEY = "oc.testplugin.entity-tag.crew";

    private OcTestCrewEntityTag() {
    }

    // Creates the crew filter tag (registration stays with the factory).
    public static OcEngineEntityTag create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestCrewEntityTag.class, new OcEngineEntityTag(KEY,
                "oc.testplugin.entity-tag.crew.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
