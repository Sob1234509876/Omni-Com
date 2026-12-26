package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import lombok.NonNull;

// The player's sidearm turret: the weapon half of the ATTACK path, mounted on the player
// body so ATTACK on a hostile lands damage.
public final class OcTestSidearmTurret {

    public static final String KEY = "oc.testplugin.turret.player-sidearm";

    private OcTestSidearmTurret() {
    }

    // Creates the sidearm turret type (registration stays with the factory).
    public static OcEngineTurret create(@NonNull OcTestTypeContext context) {
        var sidearm = new OcEngineTurret(KEY,
                "oc.testplugin.turret.player-sidearm.description", 0L,
                context.get(OcTestSidearmShellBullet.class, OcEngineBullet.class));
        sidearm.setTicksPerAttack(5);
        sidearm.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        return context.put(OcTestSidearmTurret.class, sidearm);
    }
}
