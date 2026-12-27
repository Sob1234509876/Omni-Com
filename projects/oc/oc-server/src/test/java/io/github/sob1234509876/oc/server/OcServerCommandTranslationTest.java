package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.gt.OcEngineAction;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrier;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineLoadOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineProductionOrder;
import io.github.sob1234509876.oc.engine.instruction.OcEngineLogisticInstruction;
import io.github.sob1234509876.oc.engine.order.OcEngineActionOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineBoardOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineDebarkOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineTrainOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineUnloadOrder;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.Map;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

// Command to engine order translation over a real engine with plugin-loaded content: each order
// command must produce the right engine order on the right instance queue (the entity's mixed
// queue, the factory's production/train queue or the builder's build queue); TRANSFER and PORTAL
// keep their staged task path and the two instruction types keep the registry path.
class OcServerCommandTranslationTest {

    private static final AtomicLong TYPE_IDS = new AtomicLong();

    private OcServerTestSupport.Fixture fixture() {
        return OcServerTestSupport.fixture();
    }

    @Test
    @DisplayName("MOVE 产成 OcEngineMoveOrder 入实体队列，目标坐标格取整、玩家超时为 0")
    void moveTranslatesToMoveOrder() {
        var fx = fixture();
        var player = fx.spawnPlayer(2, 2);

        var command = fx.command(OcServerApiCommandType.MOVE);
        command.setEntityId(OcServerEngineService.apiId(player.getId()));
        command.setDimensionId(0L);
        command.setX(5.5);
        command.setY(6.9);

        var order = assertInstanceOf(OcEngineMoveOrder.class, fx.engineService.submitCommand(command));
        // The destination is tile anchored: the double payload floors into the OcEngineLocation tile.
        assertEquals(5L, order.getDestination().getX());
        assertEquals(6L, order.getDestination().getY());
        assertEquals(fx.engine.dimensions().get(0), order.getDestination().getDimension());
        assertEquals("42", order.getIssuer());
        assertEquals(0L, order.getTimeoutTicks());
        // The order sits in the entity's mixed queue, not executed yet.
        assertSame(order, player.getOrderQueue().peek());
    }

    @Test
    @DisplayName("ATTACK_MOVE 产成 OcEngineAttackMoveOrder，沿用引擎默认 600 tick 超时")
    void attackMoveTranslatesToAttackMoveOrder() {
        var fx = fixture();
        var player = fx.spawnPlayer(2, 2);

        var command = fx.command(OcServerApiCommandType.ATTACK_MOVE);
        command.setEntityId(OcServerEngineService.apiId(player.getId()));
        command.setDimensionId(0L);
        command.setX(7d);
        command.setY(8d);

        var order = assertInstanceOf(OcEngineAttackMoveOrder.class, fx.engineService.submitCommand(command));
        assertEquals(7L, order.getDestination().getX());
        assertEquals(8L, order.getDestination().getY());
        assertEquals(600L, order.getTimeoutTicks());
    }

    @Test
    @DisplayName("MOVE 目的瓦片不可通行（水）拒绝 400：Destination tile is impassable")
    void moveOntoImpassableGroundRejected() {
        var fx = fixture();
        var player = fx.spawnPlayer(2, 2);

        // The opening area's noise pins the ground walkable, so the water tile is stamped
        // explicitly at the command's floored destination tile.
        var water = new OcEngineTile("water", "test water", 0L, "#3b6ea5");
        fx.engine.dimensions().get(0).loadChunk(0L, 0L).setTile(5, 6, water);

        var command = fx.command(OcServerApiCommandType.MOVE);
        command.setEntityId(OcServerEngineService.apiId(player.getId()));
        command.setDimensionId(0L);
        command.setX(5.9);
        command.setY(6.9);

        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertEquals("Destination tile is impassable", rejected.getMessage());
    }

    @Test
    @DisplayName("PAUSE/RESUME/CANCEL_ORDERS：归属校验 + 队列语义（非属主 403，属主暂停/恢复/清空）")
    void pauseResumeCancelOrdersTranslateAndGateOwnership() {
        var fx = fixture();
        var player = fx.spawnPlayer(2, 2);
        var entityId = OcServerEngineService.apiId(player.getId());

        var pause = fx.command(OcServerApiCommandType.PAUSE_ORDERS);
        pause.setEntityId(entityId);
        assertDoesNotThrow(() -> fx.engineService.submitCommand(pause));

        var pauseForeign = fx.command(OcServerApiCommandType.PAUSE_ORDERS);
        pauseForeign.setEntityId(entityId);
        pauseForeign.setPlayerId(OcServerTestSupport.PLAYER + 1);
        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(pauseForeign));
        assertEquals(403, rejected.getStatus());

        var resume = fx.command(OcServerApiCommandType.RESUME_ORDERS);
        resume.setEntityId(entityId);
        assertDoesNotThrow(() -> fx.engineService.submitCommand(resume));

        var cancel = fx.command(OcServerApiCommandType.CANCEL_ORDERS);
        cancel.setEntityId(entityId);
        assertDoesNotThrow(() -> fx.engineService.submitCommand(cancel));
    }

    @Test
    @DisplayName("建筑行带 isBuilding；订单摘要带 paused（队列暂停态）")
    void buildingRowsCarryIsBuildingAndSummariesCarryPaused() {
        var fx = fixture();
        var dimension = fx.engine.dimensions().get(0);
        var warehouseType = (OcEngineBuilding) fx.engine.registryOf(OcEngineApiBuilding.class)
                .get(OcEngine.WAREHOUSE_BUILDING_KEY);
        var warehouse = OcEngineInstances.instantiate(fx.engine, warehouseType);
        warehouse.setLocation(new OcEngineLocation(dimension, 4L, 4L));
        dimension.loadChunk(0L, 0L).placeBuilding(warehouse);

        var completeRow = fx.engineService.chunkView(0L, 0L, 0L).getBuildings().get(0);
        assertFalse(completeRow.isBuilding(), "a complete building answers false");

        warehouse.setBuilding(true);
        var ghostRow = fx.engineService.chunkView(0L, 0L, 0L).getBuildings().get(0);
        assertTrue(ghostRow.isBuilding(), "the wire row carries the construction state");
    }

    @Test
    @DisplayName("订单摘要带 paused：pause-orders 后 current.paused=true，resume 后 false")
    void orderSummaryCarriesPausedFromTheQueue() {
        var fx = fixture();
        var player = fx.spawnPlayer(2, 2);
        var entityId = OcServerEngineService.apiId(player.getId());

        var move = fx.command(OcServerApiCommandType.MOVE);
        move.setEntityId(entityId);
        move.setDimensionId(0L);
        move.setX(5.5);
        move.setY(5.5);
        fx.engineService.submitCommand(move);
        // 让订单晋升为 current（暂停不产生摘要：current 为 null 时无 paused 槽位可断言）
        fx.engine.tick();

        var pause = fx.command(OcServerApiCommandType.PAUSE_ORDERS);
        pause.setEntityId(entityId);
        fx.engineService.submitCommand(pause);
        var pausedSnapshot = fx.orderFrameService.snapshot(player.getOrderQueue());
        var pausedSummary = (Map<?, ?>) pausedSnapshot.get("current");
        assertTrue(Boolean.TRUE.equals(pausedSummary.get("paused")),
                "the paused queue stamps paused=true on the current summary");

        var resume = fx.command(OcServerApiCommandType.RESUME_ORDERS);
        resume.setEntityId(entityId);
        fx.engineService.submitCommand(resume);
        var resumedSnapshot = fx.orderFrameService.snapshot(player.getOrderQueue());
        var resumedSummary = (Map<?, ?>) resumedSnapshot.get("current");
        assertFalse(Boolean.TRUE.equals(resumedSummary.get("paused")),
                "resume clears the paused flag");
    }

    @Test
    @DisplayName("配方投影：三族各带 category（produce/train/build），inputs 行齐备")
    void recipeProjectionCarriesCategoriesAndInputs() throws Exception {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        var recipes = service.registry("recipe", null).getBody();
        assertNotNull(recipes);
        assertFalse(recipes.isEmpty());

        var produce = recipes.stream().filter(r -> "produce".equals(r.getCategory())).toList();
        var train = recipes.stream().filter(r -> "train".equals(r.getCategory())).toList();
        var build = recipes.stream().filter(r -> "build".equals(r.getCategory())).toList();
        assertFalse(produce.isEmpty(), "produce-family stamped");
        assertFalse(train.isEmpty(), "train-family stamped");
        assertFalse(build.isEmpty(), "build-family stamped");
        assertTrue(recipes.stream().allMatch(r -> r.getCategory() != null),
                "every recipe carries a category");
        assertTrue(build.stream().allMatch(r -> r.getInputs() != null && !r.getInputs().isEmpty()),
                "build recipes carry their input rows");
    }

    @Test
    @DisplayName("MOVE 目标被岩石完全封闭：可达性预检拒绝 400（区域穷尽 = 可证不可达）")
    void moveIntoASealedRegionRejectedByTheReachabilityPrecheck() {
        var fx = fixture();
        var player = fx.spawnPlayer(2, 2);

        // The origin noise pins the chunk interior walkable; the chunk border plus a ring around
        // the goal tile seal the goal into a pocket. The probe floods the walker's whole
        // reachable region (a few thousand nodes, inside the pre-check budget), never touches
        // the goal and answers SEALED — the command is refused instead of queueing a doomed
        // route that would wedge the serial queue.
        var rock = new OcEngineTile("rock", "test rock", 0L, "#6b6f76");
        var grass = new OcEngineTile("grass", "test grass", 0L, "#5a9e4b");
        var chunk = fx.engine.dimensions().get(0).loadChunk(0L, 0L);
        for (int tx = 0; tx < OcEngineApiChunk.DEFAULT_WIDTH; tx++) {
            chunk.setTile(tx, 0, rock);
            chunk.setTile(tx, OcEngineApiChunk.DEFAULT_HEIGHT - 1, rock);
        }
        for (int ty = 0; ty < OcEngineApiChunk.DEFAULT_HEIGHT; ty++) {
            chunk.setTile(0, ty, rock);
            chunk.setTile(OcEngineApiChunk.DEFAULT_WIDTH - 1, ty, rock);
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) {
                    chunk.setTile(20 + dx, 20 + dy, rock);
                }
            }
        }
        chunk.setTile(20, 20, grass);

        var command = fx.command(OcServerApiCommandType.MOVE);
        command.setEntityId(OcServerEngineService.apiId(player.getId()));
        command.setDimensionId(0L);
        command.setX(20.5);
        command.setY(20.5);

        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertTrue(rejected.getMessage().contains("unreachable"),
                "the rejection names the unreachability: " + rejected.getMessage());
    }

    @Test
    @DisplayName("MOVE 开放目标：预检通过，订单照常入队（预检不误伤正常移动）")
    void moveIntoOpenGroundStillAccepted() {
        var fx = fixture();
        var player = fx.spawnPlayer(2, 2);

        var command = fx.command(OcServerApiCommandType.MOVE);
        command.setEntityId(OcServerEngineService.apiId(player.getId()));
        command.setDimensionId(0L);
        command.setX(9.5);
        command.setY(9.5);

        var order = assertInstanceOf(OcEngineMoveOrder.class, fx.engineService.submitCommand(command));
        assertEquals(9L, order.getDestination().getX());
        assertEquals(9L, order.getDestination().getY());
    }

    @Test
    @DisplayName("ATTACK_MOVE 目的瓦片不可通行（岩石）同样拒绝 400")
    void attackMoveOntoImpassableGroundRejected() {
        var fx = fixture();
        var player = fx.spawnPlayer(2, 2);

        var rock = new OcEngineTile("rock", "test rock", 0L, "#6b6f76");
        fx.engine.dimensions().get(0).loadChunk(0L, 0L).setTile(7, 8, rock);

        var command = fx.command(OcServerApiCommandType.ATTACK_MOVE);
        command.setEntityId(OcServerEngineService.apiId(player.getId()));
        command.setDimensionId(0L);
        command.setX(7d);
        command.setY(8d);

        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertEquals("Destination tile is impassable", rejected.getMessage());
    }

    @Test
    @DisplayName("ATTACK 产成 OcEngineAttackOrder，目标取自位置附近的实体实例")
    void attackTranslatesToAttackOrder() {
        var fx = fixture();
        var attacker = fx.spawnPlayer(2, 2);
        var target = fx.spawnPlayer(5, 5);

        var command = fx.command(OcServerApiCommandType.ATTACK);
        command.setEntityId(OcServerEngineService.apiId(attacker.getId()));
        command.setDimensionId(0L);
        command.setX(5.5);
        command.setY(5.5);

        var order = assertInstanceOf(OcEngineAttackOrder.class, fx.engineService.submitCommand(command));
        assertSame(target, order.getTarget());
        assertEquals(600L, order.getTimeoutTicks());
    }

    @Test
    @DisplayName("ATTACK 打建筑：位置落在 footprint 内解析为 OcEngineBuildingInstance，空地拒绝 404")
    void attackResolvesBuildingTargets() {
        var fx = fixture();
        var attacker = fx.spawnPlayer(2, 2);
        var building = spawnWarehouse(fx, 4, 4);

        var command = fx.command(OcServerApiCommandType.ATTACK);
        command.setEntityId(OcServerEngineService.apiId(attacker.getId()));
        command.setDimensionId(0L);
        command.setX(5.5);
        command.setY(5.5);

        var order = assertInstanceOf(OcEngineAttackOrder.class, fx.engineService.submitCommand(command));
        assertSame(building, order.getTarget());

        // Empty ground answers the shared not-found contract.
        var miss = fx.command(OcServerApiCommandType.ATTACK);
        miss.setEntityId(OcServerEngineService.apiId(attacker.getId()));
        miss.setDimensionId(0L);
        miss.setX(20.5);
        miss.setY(20.5);
        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(miss));
        assertEquals(404, rejected.getStatus());
    }

    @Test
    @DisplayName("配方使用者：投影带 recipeUsers；工厂不在使用者列表里时 TRAIN / PRODUCE 被 400 拒绝")
    void recipesNameTheirUsersAndOtherFactoriesAreRefused() {
        var fx = fixture();
        var worker = spawnFactory(fx, 2, 2);
        var factory = worker.getFactories().get(0);
        var train = fx.playerRecipe();
        var smelt = (OcEngineApiRecipe) fx.engine.registryOf(OcEngineApiRecipe.class)
                .get(OcServerTestContent.SMELT_IRON_RECIPE_KEY);

        // The assembler the fixtures spawn carries this type key; declaring it as the recipe's user
        // makes the registry projection name it and the TRAIN command accept it.
        var assemblerType = new OcEngineFactory("assembler", "test factory", 0L);
        train.getRecipeUsers().clear();
        train.getRecipeUsers().add(assemblerType);
        var trainReady = fx.command(OcServerApiCommandType.TRAIN);
        trainReady.setComponentId(OcServerEngineService.apiId(factory.getId()));
        trainReady.setRecipeName(OcServerTestContent.PLAYER_RECIPE_KEY);
        assertInstanceOf(OcEngineTrainOrder.class, fx.engineService.submitCommand(trainReady));
        var entries = new OcServerContentService(fx.engine).registry("recipe", "zh-CN").getBody();
        assertNotNull(entries);
        var trainEntry = entries.stream().filter(e -> e.getName().equals(OcServerTestContent.PLAYER_RECIPE_KEY))
                .findFirst().orElseThrow();
        assertEquals(List.of("assembler"), trainEntry.getRecipeUsers(),
                "the recipe names the assembler factory type as its user");

        // A factory type the recipe does not name is refused for both families.
        var stranger = new OcEngineFactory("oc.servertest.factory.stranger",
                "oc.servertest.factory.stranger.description", 0L);
        train.getRecipeUsers().clear();
        train.getRecipeUsers().add(stranger);
        var trainCommand = fx.command(OcServerApiCommandType.TRAIN);
        trainCommand.setComponentId(OcServerEngineService.apiId(factory.getId()));
        trainCommand.setRecipeName(OcServerTestContent.PLAYER_RECIPE_KEY);
        var trainRejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(trainCommand));
        assertEquals(400, trainRejected.getStatus());
        assertTrue(trainRejected.getMessage().contains("cannot run on factory"),
                "the refusal names the recipe rule: " + trainRejected.getMessage());

        smelt.getRecipeUsers().clear();
        smelt.getRecipeUsers().add(stranger);
        stockOre(fx, worker.getInventories().get(0), 2L);
        var produce = fx.command(OcServerApiCommandType.PRODUCE);
        produce.setComponentId(OcServerEngineService.apiId(factory.getId()));
        produce.setRecipeName(OcServerTestContent.SMELT_IRON_RECIPE_KEY);
        produce.setAmount("1");
        var produceRejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(produce));
        assertEquals(400, produceRejected.getStatus());
        assertTrue(produceRejected.getMessage().contains("cannot run on factory"));
    }

    @Test
    @DisplayName("TRAIN 产成 OcEngineTrainOrder 入 factory 队列，实体配方按名解析、集结点格取整")
    void trainTranslatesToTrainOrder() {
        var fx = fixture();
        var worker = spawnFactory(fx, 2, 2);

        var command = fx.command(OcServerApiCommandType.TRAIN);
        command.setComponentId(OcServerEngineService.apiId(worker.getFactories().get(0).getId()));
        command.setRecipeName(OcServerTestContent.PLAYER_RECIPE_KEY);
        command.setRallyDimensionId(0L);
        command.setRallyX(6.5);
        command.setRallyY(4.2);

        var order = assertInstanceOf(OcEngineTrainOrder.class, fx.engineService.submitCommand(command));
        assertEquals(OcServerTestContent.PLAYER_RECIPE_KEY, order.getRecipe().getNameKey());
        assertEquals(OcServerTestContent.PLAYER_ENTITY_KEY, order.getRecipe().getUnit().getNameKey());
        assertEquals(fx.engine.dimensions().get(0), order.getRally().getDimension());
        assertEquals(6L, order.getRally().getX());
        assertEquals(4L, order.getRally().getY());
        assertSame(order, worker.getFactories().get(0).getOrderQueue().peek());
    }

    @Test
    @DisplayName("TRAIN 无集结点产成 rally=null 的订单；未知配方拒绝 404")
    void trainWithoutRallyAndUnknownUnit() {
        var fx = fixture();
        var worker = spawnFactory(fx, 2, 2);

        var command = fx.command(OcServerApiCommandType.TRAIN);
        command.setComponentId(OcServerEngineService.apiId(worker.getFactories().get(0).getId()));
        command.setRecipeName(OcServerTestContent.PLAYER_RECIPE_KEY);

        var order = assertInstanceOf(OcEngineTrainOrder.class, fx.engineService.submitCommand(command));
        assertNull(order.getRally());

        var unknown = fx.command(OcServerApiCommandType.TRAIN);
        unknown.setComponentId(OcServerEngineService.apiId(worker.getFactories().get(0).getId()));
        unknown.setRecipeName("no-such-recipe");
        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(unknown));
        assertEquals(404, rejected.getStatus());
    }

    @Test
    @DisplayName("TRAIN 缺训练材料拒绝（400）：订单在命令处被拒，不留在队列里停在 0%")
    void trainWithoutInputsRejected() {
        var fx = fixture();
        var worker = spawnFactory(fx, 2, 2);
        var train = fx.playerRecipe();
        // Give the recipe a cost the factory owner's empty bag cannot cover.
        var ore = (OcEngineItem) fx.engine.registryOf(OcEngineApiItem.class).get(OcEngine.IRON_ORE_ITEM_KEY);
        train.getInput().add(io.github.sob1234509876.oc.engine.gt.OcEngineItemStack.of(
                ore, OcGggBigIntegerNumber.of(BigInteger.valueOf(2L))));

        var command = fx.command(OcServerApiCommandType.TRAIN);
        command.setComponentId(OcServerEngineService.apiId(worker.getFactories().get(0).getId()));
        command.setRecipeName(OcServerTestContent.PLAYER_RECIPE_KEY);
        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertTrue(rejected.getMessage().contains("insufficient inputs for "
                        + OcServerTestContent.PLAYER_RECIPE_KEY),
                "the refusal names the recipe and the shortfall: " + rejected.getMessage());
        assertTrue(worker.getFactories().get(0).getOrderQueue().isEmpty(),
                "nothing was queued by the refused command");

        stockOre(fx, worker.getInventories().get(0), 2L);
        assertInstanceOf(OcEngineTrainOrder.class, fx.engineService.submitCommand(command));
    }

    @Test
    @DisplayName("PRODUCE 产成 OcEngineProductionOrder 入 factory 队列，配方与数量正确")
    void produceTranslatesToProductionOrder() {
        var fx = fixture();
        var worker = spawnFactory(fx, 2, 2);
        // The command-time input gate refuses an under-stocked order, so the owner's pack carries
        // the full job's inputs (3 batches at 2 ore each).
        stockOre(fx, worker.getInventories().get(0), 6L);

        var command = fx.command(OcServerApiCommandType.PRODUCE);
        command.setComponentId(OcServerEngineService.apiId(worker.getFactories().get(0).getId()));
        command.setRecipeName(OcServerTestContent.SMELT_IRON_RECIPE_KEY);
        command.setAmount("3");

        var order = assertInstanceOf(OcEngineProductionOrder.class, fx.engineService.submitCommand(command));
        assertEquals(OcServerTestContent.SMELT_IRON_RECIPE_KEY, order.getRecipe().getNameKey());
        assertEquals(0, order.getAmount().compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(3L))));
        // The anchored packs are the factory owner's inventories.
        assertSame(worker.getInventories().get(0), order.getInput());
        assertSame(worker.getInventories().get(0), order.getOutput());
        assertSame(order, worker.getFactories().get(0).getOrderQueue().peek());
    }

    @Test
    @DisplayName("BUILD 产成 OcEngineBuildOrder 入 builder 队列，配方与落点格取整")
    void buildTranslatesToBuildOrder() {
        var fx = fixture();
        var drone = spawnBuilder(fx, 2, 2);
        // The command-time input gate refuses an under-stocked order: the recipe pays 2 ore once.
        stockOre(fx, drone.getInventories().get(0), 2L);

        var command = fx.command(OcServerApiCommandType.BUILD);
        command.setComponentId(OcServerEngineService.apiId(drone.getBuilders().get(0).getId()));
        command.setRecipeName(OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY);
        command.setDimensionId(0L);
        command.setX(3.0);
        command.setY(3.0);

        var order = assertInstanceOf(OcEngineBuildOrder.class, fx.engineService.submitCommand(command));
        assertEquals(OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY, order.getRecipe().getNameKey());
        assertEquals(3L, order.getLocation().getX());
        assertEquals(3L, order.getLocation().getY());
        assertSame(drone.getInventories().get(0), order.getInput());
        assertSame(order, drone.getBuilders().get(0).getOrderQueue().peek());
    }

    @Test
    @DisplayName("PRODUCE 缺物资拒绝（400）：description 列出 insufficient inputs 与缺失项")
    void produceWithoutInputsRejected() {
        var fx = fixture();
        var worker = spawnFactory(fx, 2, 2);

        var command = fx.command(OcServerApiCommandType.PRODUCE);
        command.setComponentId(OcServerEngineService.apiId(worker.getFactories().get(0).getId()));
        command.setRecipeName(OcServerTestContent.SMELT_IRON_RECIPE_KEY);
        command.setAmount("3");

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertTrue(rejected.getMessage().contains("insufficient inputs for "
                + OcServerTestContent.SMELT_IRON_RECIPE_KEY));
        // 3 batches at 2 ore each against an empty pack: the whole shortfall is named.
        assertTrue(rejected.getMessage().contains("oc.engine.item.iron-ore x6"));
        // The refused order never enters the queue.
        assertNull(worker.getFactories().get(0).getOrderQueue().peek());
    }

    @Test
    @DisplayName("PRODUCE 部分缺物资拒绝：缺口只列不足的 stack")
    void producePartiallyStockedInputsRejected() {
        var fx = fixture();
        var worker = spawnFactory(fx, 2, 2);
        stockOre(fx, worker.getInventories().get(0), 5L);

        var command = fx.command(OcServerApiCommandType.PRODUCE);
        command.setComponentId(OcServerEngineService.apiId(worker.getFactories().get(0).getId()));
        command.setRecipeName(OcServerTestContent.SMELT_IRON_RECIPE_KEY);
        command.setAmount("3");

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertTrue(rejected.getMessage().contains("oc.engine.item.iron-ore x1"));
    }

    @Test
    @DisplayName("BUILD 缺物资拒绝（400）：description 列出 insufficient inputs 与缺失项")
    void buildWithoutInputsRejected() {
        var fx = fixture();
        var drone = spawnBuilder(fx, 2, 2);

        var command = fx.command(OcServerApiCommandType.BUILD);
        command.setComponentId(OcServerEngineService.apiId(drone.getBuilders().get(0).getId()));
        command.setRecipeName(OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY);
        command.setDimensionId(0L);
        command.setX(3.0);
        command.setY(3.0);

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertTrue(rejected.getMessage().contains("insufficient inputs for "
                + OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY));
        assertTrue(rejected.getMessage().contains("oc.engine.item.iron-ore x2"));
        assertNull(drone.getBuilders().get(0).getOrderQueue().peek());
    }

    @Test
    @DisplayName("PRODUCE 物资足够照常受理并推进完成（回归保障）")
    void produceWithStockedInputsRunsToCompletion() {
        var fx = fixture();
        var worker = spawnFactory(fx, 2, 2);
        stockOre(fx, worker.getInventories().get(0), 6L);

        var command = fx.command(OcServerApiCommandType.PRODUCE);
        command.setComponentId(OcServerEngineService.apiId(worker.getFactories().get(0).getId()));
        command.setRecipeName(OcServerTestContent.SMELT_IRON_RECIPE_KEY);
        command.setAmount("3");

        var order = assertInstanceOf(OcEngineProductionOrder.class, fx.engineService.submitCommand(command));
        assertSame(order, worker.getFactories().get(0).getOrderQueue().peek());

        // Batch size one: three ticks run the three batches, consuming 6 ore and pushing 3 ingots.
        for (var i = 0; i < 3; i++) {
            fx.engine.tick();
        }
        assertNull(worker.getFactories().get(0).getOrderQueue().getCurrent().get().orElse(null));
        var pack = worker.getInventories().get(0);
        assertEquals(0L, OcEngineInventoryAccess.amountOf(pack, OcEngine.IRON_ORE_ITEM_KEY)
                .compareTo(OcEngineAmounts.ZERO));
        assertEquals(0L, OcEngineInventoryAccess.amountOf(pack, OcEngine.IRON_INGOT_ITEM_KEY)
                .compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(3L))));
    }

    @Test
    @DisplayName("#5 BUILD 占位预检：足迹压在已站立建筑上拒绝 400，拆除后同一落点受理")
    void buildOverAStandingBuildingRejected() {
        var fx = fixture();
        var drone = spawnBuilder(fx, 2, 2);
        stockOre(fx, drone.getInventories().get(0), 2L);
        var warehouse = spawnWarehouse(fx, 4, 4);

        // The 2x2 footprint at (3,3) covers (4,4) — the warehouse's anchor.
        var command = fx.command(OcServerApiCommandType.BUILD);
        command.setComponentId(OcServerEngineService.apiId(drone.getBuilders().get(0).getId()));
        command.setRecipeName(OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY);
        command.setDimensionId(0L);
        command.setX(3.0);
        command.setY(3.0);

        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertTrue(rejected.getMessage().contains("cannot build"));
        assertTrue(rejected.getMessage().contains("overlaps a standing building at tile (4, 4)"),
                "the description names the refused tile");
        assertNull(drone.getBuilders().get(0).getOrderQueue().peek(), "the refused order never queues");
        assertEquals(0L, OcEngineInventoryAccess.amountOf(drone.getInventories().get(0),
                OcEngine.IRON_ORE_ITEM_KEY).compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(2L))),
                "nothing was paid for a refused order");

        // Lifted: the same site is free again and the order is accepted.
        warehouse.getChunk().removeBuilding(warehouse);
        var accepted = assertInstanceOf(OcEngineBuildOrder.class,
                fx.engineService.submitCommand(command));
        assertSame(accepted, drone.getBuilders().get(0).getOrderQueue().peek());
    }

    @Test
    @DisplayName("BUILD 物资足够照常受理并建成建筑（回归保障）")
    void buildWithStockedInputsPlacesBuilding() {
        var fx = fixture();
        var drone = spawnBuilder(fx, 2, 2);
        stockOre(fx, drone.getInventories().get(0), 2L);

        var command = fx.command(OcServerApiCommandType.BUILD);
        command.setComponentId(OcServerEngineService.apiId(drone.getBuilders().get(0).getId()));
        command.setRecipeName(OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY);
        command.setDimensionId(0L);
        command.setX(4.0);
        command.setY(4.0);

        var order = assertInstanceOf(OcEngineBuildOrder.class, fx.engineService.submitCommand(command));
        assertSame(order, drone.getBuilders().get(0).getOrderQueue().peek());

        // Default build work of ten at speed one: ten ticks place the warehouse on its anchor.
        for (var i = 0; i < 10; i++) {
            fx.engine.tick();
        }
        assertNull(drone.getBuilders().get(0).getOrderQueue().getCurrent().get().orElse(null));
        var chunk = fx.engine.dimensions().get(0).loadChunk(0L, 0L);
        assertTrue(chunk.getTileInstance(4, 4).getBuilding().orElse(null) != null,
                "the warehouse stands on its anchor tile");
    }

    @Test
    @DisplayName("LOAD 产成 OcEngineLoadOrder，location=货源瓦片、output=货源 pack、input=载具 pack")
    void loadTranslatesToLoadOrder() {
        var fx = fixture();
        var carrier = spawnCarrier(fx, 2, 2);
        var giver = fx.spawnPlayer(4, 4);

        var command = fx.command(OcServerApiCommandType.LOAD);
        command.setEntityId(OcServerEngineService.apiId(carrier.getId()));
        command.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));

        var order = assertInstanceOf(OcEngineLoadOrder.class, fx.engineService.submitCommand(command));
        assertEquals(4L, order.getLocation().getX());
        assertEquals(4L, order.getLocation().getY());
        assertSame(giver.getInventories().get(0), order.getOutput());
        assertSame(carrier.getInventories().get(0), order.getInput());
        assertSame(order, carrier.getOrderQueue().peek());
    }

    @Test
    @DisplayName("UNLOAD 产成 OcEngineUnloadOrder，location=目标瓦片、output=载具 pack、input=目标 pack")
    void unloadTranslatesToUnloadOrder() {
        var fx = fixture();
        var carrier = spawnCarrier(fx, 2, 2);
        var taker = fx.spawnPlayer(6, 3);

        var command = fx.command(OcServerApiCommandType.UNLOAD);
        command.setEntityId(OcServerEngineService.apiId(carrier.getId()));
        command.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));

        var order = assertInstanceOf(OcEngineUnloadOrder.class, fx.engineService.submitCommand(command));
        assertEquals(6L, order.getLocation().getX());
        assertEquals(3L, order.getLocation().getY());
        assertSame(carrier.getInventories().get(0), order.getOutput());
        assertSame(taker.getInventories().get(0), order.getInput());
    }

    @Test
    @DisplayName("ACTION 产成 OcEngineActionOrder，action 按实体类型挂载名解析")
    void actionTranslatesToActionOrder() {
        var fx = fixture();
        var scout = spawnActor(fx, 2, 2);

        var command = fx.command(OcServerApiCommandType.ACTION);
        command.setEntityId(OcServerEngineService.apiId(scout.getId()));
        command.setActionName("scout");

        var order = assertInstanceOf(OcEngineActionOrder.class, fx.engineService.submitCommand(command));
        assertEquals("scout", order.getAction().getNameKey());

        var unknown = fx.command(OcServerApiCommandType.ACTION);
        unknown.setEntityId(OcServerEngineService.apiId(scout.getId()));
        unknown.setActionName("no-such-action");
        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(unknown));
        assertEquals(404, rejected.getStatus());
    }

    @Test
    @DisplayName("BOARD 产成 OcEngineBoardOrder 入进舱实体队列，carrier 按组件 id 解析")
    void boardTranslatesToBoardOrder() {
        var fx = fixture();
        var boarder = fx.spawnPlayer(2, 2);
        var vehicle = spawnCarrierVehicle(fx, 6, 6);
        var carrier = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);

        var command = fx.command(OcServerApiCommandType.BOARD);
        command.setEntityId(OcServerEngineService.apiId(boarder.getId()));
        command.setComponentId(OcServerEngineService.apiId(carrier.getId()));

        var order = assertInstanceOf(OcEngineBoardOrder.class, fx.engineService.submitCommand(command));
        assertSame(carrier, order.getCarrier());
        assertEquals(600L, order.getTimeoutTicks());
        assertSame(order, boarder.getOrderQueue().peek());

        // A non-carrier componentId fails the type check with the shared 400 contract.
        var wrong = fx.command(OcServerApiCommandType.BOARD);
        wrong.setEntityId(OcServerEngineService.apiId(boarder.getId()));
        wrong.setComponentId(OcServerEngineService.apiId(boarder.getInventories().get(0).getId()));
        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(wrong));
        assertEquals(400, rejected.getStatus());
    }

    @Test
    @DisplayName("DEBARK 产成 OcEngineDebarkOrder 入载具实体队列；载具属主校验 403")
    void debarkTranslatesToDebarkOrder() {
        var fx = fixture();
        var vehicle = spawnCarrierVehicle(fx, 6, 6);
        var carrier = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);

        var command = fx.command(OcServerApiCommandType.DEBARK);
        command.setComponentId(OcServerEngineService.apiId(carrier.getId()));

        var order = assertInstanceOf(OcEngineDebarkOrder.class, fx.engineService.submitCommand(command));
        assertSame(order, vehicle.getOrderQueue().peek());

        // Another player's vehicle refuses the debark with the shared 403 contract.
        var foreign = fx.command(OcServerApiCommandType.DEBARK);
        foreign.setPlayerId(OcServerTestSupport.PLAYER + 1);
        foreign.setComponentId(OcServerEngineService.apiId(carrier.getId()));
        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(foreign));
        assertEquals(403, rejected.getStatus());
    }

    @Test
    @DisplayName("TRANSFER 保持 staged task 路径，物品与数量正确")
    void transferKeepsTaskPath() {
        var fx = fixture();
        var giver = fx.spawnPlayer(2, 2);
        var taker = fx.spawnPlayer(3, 3);

        var command = fx.command(OcServerApiCommandType.TRANSFER);
        command.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        command.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        command.setRecipeName(OcEngine.IRON_ORE_ITEM_KEY);
        command.setAmount("2");

        var task = assertInstanceOf(OcEngineTransferTask.class, fx.engineService.submitCommand(command));
        assertEquals(OcEngine.IRON_ORE_ITEM_KEY, task.getStack().getType().getNameKey());
        assertEquals(0, task.getStack().getAmount().compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(2L))));
    }

    @Test
    @DisplayName("PORTAL 保持 PortalTask 路径")
    void portalKeepsTaskPath() {
        var fx = fixture();
        var traveller = spawnPortal(fx, 2, 2);

        var command = fx.command(OcServerApiCommandType.PORTAL);
        command.setEntityId(OcServerEngineService.apiId(traveller.getId()));
        command.setComponentId(OcServerEngineService.apiId(traveller.getPortals().get(0).getId()));

        var task = assertInstanceOf(OcEnginePortalTask.class, fx.engineService.submitCommand(command));
        assertSame(traveller, task.getEntityInstance());
    }

    @Test
    @DisplayName("INSTRUCTION_SET 注册常驻指令并持久化文档，tick 后进入指令注册表")
    void instructionSetRegistersAndPersists() {
        var fx = fixture();
        var giver = fx.spawnPlayer(2, 2);
        var taker = fx.spawnPlayer(3, 3);

        var command = fx.command(OcServerApiCommandType.INSTRUCTION_SET);
        command.setInstructionName("flow");
        command.setInstructionMode("KEEP_STOCKED");
        command.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        command.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        command.setAmount("7");
        command.setItemTags(List.of("metal"));
        command.setLoops(3);
        command.setIntervalTicks(50L);

        fx.engineService.submitCommand(command);
        fx.engine.tick();

        var instruction = assertInstanceOf(OcEngineLogisticInstruction.class,
                fx.engine.getInstructions().get("flow"));
        assertEquals(3, instruction.getLoops());
        assertEquals(50L, instruction.getIntervalTicks());
        assertTrue(fx.instructionDao.existsById("flow"));

        var doc = fx.instructionDao.findById("flow").orElseThrow();
        assertEquals("keep-stocked", doc.getMode());
        assertEquals("7", doc.getAmount());
        assertEquals(3, doc.getLoops());
        assertEquals(50L, doc.getIntervalTicks());
        assertEquals(List.of("metal"), doc.getItemWhiteList());
        assertEquals(OcServerTestSupport.PLAYER, fx.engineService.getInstructionOwners().get("flow"));
    }

    @Test
    @DisplayName("INSTRUCTION_CANCEL 注销指令并删除持久化文档")
    void instructionCancelRemovesInstruction() {
        var fx = fixture();
        var giver = fx.spawnPlayer(2, 2);
        var taker = fx.spawnPlayer(3, 3);

        var set = fx.command(OcServerApiCommandType.INSTRUCTION_SET);
        set.setInstructionName("flow");
        set.setInstructionMode("TRANSFER");
        set.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        set.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        set.setAmount("7");

        fx.engineService.submitCommand(set);
        fx.engine.tick();
        assertTrue(fx.engine.getInstructions().containsKey("flow"));

        var cancel = fx.command(OcServerApiCommandType.INSTRUCTION_CANCEL);
        cancel.setInstructionName("flow");

        fx.engineService.submitCommand(cancel);
        fx.engine.tick();

        assertFalse(fx.engine.getInstructions().containsKey("flow"));
        assertFalse(fx.instructionDao.existsById("flow"));
    }

    @Test
    @DisplayName("载荷槽缺失拒绝（400），未知实体拒绝（404）")
    void validationRejectsBadPayloads() {
        var fx = fixture();

        var missing = fx.command(OcServerApiCommandType.MOVE);
        missing.setDimensionId(0L);
        missing.setX(1d);
        missing.setY(1d);

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(missing));
        assertEquals(400, rejected.getStatus());

        var unknown = fx.command(OcServerApiCommandType.MOVE);
        unknown.setEntityId(999L);
        unknown.setDimensionId(0L);
        unknown.setX(1d);
        unknown.setY(1d);

        var notFound = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(unknown));
        assertEquals(404, notFound.getStatus());
    }

    @Test
    @DisplayName("指令名被其他玩家占用拒绝（403）")
    void instructionNameOwnedByAnotherPlayerRejected() {
        var fx = fixture();
        var giver = fx.spawnPlayer(2, 2);
        var taker = fx.spawnPlayer(3, 3);

        var first = fx.command(OcServerApiCommandType.INSTRUCTION_SET);
        first.setInstructionName("flow");
        first.setInstructionMode("TRANSFER");
        first.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        first.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        first.setAmount("1");
        fx.engineService.submitCommand(first);

        var second = fx.command(OcServerApiCommandType.INSTRUCTION_SET);
        second.setPlayerId(OcServerTestSupport.PLAYER + 1);
        second.setInstructionName("flow");
        second.setInstructionMode("TRANSFER");
        second.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        second.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        second.setAmount("1");

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(second));
        assertEquals(403, rejected.getStatus());
    }

    @Test
    @DisplayName("amount 槽非法拼写拒绝（400）：负数与非整数都进不了引擎")
    void invalidAmountSpellingsRejected() {
        var fx = fixture();
        var giver = fx.spawnPlayer(2, 2);
        var taker = fx.spawnPlayer(3, 3);

        var negative = fx.command(OcServerApiCommandType.TRANSFER);
        negative.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        negative.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        negative.setRecipeName("iron-ore");
        negative.setAmount("-2");
        assertEquals(400, assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(negative)).getStatus());

        var garbage = fx.command(OcServerApiCommandType.TRANSFER);
        garbage.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        garbage.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        garbage.setRecipeName("iron-ore");
        garbage.setAmount("1e3");
        assertEquals(400, assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(garbage)).getStatus());
    }

    // ---------- component-carrying entity builders ----------

    // Stocks one pack with the engine's built-in ore item: the command-time input gate reads live
    // inventory amounts, so the PRODUCE/BUILD tests pay their recipes from here.
    private void stockOre(OcServerTestSupport.Fixture fx, OcEngineApiInventoryInstance pack, long amount) {
        var ore = (OcEngineItem) fx.engine.registryOf(OcEngineApiItem.class).get(OcEngine.IRON_ORE_ITEM_KEY);
        OcEngineInventoryAccess.put(pack, ore, OcEngineAmounts.natural(amount));
    }

    private OcEngineEntityInstance spawnBuilder(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("builder-drone-" + TYPE_IDS.incrementAndGet(), "test builder drone", 0L);
        var bag = new OcEngineInventory("builder-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        var builder = new OcEngineBuilder("builder", "test builder", 0L);
        builder.setSpeed(OcGggBigIntegerNumber.of(BigInteger.ONE));
        type.getBuilders().add(builder);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        ((OcEngineBuilderInstance) instance.getBuilders().get(0)).setOwner(instance);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    private OcEngineEntityInstance spawnFactory(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("factory-drone-" + TYPE_IDS.incrementAndGet(), "test factory drone", 0L);
        var bag = new OcEngineInventory("factory-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        var factory = new OcEngineFactory("assembler", "test factory", 0L);
        factory.setBatchSize(OcGggBigIntegerNumber.of(BigInteger.ONE));
        factory.setSpeedMultiplier(OcGggBigIntegerNumber.of(BigInteger.ONE));
        type.getFactories().add(factory);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        ((OcEngineFactoryInstance) instance.getFactories().get(0)).setOwner(instance);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    private OcEngineEntityInstance spawnCarrier(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("carrier-drone-" + TYPE_IDS.incrementAndGet(), "test carrier drone", 0L);
        var bag = new OcEngineInventory("carrier-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    // A vehicle entity with one carrier component (the owner link is set by the spawn flow).
    private OcEngineEntityInstance spawnCarrierVehicle(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("vehicle-" + TYPE_IDS.incrementAndGet(), "test vehicle", 0L);
        var bag = new OcEngineInventory("vehicle-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        type.getCarriers().add(new OcEngineCarrier("hold", "test carrier hold", 0L));

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    // Places a warehouse building instance on the chunk covering the anchor tile.
    private OcEngineBuildingInstance spawnWarehouse(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = (OcEngineBuilding) fx.engine.registryOf(OcEngineApiBuilding.class)
                .get(OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        var building = OcEngineInstances.instantiate(fx.engine, type);
        var chunk = fx.engine.dimensions().get(0).loadChunk(tileX / 64, tileY / 64);
        building.setLocation(new OcEngineLocation(chunk.getDimension(), tileX, tileY));
        chunk.placeBuilding(building);
        return building;
    }

    private OcEngineEntityInstance spawnActor(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("actor-" + TYPE_IDS.incrementAndGet(), "test actor drone", 0L);
        type.getActions().add(new OcEngineAction("scout", "Reveals the surroundings.", 0L, () -> {
        }));

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    private OcEngineEntityInstance spawnPortal(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("portal-drone-" + TYPE_IDS.incrementAndGet(), "test portal drone", 0L);
        var portal = new OcEnginePortal("portal", "test portal", 0L);
        portal.setMaxFlow(OcGggBigIntegerNumber.of(BigInteger.valueOf(10L)));
        portal.setRate(1);
        type.getPortals().add(portal);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

}
