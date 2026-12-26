package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import io.github.sob1234509876.oc.plugin.test.render.OcTestSingleColorRender;
import lombok.NonNull;

// The smelter: the production path on a building, rendered flat colored, and the
// recipe user the smelt-iron recipe hangs on.
public final class OcTestSmelterBuilding {

    public static final String KEY = "oc.testplugin.building.smelter";

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = "smelter";

    // The smelter's flat fill look (the plugin written single color render form).
    public static final String COLOR = "#8a4b20";

    private OcTestSmelterBuilding() {
    }

    // Creates the smelter type (registration stays with the factory).
    public static OcEngineBuilding create(@NonNull OcTestTypeContext context) {
        var smelter = new OcEngineBuilding(KEY,
                "oc.testplugin.building.smelter.description", 0L);
        smelter.setWidth(2);
        smelter.setHeight(2);
        smelter.setMaxHealth(OcEngineAmounts.natural(400L));
        var smelterStock = new OcEngineInventory("oc.testplugin.inventory.smelter-stock",
                "oc.testplugin.inventory.smelter-stock.description", 0L);
        smelterStock.setInputBus(true);
        smelterStock.setOutputBus(true);
        smelterStock.setSize(OcEngineAmounts.natural(500L));
        smelter.getInventories().add(smelterStock);
        smelter.getFactories().add(context.get(OcTestSmelterAssembler.class, OcEngineFactory.class));
        smelter.setTexture(OcTestTypeResources.texture("buildings", NAME));
        smelter.setRender(OcTestSingleColorRender.of(COLOR));
        // The smelter sits on buildable ground like the warehouse — the build order ground
        // check drops anchor tiles that carry none of these tags.
        smelter.getTilesCanBeOn().add(context.get(OcTestBuildableTileTag.class, OcTestTileTag.class));
        return context.put(OcTestSmelterBuilding.class, smelter);
    }
}
