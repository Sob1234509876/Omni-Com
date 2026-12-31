package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.plugin.test.OcPlayerFactionTeam;
import lombok.NonNull;

// The turret post: the building side of the turret and anti bullet paths. The base
// art rides the building texture, the barrel art the mounted cannon turret's.
public final class OcTestTurretPostBuilding {

    public static final String KEY = "oc.testplugin.building.turret-post";

    private OcTestTurretPostBuilding() {
    }

    // Creates the turret post type (registration stays with the factory).
    public static OcEngineBuilding create(@NonNull OcTestTypeContext context) {
        var turretPost = new OcEngineBuilding(KEY,
                "oc.testplugin.building.turret-post.description", 0L);
        turretPost.setMaxHealth(OcEngineAmounts.natural(300L));
        turretPost.setTexture(OcTestTypeResources.texture("buildings", "turret-post-base"));
        // 炮塔建筑必须挂玩家阵营：中立阵营不判任何人为敌，炮塔永远不会开火。
        turretPost.setTeam(context.get(OcPlayerFactionTeam.class, OcPlayerFactionTeam.class));
        turretPost.getTurrets().add(context.get(OcTestPostCannonTurret.class, OcEngineTurret.class));
        turretPost.getAntiBullet().add(context.get(OcTestLaserDefenseAntiBullet.class, OcEngineAntiBullet.class));
        return context.put(OcTestTurretPostBuilding.class, turretPost);
    }
}
