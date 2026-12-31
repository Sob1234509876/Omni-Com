package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import lombok.NonNull;

// The demon's fire hurler bullet: the hellfire shell the fire hurler turret throws.
public final class OcTestHellfireBullet {

    public static final String KEY = "oc.testplugin.bullet.hellfire";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "hellfire";

    private OcTestHellfireBullet() {
    }

    // Creates the hellfire bullet type (registration stays with the factory).
    public static OcEngineBullet create(@NonNull OcTestTypeContext context) {
        var hellfire = new OcEngineBullet(KEY,
                "oc.testplugin.bullet.hellfire.description", 0L);
        hellfire.setDamage(OcEngineAmounts.natural(40L));
        hellfire.setSpeed(6d);
        hellfire.setSplashRadius(0d);
        hellfire.setLifespan(80L);
        hellfire.setSize(0.25d);
        hellfire.setTexture(OcTestTypeResources.texture("projectiles", NAME));
        return context.put(OcTestHellfireBullet.class, hellfire);
    }
}
