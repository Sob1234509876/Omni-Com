package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.plugin.test.OcPlayerFactionTeam;
import io.github.sob1234509876.oc.plugin.test.render.OcTestTankRender;
import lombok.NonNull;

// The tank: the heavy combat unit rendered by the plugin's own render form — hull
// and turret sprites, with a set-environment command swinging the turret layer to
// the rotation the combat system writes on the turret instance. The hull art rides
// the entity texture, the turret art the tank cannon's.
public final class OcTestTankEntity {

    public static final String KEY = "oc.testplugin.entity.tank";

    private OcTestTankEntity() {
    }

    // Creates the tank type (registration stays with the factory).
    public static OcEngineEntity create(@NonNull OcTestTypeContext context) {
        var tank = new OcEngineEntity(KEY,
                "oc.testplugin.entity.tank.description", 0L);
        tank.setEntityType(EntityType.SOLDIER);
        tank.setMaxSpeed(1d / 9d); // 用户要求全体降速 1/3（1/3 → 1/9）
        tank.setRotationSpeed(1d / 20d); // 用户要求车体全速 2 秒转一圈（1/20 圈/tick）
        tank.setRadius(0.5d);
        // 载员占位：坦克 50（车斗 100 → 最多两辆）。
        tank.setCrewSize(OcEngineAmounts.natural(50L));
        tank.setMaxHealth(OcEngineAmounts.natural(500L));
        tank.setMaxShield(OcEngineAmounts.ZERO);
        tank.setTeam(context.get(OcPlayerFactionTeam.class, OcPlayerFactionTeam.class));
        tank.setTexture(OcTestTypeResources.texture("entities", "tank-hull"));
        tank.getTurrets().add(context.get(OcTestTankCannonTurret.class, OcEngineTurret.class));
        tank.setRender(OcTestTankRender.getInstance());
        return context.put(OcTestTankEntity.class, tank);
    }
}
