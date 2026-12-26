package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import lombok.NonNull;

// The player's construction arm: the builder component mounted on the player body, one of
// the two arms the build recipes mount their users on. It shares its key with the builder
// unit's arm — the instances are per body, the name is the same component kind.
public final class OcTestPlayerBuilderArm {

    public static final String KEY = "oc.testplugin.builder.builder-arm";

    private OcTestPlayerBuilderArm() {
    }

    // Creates the player's construction arm component.
    public static OcEngineBuilder create(@NonNull OcTestTypeContext context) {
        var playerArm = new OcEngineBuilder(KEY,
                "oc.testplugin.builder.builder-arm.description", 0L);
        playerArm.setSpeed(OcEngineAmounts.natural(5L));
        return context.put(OcTestPlayerBuilderArm.class, playerArm);
    }
}
