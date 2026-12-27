package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.plugin.test.OcPlayerFactionTeam;
import lombok.NonNull;

// The builder unit: the entity side of the BUILD path.
public final class OcTestBuilderUnitEntity {

    public static final String KEY = "oc.testplugin.entity.builder-unit";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "builder-unit";

    private OcTestBuilderUnitEntity() {
    }

    // Creates the builder unit type (registration stays with the factory).
    public static OcEngineEntity create(@NonNull OcTestTypeContext context) {
        var builderUnit = new OcEngineEntity(KEY,
                "oc.testplugin.entity.builder-unit.description", 0L);
        builderUnit.setEntityType(EntityType.PASSIVE);
        builderUnit.setMaxSpeed(1d / 9d); // 用户要求全体降速 1/3（1/3 → 1/9）
        builderUnit.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        builderUnit.setRadius(0.3d);
        // 载员占位：工程单位人形按 5 计（与士兵同；车斗 100 → 最多 20 个）。
        builderUnit.setCrewSize(OcEngineAmounts.natural(5L));
        builderUnit.setMaxHealth(OcEngineAmounts.natural(50L));
        builderUnit.setMaxShield(OcEngineAmounts.ZERO);
        builderUnit.setTeam(context.get(OcPlayerFactionTeam.class, OcPlayerFactionTeam.class));
        builderUnit.setTexture(OcTestTypeResources.texture("entities", NAME));
        builderUnit.getBuilders().add(context.get(OcTestBuilderUnitArm.class, OcEngineBuilder.class));
        var builderBag = new OcEngineInventory("oc.testplugin.inventory.builder-bag",
                "oc.testplugin.inventory.builder-bag.description", 0L);
        builderBag.setInputBus(true);
        builderBag.setOutputBus(true);
        builderBag.setSize(OcEngineAmounts.natural(200L));
        builderUnit.getInventories().add(builderBag);
        return context.put(OcTestBuilderUnitEntity.class, builderUnit);
    }
}
