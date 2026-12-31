package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import lombok.NonNull;

// The player's sidearm shell: the weapon half of the ATTACK path — a modest marksman shell
// whose flight budget (lifespan x speed) derives the 40 tile range the combat system
// acquires targets with. Two hits drop the 50 health zombie body; the combat system
// sweeps the flight segment per tick, so the fast shell also lands on the bodies a
// chaser holds contact with.
public final class OcTestSidearmShellBullet {

    public static final String KEY = "oc.testplugin.bullet.sidearm-shell";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "sidearm-shell";

    private OcTestSidearmShellBullet() {
    }

    // Creates the sidearm shell type (registration stays with the factory).
    public static OcEngineBullet create(@NonNull OcTestTypeContext context) {
        var sidearmShell = new OcEngineBullet(KEY,
                "oc.testplugin.bullet.sidearm-shell.description", 0L);
        sidearmShell.setDamage(OcEngineAmounts.natural(25L));
        sidearmShell.setSpeed(5d);
        sidearmShell.setSplashDamage(OcEngineAmounts.ZERO);
        sidearmShell.setSplashRadius(0d);
        sidearmShell.setLifespan(8L);
        sidearmShell.setSize(0.25d);
        sidearmShell.setTexture(OcTestTypeResources.texture("projectiles", NAME));
        return context.put(OcTestSidearmShellBullet.class, sidearmShell);
    }
}
