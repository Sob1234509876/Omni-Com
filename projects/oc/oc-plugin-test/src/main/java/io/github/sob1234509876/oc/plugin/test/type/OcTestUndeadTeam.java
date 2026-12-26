package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiAbsoluteEnemyTeam;
import lombok.NonNull;

// The undead faction: an absolute enemy team of its own (hostile to every non undead team,
// allied with itself), colored the dark purple the client keys hostile bodies on.
public final class OcTestUndeadTeam {

    public static final String KEY = "oc.testplugin.team.undead";

    private OcTestUndeadTeam() {
    }

    // Creates the undead team (registration stays with the factory).
    public static OcEngineApiAbsoluteEnemyTeam create(@NonNull OcTestTypeContext context) {
        var undead = new OcEngineApiAbsoluteEnemyTeam(KEY,
                "oc.testplugin.team.undead.description");
        undead.setColor(0xff8a2be2);
        undead.setCreationTime(0L);
        return context.put(OcTestUndeadTeam.class, undead);
    }
}
