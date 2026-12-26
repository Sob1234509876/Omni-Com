package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import lombok.NonNull;

// The zombie claw turret: the melee claw pair the zombie body carries (two tile reach, one
// wound every second).
public final class OcTestZombieClawTurret {

    public static final String KEY = "oc.testplugin.turret.zombie-claws";

    private OcTestZombieClawTurret() {
    }

    // Creates the zombie claws turret type (registration stays with the factory).
    public static OcEngineTurret create(@NonNull OcTestTypeContext context) {
        var clawTurret = new OcEngineTurret(KEY,
                "oc.testplugin.turret.zombie-claws.description", 0L,
                context.get(OcTestClawSwipeBullet.class, OcEngineBullet.class));
        clawTurret.setTicksPerAttack(20);
        clawTurret.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        return context.put(OcTestZombieClawTurret.class, clawTurret);
    }
}
