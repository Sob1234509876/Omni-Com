package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import lombok.NonNull;

// The turret post's cannon: the soldier's cannon on a fixed emplacement, reaching twice as far
// (range is the type's own figure here, not the shell's flight distance).
public final class OcTestPostCannonTurret {

    public static final String KEY = "oc.testplugin.turret.post-cannon";

    private OcTestPostCannonTurret() {
    }

    // Creates the turret post cannon type (registration stays with the factory).
    public static OcEngineTurret create(@NonNull OcTestTypeContext context) {
        var postCannon = new OcEngineTurret(KEY,
                "oc.testplugin.turret.post-cannon.description", 0L,
                context.get(OcTestCannonShellBullet.class, OcEngineBullet.class));
        postCannon.setTicksPerAttack(5);
        postCannon.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        postCannon.setRange(16d); // 用户要求炮塔射程 16 Tile
        // The turret barrel art of the turret post; this cannon is the type mounted there.
        postCannon.setTexture(OcTestTypeResources.texture("buildings", "turret-post-turret"));
        return context.put(OcTestPostCannonTurret.class, postCannon);
    }
}
