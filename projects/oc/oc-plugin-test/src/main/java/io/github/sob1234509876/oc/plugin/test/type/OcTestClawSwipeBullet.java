package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import lombok.NonNull;

// The zombie's claws: a melee reach of about two tiles (lifespan x speed minus the
// terminal tick) and a five wound swing on a one second cooldown — twenty hits to fell
// the 100 health player, so the night pressure hurts without erasing an inattentive
// player outright.
public final class OcTestClawSwipeBullet {

    public static final String KEY = "oc.testplugin.bullet.claw-swipe";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "claw-swipe";

    private OcTestClawSwipeBullet() {
    }

    // Creates the claw swipe type (registration stays with the factory).
    public static OcEngineBullet create(@NonNull OcTestTypeContext context) {
        var clawSwipe = new OcEngineBullet(KEY,
                "oc.testplugin.bullet.claw-swipe.description", 0L);
        clawSwipe.setDamage(OcEngineAmounts.natural(5L));
        clawSwipe.setSpeed(1d);
        clawSwipe.setSplashDamage(OcEngineAmounts.ZERO);
        clawSwipe.setSplashRadius(0d);
        clawSwipe.setLifespan(3L);
        clawSwipe.setSize(0.25d);
        clawSwipe.setTexture(OcTestTypeResources.texture("projectiles", NAME));
        return context.put(OcTestClawSwipeBullet.class, clawSwipe);
    }
}
