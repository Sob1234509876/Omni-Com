package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrier;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The entity component summary: the converter fills factory/carrier/inventories/builder from
// the live instance components, so the selection panel's sections render off the rows the
// client already receives. One behaviour group per @Test.
class OcServerEntityDetailsTest {

    @Test
    @DisplayName("玩家实体：inventory 摘要随行，无 factory/carrier/builder 时槽位为 null")
    void playerCarriesInventorySummary() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);

        // Stock the bag so the summary carries real entries.
        var ore = (OcEngineItem) fx.engine.registryOf(OcEngineApiItem.class)
                .get(OcEngine.IRON_ORE_ITEM_KEY);
        OcEngineInventoryAccess.put((OcEngineInventoryInstance) player.getInventories().get(0),
                ore, OcEngineAmounts.natural(7L));

        OcServerApiEntity dto = fx.engineService.entity(player);
        assertNull(dto.getFactory(), "the player builds through no factory");
        assertNull(dto.getCarriers(), "the player carries no vehicle hold");
        // The server test content's plain player body mounts no builder arm (the test plugin's
        // engineer-fighter variant does — the builder summary pins on the drone below).
        assertNull(dto.getBuilder());
        assertEquals(1, dto.getInventories().size());
        var bag = dto.getInventories().get(0);
        assertEquals(OcServerEngineService.apiId(player.getInventories().get(0).getId()), bag.getId());
        assertFalse(bag.isTruncated(), "a small bag truncates nothing");
        assertEquals(1, bag.getItems().size());
        assertEquals(OcEngine.IRON_ORE_ITEM_KEY, bag.getItems().get(0).getName());
        assertEquals("7", bag.getItems().get(0).getAmount());
    }

    @Test
    @DisplayName("工厂摘要：batchSize/speed 随行，执行中的生产订单回填 recipeName；builder 摘要随行")
    void factorySummaryCarriesTheExecutingRecipe() {
        var fx = OcServerTestSupport.fixture();
        var drone = spawnFactoryDrone(fx);
        var factory = (OcEngineFactoryInstance) drone.getFactories().get(0);

        OcServerApiEntity dto = fx.engineService.entity(drone);
        assertNotNull(dto.getFactory());
        assertEquals(OcServerEngineService.apiId(factory.getId()), dto.getFactory().getId());
        assertEquals("2", dto.getFactory().getBatchSize());
        assertEquals("1", dto.getFactory().getSpeedMultiplier());
        assertNull(dto.getFactory().getRecipeName(), "the idle queue names no recipe");
        assertNotNull(dto.getBuilder(), "the drone's builder arm rides the same summary");
        assertEquals("3", dto.getBuilder().getSpeed());

        var recipe = (OcEngineRecipe) fx.engine.registryOf(OcEngineApiRecipe.class)
                .values().iterator().next();
        OcEngineInstances.offerProduction(factory, recipe,
                OcGggBigIntegerNumber.of(BigInteger.ONE));
        // The order is pending until the progress system promotes it on the next tick.
        fx.engine.tick();
        dto = fx.engineService.entity(drone);
        assertEquals(recipe.getNameKey(), dto.getFactory().getRecipeName(),
                "the executing production order names its recipe");
    }

    @Test
    @DisplayName("载货摘要：每个 carrier 一条（id/cargo/maxSize/usedSpace），装满与否由 used/max 表达")
    void carrierSummaryCarriesCargoAndCapacity() {
        var fx = OcServerTestSupport.fixture();
        var vehicle = spawnCarrierVehicle(fx);
        var hold = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);
        hold.getType().setMaxSize(OcEngineAmounts.natural(100L));
        var rider = fx.spawnPlayer(3, 3);
        var rider2 = fx.spawnPlayer(5, 5);
        hold.getEntities().add(rider);
        hold.getEntities().add(rider2);
        hold.setUsedSpace(OcEngineAmounts.natural(2L));

        OcServerApiEntity dto = fx.engineService.entity(vehicle);
        assertNotNull(dto.getCarriers());
        assertEquals(1, dto.getCarriers().size());
        var carrier = dto.getCarriers().get(0);
        assertEquals(OcServerEngineService.apiId(hold.getId()), carrier.getId());
        assertEquals(1, carrier.getCargo().size());
        assertEquals(OcServerEngineService.PLAYER_ENTITY_KEY,
                carrier.getCargo().get(0).getTypeName());
        assertEquals(2L, carrier.getCargo().get(0).getCount());
        assertEquals("100", carrier.getMaxSize());
        assertEquals("2", carrier.getUsedSpace());
    }

    @Test
    @DisplayName("载货摘要：一个单位挂多个 carrier 时逐条列出（顺序 = 组件顺序）")
    void carrierSummaryListsEveryCarrier() {
        var fx = OcServerTestSupport.fixture();
        var type = new OcEngineEntity("two-hold-vehicle", "two holds", 0L);
        type.getCarriers().add(new OcEngineCarrier("front-hold", "front hold", 0L));
        type.getCarriers().add(new OcEngineCarrier("rear-hold", "rear hold", 0L));
        var vehicle = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0),
                6L, 6L);
        var front = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);
        var rear = (OcEngineCarrierInstance) vehicle.getCarriers().get(1);
        front.getType().setMaxSize(OcEngineAmounts.natural(100L));
        rear.getType().setMaxSize(OcEngineAmounts.natural(20L));
        rear.setUsedSpace(OcEngineAmounts.natural(5L));
        rear.getEntities().add(fx.spawnPlayer(3, 3));

        OcServerApiEntity dto = fx.engineService.entity(vehicle);
        assertNotNull(dto.getCarriers());
        assertEquals(2, dto.getCarriers().size());
        assertEquals(OcServerEngineService.apiId(front.getId()), dto.getCarriers().get(0).getId());
        assertEquals("100", dto.getCarriers().get(0).getMaxSize());
        assertEquals("0", dto.getCarriers().get(0).getUsedSpace());
        assertEquals(OcServerEngineService.apiId(rear.getId()), dto.getCarriers().get(1).getId());
        assertEquals("20", dto.getCarriers().get(1).getMaxSize());
        assertEquals("5", dto.getCarriers().get(1).getUsedSpace());
        assertEquals(1, dto.getCarriers().get(1).getCargo().size());
    }

    @Test
    @DisplayName("库存截断：超过每库存 8 条时列表截断并置 truncated")
    void inventorySummaryTruncatesLongLists() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        var bag = (OcEngineInventoryInstance) player.getInventories().get(0);
        for (int i = 0; i < 10; i++) {
            var item = new OcEngineItem("bulk-item-" + i, "bulk", 0L,
                    OcEngineTextures.DEFAULT_TEXTURE);
            OcEngineInventoryAccess.put(bag, item, OcEngineAmounts.natural(1L));
        }

        OcServerApiEntity dto = fx.engineService.entity(player);
        assertEquals(OcServerEngineService.INVENTORY_ITEMS_CAP,
                dto.getInventories().get(0).getItems().size());
        assertTrue(dto.getInventories().get(0).isTruncated(), "ten entries truncate to eight");
    }

    // A factory drone of the fixture's own: one bag, one factory, one builder arm.
    private OcEngineEntityInstance spawnFactoryDrone(OcServerTestSupport.Fixture fx) {
        var type = new OcEngineEntity("detail-drone", "test factory drone", 0L);
        var bag = new OcEngineInventory("detail-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        var factory = new OcEngineFactory("detail-assembler", "test factory", 0L);
        factory.setBatchSize(OcGggBigIntegerNumber.of(BigInteger.TWO));
        factory.setSpeedMultiplier(OcGggBigIntegerNumber.of(BigInteger.ONE));
        type.getFactories().add(factory);
        var builder = new io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder(
                "detail-arm", "test arm", 0L);
        builder.setSpeed(OcGggBigIntegerNumber.of(BigInteger.valueOf(3L)));
        type.getBuilders().add(builder);
        var recipe = new OcEngineRecipe("detail-recipe", "test recipe", 0L);
        fx.engine.registryOf(OcEngineApiRecipe.class).put(recipe.getNameKey(), recipe);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), 4L, 4L);
        ((OcEngineFactoryInstance) instance.getFactories().get(0)).setOwner(instance);
        return instance;
    }

    // A carrier vehicle of the fixture's own: one bag and one carrier hold.
    private OcEngineEntityInstance spawnCarrierVehicle(OcServerTestSupport.Fixture fx) {
        var type = new OcEngineEntity("detail-vehicle", "test vehicle", 0L);
        var bag = new OcEngineInventory("detail-hold-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        type.getCarriers().add(new OcEngineCarrier("detail-hold", "test hold", 0L));
        return OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), 6L, 6L);
    }
}
