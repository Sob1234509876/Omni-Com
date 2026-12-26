package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import lombok.NonNull;

// The builder unit's construction arm: the builder component mounted on the builder unit,
// the second of the two arms the build recipes mount their users on. It shares its key
// with the player's arm — the instances are per body, the name is the same component kind.
public final class OcTestBuilderUnitArm {

    public static final String KEY = "oc.testplugin.builder.builder-arm";

    private OcTestBuilderUnitArm() {
    }

    // Creates the builder unit's construction arm component.
    public static OcEngineBuilder create(@NonNull OcTestTypeContext context) {
        var builderArm = new OcEngineBuilder(KEY,
                "oc.testplugin.builder.builder-arm.description", 0L);
        builderArm.setSpeed(OcEngineAmounts.natural(5L));
        return context.put(OcTestBuilderUnitArm.class, builderArm);
    }
}
