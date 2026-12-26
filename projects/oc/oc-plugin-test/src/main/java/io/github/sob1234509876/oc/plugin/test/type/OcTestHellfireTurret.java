package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import lombok.NonNull;

// The hellfire turret: the demon's fire hurler, the slow heavyweight's ranged answer.
public final class OcTestHellfireTurret {

    public static final String KEY = "oc.testplugin.turret.hellfire-turret";

    private OcTestHellfireTurret() {
    }

    // Creates the hellfire turret type (registration stays with the factory).
    public static OcEngineTurret create(@NonNull OcTestTypeContext context) {
        var hellfireTurret = new OcEngineTurret(KEY,
                "oc.testplugin.turret.hellfire-turret.description", 0L,
                context.get(OcTestHellfireBullet.class, OcEngineBullet.class));
        hellfireTurret.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        return context.put(OcTestHellfireTurret.class, hellfireTurret);
    }
}
