package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiAbsoluteEnemyTeam;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import lombok.NonNull;

// The hostile bodies: the night zombie (the cheap main force), the hellhound (the fast
// one) and the demon (the slow heavyweight with the hellfire turret). All three are
// SOLDIER bodies of the undead team; the zombie carries a melee claw pair (two tile
// reach, one wound every second) and the demon the hellfire turret. This class holds
// the hellhound.
public final class OcTestHellhoundEntity {

    public static final String KEY = "oc.testplugin.entity.hellhound";

    private OcTestHellhoundEntity() {
    }

    // Creates the hellhound type (registration stays with the factory).
    public static OcEngineEntity create(@NonNull OcTestTypeContext context) {
        var hellhound = new OcEngineEntity(KEY,
                "oc.testplugin.entity.hellhound.description", 0L);
        hellhound.setEntityType(EntityType.SOLDIER);
        hellhound.setMaxSpeed(4d / 9d); // 用户要求全体降速 1/3（4/3 → 4/9）
        hellhound.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        hellhound.setRadius(0.4d);
        hellhound.setMaxHealth(OcEngineAmounts.natural(80L));
        hellhound.setMaxShield(OcEngineAmounts.ZERO);
        hellhound.setTeam(context.get(OcTestUndeadTeam.class, OcEngineApiAbsoluteEnemyTeam.class));
        hellhound.setTexture(OcTestTypeResources.texture("entities", "hellhound"));
        return context.put(OcTestHellhoundEntity.class, hellhound);
    }
}
