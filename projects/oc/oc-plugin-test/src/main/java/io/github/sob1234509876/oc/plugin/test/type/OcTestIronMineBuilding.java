package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import lombok.NonNull;

// The iron mine: a one by one hole in the ground with its own stock floor. The
// auto production is not content data but the plugin's iron mine task (submitted in
// onRegister), which feeds the first non full inventory one ore per sweep.
public final class OcTestIronMineBuilding {

    public static final String KEY = "oc.testplugin.building.iron-mine";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "iron-mine";

    private OcTestIronMineBuilding() {
    }

    // Creates the iron mine type (registration stays with the factory).
    public static OcEngineBuilding create(@NonNull OcTestTypeContext context) {
        var ironMine = new OcEngineBuilding(KEY,
                "oc.testplugin.building.iron-mine.description", 0L);
        ironMine.setMaxHealth(OcEngineAmounts.natural(200L));
        ironMine.setTexture(OcTestTypeResources.texture("buildings", NAME));
        var mineStock = new OcEngineInventory("oc.testplugin.inventory.mine-stock",
                "oc.testplugin.inventory.mine-stock.description", 0L);
        mineStock.setInputBus(true);
        mineStock.setOutputBus(true);
        mineStock.setSize(OcEngineAmounts.natural(500L));
        ironMine.getInventories().add(mineStock);
        return context.put(OcTestIronMineBuilding.class, ironMine);
    }
}
