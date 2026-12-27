package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.plugin.test.OcPlayerFactionTeam;
import io.github.sob1234509876.oc.plugin.test.render.OcTestAnimatedRender;
import lombok.NonNull;

// The soldier: the combat path carrier on the player faction, animated through the
// plugin's script render.
public final class OcTestSoldierEntity {

    public static final String KEY = "oc.testplugin.entity.soldier";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "soldier";

    private OcTestSoldierEntity() {
    }

    // Creates the soldier type (registration stays with the factory).
    public static OcEngineEntity create(@NonNull OcTestTypeContext context) {
        var soldier = new OcEngineEntity(KEY,
                "oc.testplugin.entity.soldier.description", 0L);
        soldier.setEntityType(EntityType.SOLDIER);
        soldier.setMaxSpeed(1d / 3d); // 用户要求全体降速 1/3（1 → 1/3）
        soldier.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        soldier.setRadius(0.3d);
        // 载员占位：士兵 5（车斗 100 → 最多 20 名）。
        soldier.setCrewSize(OcEngineAmounts.natural(5L));
        soldier.setMaxHealth(OcEngineAmounts.natural(200L));
        soldier.setMaxShield(OcEngineAmounts.ZERO);
        soldier.setTeam(context.get(OcPlayerFactionTeam.class, OcPlayerFactionTeam.class));
        soldier.setTexture(OcTestTypeResources.texture("entities", NAME));
        soldier.getTurrets().add(context.get(OcTestCannonTurret.class, OcEngineTurret.class));
        soldier.setRender(OcTestAnimatedRender.getInstance());
        return context.put(OcTestSoldierEntity.class, soldier);
    }
}
