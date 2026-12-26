package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.logistic.OcEnginePipe;
import lombok.NonNull;

// The logistic pipe: the flow budget carrier, with the draft artwork wired as its texture
// URL.
public final class OcTestIronPipe {

    public static final String KEY = "oc.testplugin.pipe.iron-pipe";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "iron-pipe";

    private OcTestIronPipe() {
    }

    // Creates the iron pipe type (registration stays with the factory).
    public static OcEnginePipe create(@NonNull OcTestTypeContext context) {
        var ironPipe = new OcEnginePipe(KEY,
                "oc.testplugin.pipe.iron-pipe.description", 0L);
        ironPipe.setMaxFlow(OcEngineAmounts.natural(10L));
        ironPipe.setFlowRegenerationRate(OcEngineAmounts.natural(3L));
        ironPipe.setTexture(OcTestTypeResources.texture("projectiles", NAME));
        return context.put(OcTestIronPipe.class, ironPipe);
    }
}
