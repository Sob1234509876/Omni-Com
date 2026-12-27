package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// The arsenal: the military factory that assembles every unit of the player faction — player,
// engineer, soldier, tank and base truck. A two by two building with its own charge floor and
// the arsenal assembler, rendered with the draft art. The warehouse is pure storage and trains
// nothing; unit production lives here.
public final class OcTestArsenalBuilding {

    public static final String KEY = "oc.testplugin.building.arsenal";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "arsenal";

    private OcTestArsenalBuilding() {
    }

    // Creates the arsenal type (registration stays with the factory).
    public static OcEngineBuilding create(@NonNull OcTestTypeContext context) {
        var arsenal = new OcEngineBuilding(KEY,
                "oc.testplugin.building.arsenal.description", 0L);
        arsenal.setWidth(2);
        arsenal.setHeight(2);
        arsenal.setMaxHealth(OcEngineAmounts.natural(500L));
        var stock = new OcEngineInventory("oc.testplugin.inventory.arsenal-stock",
                "oc.testplugin.inventory.arsenal-stock.description", 0L);
        stock.setInputBus(true);
        stock.setOutputBus(true);
        stock.setSize(OcEngineAmounts.natural(1000L));
        arsenal.getInventories().add(stock);
        arsenal.getFactories().add(context.get(OcTestArsenalAssembler.class, OcEngineFactory.class));
        arsenal.setTexture(OcTestTypeResources.texture("buildings", NAME));
        // The arsenal sits on buildable ground like the warehouse and the smelter — the build
        // order ground check drops anchor tiles that carry none of these tags.
        arsenal.getTilesCanBeOn().add(context.get(OcTestBuildableTileTag.class, OcTestTileTag.class));
        return context.put(OcTestArsenalBuilding.class, arsenal);
    }
}
