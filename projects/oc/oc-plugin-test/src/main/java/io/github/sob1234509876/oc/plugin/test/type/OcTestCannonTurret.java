package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import lombok.NonNull;

// The cannon turret: the shared blueprint mounted on the soldier and the turret post.
public final class OcTestCannonTurret {

    public static final String KEY = "oc.testplugin.turret.cannon-turret";

    private OcTestCannonTurret() {
    }

    // Creates the cannon turret type (registration stays with the factory).
    public static OcEngineTurret create(@NonNull OcTestTypeContext context) {
        var cannonTurret = new OcEngineTurret(KEY,
                "oc.testplugin.turret.cannon-turret.description", 0L,
                context.get(OcTestCannonShellBullet.class, OcEngineBullet.class));
        cannonTurret.setTicksPerAttack(5);
        cannonTurret.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        // The turret barrel art of the turret post; the cannon turret is the type mounted there.
        cannonTurret.setTexture(OcTestTypeResources.texture("buildings", "turret-post-turret"));
        return context.put(OcTestCannonTurret.class, cannonTurret);
    }
}
