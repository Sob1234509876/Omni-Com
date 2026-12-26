package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineProductionOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The production path on a BUILDING host, end to end: the PRODUCE/TRAIN command names the
// warehouse's factory component, the order becomes the factory queue's current order, the
// order progress system advances it, the outputs land on the warehouse floor and the save pass
// writes the floor into the building document. Pins the "the factory executes what it was told"
// contract behind the client's production panel.
class OcServerFactoryExecutionTest {

    private static final long PLAYER = OcServerTestSupport.PLAYER;

    @Test
    @DisplayName("命令 → 工厂订单成为 current → 产出落到仓库地板并写入建筑文档")
    void produceOnTheWarehouseRunsToCompletionAndPersists() {
        var fx = base();
        var warehouse = warehouse(fx);
        var factory = (OcEngineApiFactoryInstance) warehouse.getFactories().get(0);
        var floor = (OcEngineInventoryInstance) warehouse.getInventories().get(0);
        long warehouseId = OcServerEngineService.apiId(warehouse.getId());

        var command = fx.command(OcServerApiCommandType.PRODUCE);
        command.setComponentId(OcServerEngineService.apiId(factory.getId()));
        command.setRecipeName(OcServerTestContent.SMELT_IRON_RECIPE_KEY);
        command.setAmount("3");

        var order = assertInstanceOf(OcEngineProductionOrder.class, fx.engineService.submitCommand(command));
        assertSame(order, factory.getOrderQueue().peek(), "the order entered the factory's own queue");

        // The first tick promotes it: it is the queue's current order and the building row names
        // the recipe while it runs.
        fx.engine.tick();
        assertSame(order, factory.getOrderQueue().getCurrent().get().orElse(null),
                "the order became current");
        var running = (OcServerApiBuilding) fx.engineService.entityViewById(warehouseId);
        assertNotNull(running.getFactory(), "the building row carries the factory slot");
        assertEquals(OcServerTestContent.SMELT_IRON_RECIPE_KEY, running.getFactory().getRecipeName(),
                "the building row names the executing recipe");

        // The warehouse assembler advances one batch every 3 ticks (its stride): three batches.
        for (int i = 0; i < 9; i++) {
            fx.engine.tick();
        }
        assertEquals(null, factory.getOrderQueue().getCurrent().get().orElse(null),
                "the order completed and the queue went idle");
        assertEquals(0L, OcEngineInventoryAccess.amountOf(floor, OcEngine.IRON_ORE_ITEM_KEY)
                        .compareTo(OcEngineAmounts.natural(
                                OcServerEngineService.OPENING_ORE_AMOUNT - 6L)),
                "three batches consumed 6 ore");
        assertEquals(0L, OcEngineInventoryAccess.amountOf(floor, OcEngine.IRON_INGOT_ITEM_KEY)
                        .compareTo(OcEngineAmounts.natural(
                                OcServerEngineService.OPENING_INGOT_AMOUNT + 3L)),
                "three batches pushed 3 ingots onto the warehouse floor");

        // The save pass writes the floor into the building document.
        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();
        var doc = fx.buildingDao.buildings.get(warehouseId);
        assertNotNull(doc, "the warehouse has a persisted document");
        assertEquals(0L, new BigInteger(doc.getInventories().get(0).getItems().stream()
                        .filter(item -> item.getName().equals(OcEngine.IRON_INGOT_ITEM_KEY))
                        .findFirst().orElseThrow().getAmount())
                        .compareTo(BigInteger.valueOf(OcServerEngineService.OPENING_INGOT_AMOUNT + 3L)),
                "the document carries the produced ingots");
    }

    @Test
    @DisplayName("TRAIN 经仓库工厂：订单成为 current 并训练出一个玩家单位")
    void trainOnTheWarehouseSpawnsAUnit() {
        var fx = base();
        var warehouse = warehouse(fx);
        var factory = (OcEngineApiFactoryInstance) warehouse.getFactories().get(0);
        int before = players(fx);

        var command = fx.command(OcServerApiCommandType.TRAIN);
        command.setComponentId(OcServerEngineService.apiId(factory.getId()));
        command.setRecipeName(OcServerTestContent.PLAYER_RECIPE_KEY);

        var order = (OcEngineApiOrder) fx.engineService.submitCommand(command);
        assertSame(order, factory.getOrderQueue().peek(), "the training order entered the queue");
        // The test training recipe is free and one work unit, so the order completes inside the
        // tick that promotes it: the scan after that tick already sees the queue idle again.
        fx.engine.tick();
        assertEquals(null, factory.getOrderQueue().getCurrent().get().orElse(null),
                "the training order completed on its promotion tick");
        assertEquals(before + 1, players(fx), "one trained unit stands in the world");
        assertEquals(null, factory.getOrderQueue().getCurrent().get().orElse(null),
                "the training order completed");
    }

    @Test
    @DisplayName("施工中的建筑：工厂订单在命令处被拒（400 Building is under construction），不入队")
    void aConstructionSiteStallsItsFactoryUntilComplete() {
        var fx = base();
        var warehouse = warehouse(fx);
        var factory = (OcEngineApiFactoryInstance) warehouse.getFactories().get(0);

        var command = fx.command(OcServerApiCommandType.PRODUCE);
        command.setComponentId(OcServerEngineService.apiId(factory.getId()));
        command.setRecipeName(OcServerTestContent.SMELT_IRON_RECIPE_KEY);
        command.setAmount("1");

        warehouse.setBuilding(true);
        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertEquals("Building is under construction", rejected.getMessage());
        assertEquals(0, factory.getOrderQueue().size(), "the refused order never entered the queue");
    }

    @Test
    @DisplayName("队列命令作用于建筑宿主：带 componentId 暂停/恢复工厂队列并支持订单快照，缺臂或宿主不符 400")
    void theQueueCommandsReachAComponentQueueOnABuildingHost() {
        var fx = base();
        var warehouse = warehouse(fx);
        var factory = (OcEngineApiFactoryInstance) warehouse.getFactories().get(0);
        long warehouseId = OcServerEngineService.apiId(warehouse.getId());
        long factoryId = OcServerEngineService.apiId(factory.getId());

        fx.engineService.submitCommand(queueCommand(fx, OcServerApiCommandType.PAUSE_ORDERS,
                warehouseId, factoryId));
        assertTrue(factory.getOrderQueue().isPaused(), "the factory queue is paused");

        var produce = fx.command(OcServerApiCommandType.PRODUCE);
        produce.setComponentId(factoryId);
        produce.setRecipeName(OcServerTestContent.SMELT_IRON_RECIPE_KEY);
        produce.setAmount("1");
        fx.engineService.submitCommand(produce);
        for (int i = 0; i < 6; i++)
            fx.engine.tick();
        assertEquals(null, factory.getOrderQueue().getCurrent().get().orElse(null),
                "nothing promotes while paused");
        var paused = fx.engineService.orderSnapshot(PLAYER, warehouseId, factoryId);
        assertEquals("queued", paused.get("state"), "the snapshot reads the factory queue");
        assertEquals(1, ((List<?>) paused.get("pending")).size());

        fx.engineService.submitCommand(queueCommand(fx, OcServerApiCommandType.RESUME_ORDERS,
                warehouseId, factoryId));
        for (int i = 0; i < 6; i++)
            fx.engine.tick();
        assertFalse(factory.getOrderQueue().isPaused());
        assertEquals(0, factory.getOrderQueue().size(), "the paused order ran once resumed");

        // A building host without an arm has no queue of its own; a mismatched host id is refused.
        var bare = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.orderSnapshot(PLAYER, warehouseId, null));
        assertEquals(400, bare.getStatus());
        var barePause = queueCommand(fx, OcServerApiCommandType.PAUSE_ORDERS, warehouseId, null);
        assertEquals(400, assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(barePause)).getStatus());
        var mismatch = queueCommand(fx, OcServerApiCommandType.PAUSE_ORDERS, factoryId, factoryId);
        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(mismatch));
        assertEquals(400, rejected.getStatus());
        assertEquals("component i" + factoryId + " does not hang off the host i" + factoryId,
                rejected.getMessage());
    }

    @Test
    @DisplayName("cancel-orders 经 componentId 作用于建造臂：开工的建造订单退款并拆除工地")
    void cancelOnABuilderArmRefundsAndDemolishes() {
        var fx = base();
        var type = new OcEngineEntity("site-builder", "the site builder", 0L);
        var bag = new OcEngineInventory("site-builder-bag", "the site builder bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        var arm = new OcEngineBuilder("site-arm", "the site arm", 0L);
        arm.setSpeed(OcGggBigIntegerNumber.of(BigInteger.ONE));
        type.getBuilders().add(arm);
        var builder = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), 12, 12);
        var armInstance = (OcEngineBuilderInstance) builder.getBuilders().get(0);
        armInstance.setOwner(builder);
        long builderId = OcServerEngineService.apiId(builder.getId());
        long armId = OcServerEngineService.apiId(armInstance.getId());
        fx.engineService.claim(builderId, PLAYER);
        var recipe = (OcEngineBuildRecipe) fx.engine.registryOf(OcEngineApiBuildRecipe.class)
                .get(OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY);
        var stock = (OcEngineInventoryInstance) builder.getInventories().get(0);
        for (var stack : recipe.getInput())
            OcEngineInventoryAccess.put(stock, (OcEngineItem) stack.getType(),
                    OcEngineAmounts.natural(2L));
        var ore = (OcEngineItem) fx.engine.registryOf(OcEngineApiItem.class)
                .get(OcEngine.IRON_ORE_ITEM_KEY);
        var oreBefore = OcEngineInventoryAccess.amountOf(stock, ore.getNameKey());

        var build = fx.command(OcServerApiCommandType.BUILD);
        build.setComponentId(armId);
        build.setRecipeName(OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY);
        build.setDimensionId(0L);
        build.setX(20.5);
        build.setY(20.5);
        var order = assertInstanceOf(OcEngineBuildOrder.class, fx.engineService.submitCommand(build));
        fx.engine.tick();
        assertTrue(order.isStarted(), "the build paid and stood its site");
        assertEquals(1, buildingsAt(fx, 20, 20), "the site body stands");

        fx.engineService.submitCommand(queueCommand(fx, OcServerApiCommandType.CANCEL_ORDERS,
                builderId, armId));

        assertEquals(0, buildingsAt(fx, 20, 20), "the site body was demolished");
        assertEquals(0, armInstance.getOrderQueue().size(), "the arm's queue is empty");
        assertEquals(null, armInstance.getOrderQueue().getCurrent().get().orElse(null));
        assertEquals(0L, OcEngineInventoryAccess.amountOf(stock, ore.getNameKey()).compareTo(oreBefore),
                "the paid materials went back into the builder's bag");
    }

    // ---------- helpers ----------

    private OcServerApiCommand queueCommand(OcServerTestSupport.Fixture fx,
            OcServerApiCommandType type, long hostId, Long componentId) {
        var command = fx.command(type);
        command.setEntityId(hostId);
        command.setComponentId(componentId);
        return command;
    }

    // The complete building bodies anchored at the tile (the site ghost included).
    private int buildingsAt(OcServerTestSupport.Fixture fx, long x, long y) {
        int total = 0;
        for (OcEngineDimension dimension : fx.engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                var seen = Collections.newSetFromMap(new IdentityHashMap<OcEngineBuildingInstance, Boolean>());
                for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    if (seen.add(building) && building.getLocation().getX() == x
                            && building.getLocation().getY() == y)
                        total++;
                }
            }
        }
        return total;
    }

    private OcServerTestSupport.Fixture base() {
        var fx = OcServerTestSupport.fixture();
        var record = new OcServerApiPlayer();
        record.setId(PLAYER);
        fx.engineService.stageOpeningBase(record);
        fx.engine.tick();
        return fx;
    }

    private OcEngineBuildingInstance warehouse(OcServerTestSupport.Fixture fx) {
        OcEngineBuildingInstance found = null;
        for (OcEngineDimension dimension : fx.engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    if (building.getType().getNameKey().equals(OcEngine.WAREHOUSE_BUILDING_KEY)) {
                        found = building;
                    }
                }
            }
        }
        assertNotNull(found, "no warehouse spawned");
        return found;
    }

    private int players(OcServerTestSupport.Fixture fx) {
        int total = 0;
        for (OcEngineDimension dimension : fx.engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getType().getNameKey().equals(OcServerEngineService.PLAYER_ENTITY_KEY)) {
                        total++;
                    }
                }
            }
        }
        return total;
    }

    static <T> T assertInstanceOf(Class<T> type, Object value) {
        assertTrue(type.isInstance(value), "expected a " + type.getSimpleName());
        return type.cast(value);
    }

}
