package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiAbsoluteEnemyTeam;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import lombok.NonNull;

// The hostile bodies: the night zombie (the cheap main force), the hellhound (the fast
// one) and the demon (the slow heavyweight with the hellfire turret). All three are
// SOLDIER bodies of the undead team; the zombie carries a melee claw pair (two tile
// reach, one wound every second) and the demon the hellfire turret. This class holds
// the demon.
public final class OcTestDemonEntity {

    public static final String KEY = "oc.testplugin.entity.demon";

    private OcTestDemonEntity() {
    }

    // Creates the demon type (registration stays with the factory).
    public static OcEngineEntity create(@NonNull OcTestTypeContext context) {
        var demon = new OcEngineEntity(KEY,
                "oc.testplugin.entity.demon.description", 0L);
        demon.setEntityType(EntityType.SOLDIER);
        demon.setMaxSpeed(2d / 9d); // 用户要求全体降速 1/3（2/3 → 2/9）
        demon.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        demon.setRadius(0.5d);
        demon.setMaxHealth(OcEngineAmounts.natural(300L));
        demon.setMaxShield(OcEngineAmounts.ZERO);
        demon.getTurrets().add(context.get(OcTestHellfireTurret.class, OcEngineTurret.class));
        demon.setTeam(context.get(OcTestUndeadTeam.class, OcEngineApiAbsoluteEnemyTeam.class));
        demon.setTexture(OcTestTypeResources.texture("entities", "demon"));
        return context.put(OcTestDemonEntity.class, demon);
    }
}
