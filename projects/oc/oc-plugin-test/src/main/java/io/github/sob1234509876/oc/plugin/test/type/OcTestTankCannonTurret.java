package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import lombok.NonNull;

// The tank cannon: the heavy turret mounted on the tank hull, rendered by the plugin's own
// tank render form (the turret art rides this type).
public final class OcTestTankCannonTurret {

    public static final String KEY = "oc.testplugin.turret.tank-cannon";

    private OcTestTankCannonTurret() {
    }

    // Creates the tank cannon type (registration stays with the factory).
    public static OcEngineTurret create(@NonNull OcTestTypeContext context) {
        var tankCannon = new OcEngineTurret(KEY,
                "oc.testplugin.turret.tank-cannon.description", 0L,
                context.get(OcTestTankShellBullet.class, OcEngineBullet.class));
        tankCannon.setTicksPerAttack(10);
        tankCannon.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        tankCannon.setRange(12d); // 用户要求坦克射程 12 Tile
        tankCannon.setTexture(OcTestTypeResources.texture("entities", "tank-turret"));
        return context.put(OcTestTankCannonTurret.class, tankCannon);
    }
}
