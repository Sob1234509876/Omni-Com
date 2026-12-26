package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// The warehouse: the engine's built-in storage hall enriched with the draft art, the
// assembly line that trains entities and the buildable ground constraint. The stock
// floor (footprint, health, inventory) is already the built-in's.
public final class OcTestWarehouseBuilding {

    // The engine's built-in key: the plugin enriches the registry entry in place.
    public static final String KEY = OcEngine.WAREHOUSE_BUILDING_KEY;

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = OcEngine.WAREHOUSE_BUILDING_NAME;

    private OcTestWarehouseBuilding() {
    }

    // Enriches the engine's built-in warehouse entry; the entry stays the registry's own
    // object.
    public static OcEngineBuilding create(@NonNull OcTestTypeContext context) {
        var warehouse = (OcEngineBuilding) context.getEngine()
                .registryOf(OcEngineApiBuilding.class).get(KEY);
        warehouse.setTexture(OcTestTypeResources.texture("buildings", NAME));
        warehouse.getFactories().add(context.get(OcTestWarehouseAssembler.class, OcEngineFactory.class));
        // Tile surface semantics as content data: the warehouse wants buildable ground — the
        // engine's order progress system drops any of its build orders whose anchor tile
        // carries none of these tags.
        warehouse.getTilesCanBeOn().add(context.get(OcTestBuildableTileTag.class, OcTestTileTag.class));
        return context.put(OcTestWarehouseBuilding.class, warehouse);
    }
}
