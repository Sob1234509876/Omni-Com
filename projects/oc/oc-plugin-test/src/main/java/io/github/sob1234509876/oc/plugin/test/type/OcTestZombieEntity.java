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
// the night zombie.
public final class OcTestZombieEntity {

    public static final String KEY = "oc.testplugin.entity.zombie";

    private OcTestZombieEntity() {
    }

    // Creates the zombie type (registration stays with the factory).
    public static OcEngineEntity create(@NonNull OcTestTypeContext context) {
        var zombie = new OcEngineEntity(KEY,
                "oc.testplugin.entity.zombie.description", 0L);
        zombie.setEntityType(EntityType.SOLDIER);
        zombie.setMaxSpeed(1d / 9d); // 用户要求全体降速 1/3（1/3 → 1/9）
        zombie.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        zombie.setRadius(0.3d);
        zombie.setMaxHealth(OcEngineAmounts.natural(50L));
        zombie.setMaxShield(OcEngineAmounts.ZERO);
        zombie.setTeam(context.get(OcTestUndeadTeam.class, OcEngineApiAbsoluteEnemyTeam.class));
        zombie.setTexture(OcTestTypeResources.texture("entities", "zombie"));
        zombie.getTurrets().add(context.get(OcTestZombieClawTurret.class, OcEngineTurret.class));
        return context.put(OcTestZombieEntity.class, zombie);
    }
}
