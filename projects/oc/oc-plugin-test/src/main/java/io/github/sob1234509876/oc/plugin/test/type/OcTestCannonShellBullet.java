package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import lombok.NonNull;

// The turret pairs: shared blueprints mounted on the soldier, the tank and the turret post,
// registered under their keys. The cannon shell is the standard one, with the draft
// artwork wired as its texture URL.
public final class OcTestCannonShellBullet {

    public static final String KEY = "oc.testplugin.bullet.cannon-shell";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "cannon-shell";

    private OcTestCannonShellBullet() {
    }

    // Creates the cannon shell type (registration stays with the factory).
    public static OcEngineBullet create(@NonNull OcTestTypeContext context) {
        var cannonShell = new OcEngineBullet(KEY,
                "oc.testplugin.bullet.cannon-shell.description", 0L);
        cannonShell.setDamage(OcEngineAmounts.natural(25L));
        cannonShell.setSpeed(5d);
        cannonShell.setPowerNeededToDestroy(OcEngineAmounts.natural(10L));
        cannonShell.setLifespan(100L);
        cannonShell.setSize(0.25d);
        cannonShell.setTexture(OcTestTypeResources.texture("projectiles", NAME));
        return context.put(OcTestCannonShellBullet.class, cannonShell);
    }
}
