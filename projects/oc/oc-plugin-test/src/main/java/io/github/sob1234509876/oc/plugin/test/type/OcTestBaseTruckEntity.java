package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrier;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityTag;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.plugin.test.OcPlayerFactionTeam;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// Movement speeds are tuned down to a third of the classic values: at one tile per tick
// the bodies crossed the map faster than the client's interpolation could follow and the
// night pressure overwhelmed the base before the player could react. Keep the relative
// pace between the unit classes (hellhound > demon = truck > soldier > slow bodies).
//
// The base truck: the supply vehicle with one carrier component whose white list
// only accepts crew tagged entities (the HasFilter path), plus its own bag. The bed has 100
// crew slots and counts crewSize: tank 50 (two tanks), soldier/humanoids 5 (twenty), base truck
// 1000 (never fits, so a truck cannot board another truck).
public final class OcTestBaseTruckEntity {

    public static final String KEY = "oc.testplugin.entity.base-truck";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "base-truck";

    private OcTestBaseTruckEntity() {
    }

    // Creates the base truck type (registration stays with the factory).
    public static OcEngineEntity create(@NonNull OcTestTypeContext context) {
        var baseTruck = new OcEngineEntity(KEY,
                "oc.testplugin.entity.base-truck.description", 0L);
        baseTruck.setEntityType(EntityType.PASSIVE);
        baseTruck.setMaxSpeed(2d / 9d); // 用户要求全体降速 1/3（2/3 → 2/9）
        baseTruck.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        baseTruck.setRadius(0.3d);
        // 载员占位：卡车 1000 > 车斗 100 → 卡车无法登入另一辆卡车（订单在容量判定处被丢弃）。
        baseTruck.setCrewSize(OcEngineAmounts.natural(1000L));
        baseTruck.setMaxHealth(OcEngineAmounts.natural(50L));
        baseTruck.setMaxShield(OcEngineAmounts.ZERO);
        baseTruck.setTeam(context.get(OcPlayerFactionTeam.class, OcPlayerFactionTeam.class));
        baseTruck.setTexture(OcTestTypeResources.texture("entities", NAME));
        baseTruck.getTags().add(context.get(OcTestCrewEntityTag.class, OcEngineEntityTag.class));
        baseTruck.getTilesCanBeOn().add(context.get(OcTestLandTileTag.class, OcTestTileTag.class));
        var truckBed = new OcEngineCarrier("oc.testplugin.carrier.truck-bed",
                "oc.testplugin.carrier.truck-bed.description", 0L);
        truckBed.setMaxSize(OcEngineAmounts.natural(100L));
        truckBed.getEntityWhiteList().add(context.get(OcTestCrewEntityTag.class, OcEngineEntityTag.class));
        baseTruck.getCarriers().add(truckBed);
        var truckBag = new OcEngineInventory("oc.testplugin.inventory.base-truck-bag",
                "oc.testplugin.inventory.base-truck-bag.description", 0L);
        truckBag.setInputBus(true);
        truckBag.setOutputBus(true);
        truckBag.setSize(OcEngineAmounts.natural(500L));
        baseTruck.getInventories().add(truckBag);
        return context.put(OcTestBaseTruckEntity.class, baseTruck);
    }
}
