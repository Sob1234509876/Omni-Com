package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBullet;
import lombok.NonNull;

// The anti bullet battery: the Rust style laser defense — a close range battery that
// burns incoming shells out of the sky.
public final class OcTestLaserDefenseAntiBullet {

    public static final String KEY = "oc.testplugin.anti-bullet.laser-defense";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "laser-defense";

    private OcTestLaserDefenseAntiBullet() {
    }

    // Creates the laser defense type (registration stays with the factory).
    public static OcEngineAntiBullet create(@NonNull OcTestTypeContext context) {
        var laserDefense = new OcEngineAntiBullet(KEY,
                "oc.testplugin.anti-bullet.laser-defense.description", 0L);
        laserDefense.setRange(6d);
        laserDefense.setMaxPower(OcEngineAmounts.natural(50L));
        laserDefense.setPowerRegenerateRate(OcEngineAmounts.natural(5L));
        laserDefense.setTexture(OcTestTypeResources.texture("projectiles", NAME));
        return context.put(OcTestLaserDefenseAntiBullet.class, laserDefense);
    }
}
