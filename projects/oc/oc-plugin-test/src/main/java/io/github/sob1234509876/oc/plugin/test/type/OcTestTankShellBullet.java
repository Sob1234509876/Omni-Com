package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import lombok.NonNull;

// The tank shell carries an area share around the impact: half the direct damage
// splashes onto the strike target's camp within a two tile radius of the hit point,
// falling off with the squared relative distance (engine splash semantics — the
// shooter's enemies only).
public final class OcTestTankShellBullet {

    public static final String KEY = "oc.testplugin.bullet.tank-shell";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "tank-shell";

    private OcTestTankShellBullet() {
    }

    // Creates the tank shell type (registration stays with the factory).
    public static OcEngineBullet create(@NonNull OcTestTypeContext context) {
        var tankShell = new OcEngineBullet(KEY,
                "oc.testplugin.bullet.tank-shell.description", 0L);
        tankShell.setDamage(OcEngineAmounts.natural(60L));
        tankShell.setSpeed(4d);
        tankShell.setSplashDamage(OcEngineAmounts.natural(2L));
        tankShell.setSplashRadius(2d);
        tankShell.setPowerNeededToDestroy(OcEngineAmounts.natural(20L));
        tankShell.setLifespan(120L);
        tankShell.setSize(0.25d);
        tankShell.setTexture(OcTestTypeResources.texture("projectiles", NAME));
        return context.put(OcTestTankShellBullet.class, tankShell);
    }
}
