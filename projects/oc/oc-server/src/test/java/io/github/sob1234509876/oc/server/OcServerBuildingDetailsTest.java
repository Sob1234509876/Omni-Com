package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The building component summary: the converter fills factory/inventories from the live
// building components (the same shapes the entity payload carries), so the selection panel's
// production slot and the stock floor render off the rows the client already receives. One
// behaviour group per @Test.
class OcServerBuildingDetailsTest {

    @Test
    @DisplayName("工厂与库存摘要：componentId、batchSize/speed 随行，闲置时 recipeName 为 null")
    void factoryAndInventorySummariesRideTheBuildingRow() {
        var fx = OcServerTestSupport.fixture();
        var plant = spawnPlant(fx, 10);

        OcServerApiBuilding dto = fx.engineService.building(plant);
        var factory = (OcEngineFactoryInstance) plant.getFactories().get(0);
        assertTrue(dto.getFactory() != null, "the mounted factory rides the row");
        assertEquals(OcServerEngineService.apiId(factory.getId()), dto.getFactory().getId(),
                "the PRODUCE/TRAIN componentId slot");
        assertEquals("2", dto.getFactory().getBatchSize());
        assertEquals("1", dto.getFactory().getSpeedMultiplier());
        assertNull(dto.getFactory().getRecipeName(), "the idle queue names no recipe");

        assertEquals(1, dto.getInventories().size());
        assertEquals(OcServerEngineService.apiId(plant.getInventories().get(0).getId()),
                dto.getInventories().get(0).getId(), "the TRANSFER inventory id slot");
        assertFalse(dto.getInventories().get(0).isTruncated());
    }

    @Test
    @DisplayName("无工厂建筑：factory 槽位为 null，库存摘要照常随行")
    void aFactorylessBuildingNullsTheFactorySlot() {
        var fx = OcServerTestSupport.fixture();
        var store = spawnPlant(fx, 12);
        store.getFactories().clear();

        OcServerApiBuilding dto = fx.engineService.building(store);
        assertNull(dto.getFactory(), "no factory mounted, no factory slot");
        assertEquals(1, dto.getInventories().size());
    }

    @Test
    @DisplayName("库存截断与条目：地板条目按名字/数量随行，超过 8 条截断并置 truncated")
    void inventorySummariesTruncateLongFloors() {
        var fx = OcServerTestSupport.fixture();
        var store = spawnPlant(fx, 14);
        var floor = (OcEngineInventoryInstance) store.getInventories().get(0);
        var ore = (OcEngineItem) fx.engine.registryOf(OcEngineApiItem.class)
                .get(OcEngine.IRON_ORE_ITEM_KEY);
        OcEngineInventoryAccess.put(floor, ore, OcEngineAmounts.natural(50L));
        for (int i = 0; i < 9; i++) {
            var item = new OcEngineItem("bulk-item-" + i, "bulk", 0L,
                    OcEngineTextures.DEFAULT_TEXTURE);
            OcEngineInventoryAccess.put(floor, item, OcEngineAmounts.natural(1L));
        }

        OcServerApiBuilding dto = fx.engineService.building(store);
        var entries = dto.getInventories().get(0).getItems();
        assertEquals(OcServerEngineService.INVENTORY_ITEMS_CAP, entries.size(),
                "ten entries truncate to eight");
        assertTrue(dto.getInventories().get(0).isTruncated());
        assertEquals(OcEngine.IRON_ORE_ITEM_KEY, entries.get(0).getName());
        assertEquals("50", entries.get(0).getAmount());
    }

    @Test
    @DisplayName("执行中的生产订单回填 recipeName")
    void theExecutingOrderNamesItsRecipe() {
        var fx = OcServerTestSupport.fixture();
        var plant = spawnPlant(fx, 16);
        var factory = (OcEngineFactoryInstance) plant.getFactories().get(0);
        var recipe = (OcEngineRecipe) fx.engine.registryOf(OcEngineApiRecipe.class)
                .values().iterator().next();
        OcEngineInstances.offerProduction(factory, recipe,
                OcGggBigIntegerNumber.of(BigInteger.ONE));
        fx.engine.tick();

        OcServerApiBuilding dto = fx.engineService.building(plant);
        assertTrue(dto.getFactory() != null);
        assertEquals(recipe.getNameKey(), dto.getFactory().getRecipeName(),
                "the executing production order names its recipe");
    }

    // A factory plant of the fixture's own: one factory and one stock floor, placed the way the
    // build flow places buildings (location first, then the chunk write).
    private OcEngineBuildingInstance spawnPlant(OcServerTestSupport.Fixture fx, long tile) {
        var type = new OcEngineBuilding("detail-plant", "test plant", 0L);
        type.setMaxHealth(OcEngineAmounts.natural(500L));
        var floor = new OcEngineInventory("detail-floor", "test floor", 0L);
        floor.setInputBus(true);
        floor.setOutputBus(true);
        type.getInventories().add(floor);
        var factory = new OcEngineFactory("detail-line", "test assembly line", 0L);
        factory.setBatchSize(OcGggBigIntegerNumber.of(BigInteger.TWO));
        factory.setSpeedMultiplier(OcGggBigIntegerNumber.of(BigInteger.ONE));
        type.getFactories().add(factory);

        var instance = OcEngineInstances.instantiate(fx.engine, type);
        OcEngineDimension dimension = fx.engine.dimensions().get(0);
        instance.setLocation(new OcEngineLocation(dimension, tile, tile));
        OcEngineChunk chunk = dimension.loadChunk(
                Math.floorDiv(tile, OcEngineApiChunk.DEFAULT_WIDTH),
                Math.floorDiv(tile, OcEngineApiChunk.DEFAULT_HEIGHT));
        chunk.placeBuilding(instance);
        ((OcEngineFactoryInstance) instance.getFactories().get(0)).setOwner(instance);
        return instance;
    }

}
