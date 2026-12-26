package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityTag;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import lombok.NonNull;

// The portal with a crew filter, with the draft artwork wired as its texture URL: its
// whitelist admits exactly the crew tagged bodies, so every unit the player commands can
// cross while the undead stay locked out.
public final class OcTestGatePortal {

    public static final String KEY = "oc.testplugin.portal.gate";

    private OcTestGatePortal() {
    }

    // Creates the gate portal type (registration stays with the factory).
    public static OcEnginePortal create(@NonNull OcTestTypeContext context) {
        var gate = new OcEnginePortal(KEY,
                "oc.testplugin.portal.gate.description", 0L);
        gate.setMaxFlow(OcEngineAmounts.natural(20L));
        gate.setFlowRegenerationRate(OcEngineAmounts.natural(1L));
        gate.setRate(10);
        gate.setTexture(OcTestTypeResources.texture("projectiles", "gate-portal"));
        gate.getEntityWhiteList().add(context.get(OcTestCrewEntityTag.class, OcEngineEntityTag.class));
        return context.put(OcTestGatePortal.class, gate);
    }
}
