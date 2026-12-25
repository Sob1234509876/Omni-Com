package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineMap;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
import io.github.sob1234509876.osa.api.OsaApiUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The opening base spawn: one built-in player entity plus one built-in 2x2 warehouse stocked
// with the opening goods, at a deterministic walkable site inside the ±1000 window around the
// origin of the surface dimension — staged once per player no matter how often the staging is
// called. One behaviour per @Test. The bare fixture runs everything against the engine's own
// built-in content, exactly the configuration a plugin-less server serves.
class OcServerOpeningBaseTest {

    @Test
    @DisplayName("位置与合法性：玩家实体与仓库落在原点 ±1000 内，2x2 足迹与玩家脚下均可通行")
    void baseLandsInsideTheWindowOnWalkableGround() {
        var fx = OcServerTestSupport.bareFixture();

        fx.engineService.stageOpeningBase(player(OcServerTestSupport.PLAYER));
        fx.engine.tick();

        var spawned = spawnedPlayer(fx);
        var warehouse = spawnedWarehouse(fx);
        var passability = fx.engine.passability(surface(fx));

        long warehouseX = warehouse.getLocation().getX();
        long warehouseY = warehouse.getLocation().getY();
        assertTrue(Math.abs(warehouseX) <= OcServerEngineService.OPENING_BASE_RADIUS
                        && Math.abs(warehouseY) <= OcServerEngineService.OPENING_BASE_RADIUS,
                "the site (" + warehouseX + ", " + warehouseY + ") stays inside the ±"
                        + OcServerEngineService.OPENING_BASE_RADIUS + " window");

        // The warehouse footprint must have been walkable ground for the site search (it
        // rejects water and rock) — the standing body now makes its own tiles impassable, so
        // the terrain is read off the tile types — and the footprint is solid for movement.
        var ground = surface(fx).loadChunk(Math.floorDiv(warehouseX, OcEngineApiChunk.DEFAULT_WIDTH),
                Math.floorDiv(warehouseY, OcEngineApiChunk.DEFAULT_HEIGHT));
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                String tile = ground.getTileInstance(
                        Math.floorMod((int) (warehouseX + dx), OcEngineApiChunk.DEFAULT_WIDTH),
                        Math.floorMod((int) (warehouseY + dy), OcEngineApiChunk.DEFAULT_HEIGHT))
                        .getType().getNameKey();
                assertTrue(!"water".equals(tile) && !"rock".equals(tile),
                        "warehouse footprint tile (" + (warehouseX + dx) + ", " + (warehouseY + dy)
                                + ") must be walkable ground");
                assertFalse(passability.passable((int) (warehouseX + dx), (int) (warehouseY + dy)),
                        "the whole footprint is solid once the warehouse stands on it");
            }
        }
        // The tile under the body: floored, never truncated — the site may sit at negative
        // coordinates, where (int) -57.5 names the neighbouring tile (the warehouse's own).
        long bodyX = (long) Math.floor(spawned.getLocation().getX());
        long bodyY = (long) Math.floor(spawned.getLocation().getY());
        assertTrue(passability.passable((int) bodyX, (int) bodyY),
                "the player body stands on walkable ground");

        // The player body is adjacent to the footprint, not on it.
        assertTrue(bodyX < warehouseX || bodyX >= warehouseX + 2 || bodyY < warehouseY
                        || bodyY >= warehouseY + 2,
                "the player body (" + bodyX + ", " + bodyY + ") stands beside the warehouse");
    }

    @Test
    @DisplayName("开局物资：仓库库存地板装入 50 iron-ore 与 20 iron-ingot")
    void warehouseCarriesTheOpeningSupplies() {
        var fx = OcServerTestSupport.bareFixture();

        fx.engineService.stageOpeningBase(player(OcServerTestSupport.PLAYER));
        fx.engine.tick();

        var stock = (OcEngineInventoryInstance) spawnedWarehouse(fx).getInventories().get(0);
        assertStock(stock, OcEngine.IRON_ORE_ITEM_KEY, OcServerEngineService.OPENING_ORE_AMOUNT);
        assertStock(stock, OcEngine.IRON_INGOT_ITEM_KEY,
                OcServerEngineService.OPENING_INGOT_AMOUNT);
    }

    @Test
    @DisplayName("幂等：同一玩家重复 stage 只生成一次（一条属主记录、一个实体、一个仓库）")
    void repeatedStagingSpawnsTheBaseOnce() {
        var fx = OcServerTestSupport.bareFixture();

        fx.engineService.stageOpeningBase(player(OcServerTestSupport.PLAYER));
        // A second call with a fresh record (the persistence of the flag is another layer's
        // job): the in-memory staging set must absorb it.
        fx.engineService.stageOpeningBase(player(OcServerTestSupport.PLAYER));
        fx.engine.tick();
        fx.engine.tick();

        assertEquals(1, fx.engineService.getEntityOwners().size(),
                "exactly one claim for the player");
        assertEquals(1, countEntitiesOfType(fx, OcEngine.PLAYER_ENTITY_KEY), "exactly one player entity in the world");
        assertEquals(1, countBuildingsOfType(fx, OcEngine.WAREHOUSE_BUILDING_KEY), "exactly one warehouse in the world");
    }

    @Test
    @DisplayName("确定性：同一种子同一玩家两次运行落在同一地点")
    void theSameSeedHandsTheSamePlayerTheSameSite() {
        var first = OcServerTestSupport.bareFixture();
        first.engineService.stageOpeningBase(player(OcServerTestSupport.PLAYER));
        first.engine.tick();
        var firstWarehouse = spawnedWarehouse(first).getLocation();

        var second = OcServerTestSupport.bareFixture();
        second.engineService.stageOpeningBase(player(OcServerTestSupport.PLAYER));
        second.engine.tick();
        var secondWarehouse = spawnedWarehouse(second).getLocation();

        assertEquals(firstWarehouse.getX(), secondWarehouse.getX(), "same anchor x");
        assertEquals(firstWarehouse.getY(), secondWarehouse.getY(), "same anchor y");
    }

    @Test
    @DisplayName("surface only：即使挂了 hell 维度，开局基地也只生成在 surface")
    void theBaseNeverSpawnsInHell() {
        var fx = OcServerTestSupport.bareFixture();
        // Hang the hell dimension the way the content plugin does: its own map, flattened
        // behind the surface dimension.
        var hell = new OcEngineDimension(OcEngine.HELL_DIMENSION_NAME,
                "The burning underworld beneath the surface.", 0L,
                new OcEngineWeather("inferno", "test weather", 0L,
                        OcEngineTextures.DEFAULT_TEXTURE),
                new OcEngineNoiseChunkGenerator(7L));
        var hellMap = new OcEngineMap(OcEngine.HELL_MAP_NAME, "The underworld.", 0L);
        hellMap.getDimensions().add(hell);
        fx.engine.getMaps().add(hellMap);

        fx.engineService.stageOpeningBase(player(OcServerTestSupport.PLAYER));
        fx.engine.tick();

        assertSame(surface(fx), spawnedPlayer(fx).getChunk().getDimension(),
                "the player body stands in the surface dimension");
        assertSame(surface(fx), spawnedWarehouse(fx).getChunk().getDimension(),
                "the warehouse stands in the surface dimension");
    }

    @Test
    @DisplayName("库存认领：仓库地板与玩家背包登记给属主，属主 TRANSFER 通过（200 语义）")
    void theWarehouseFloorIsClaimedForTheOwner() {
        var fx = OcServerTestSupport.fixture();

        fx.engineService.stageOpeningBase(player(OcServerTestSupport.PLAYER));
        fx.engine.tick();

        var warehouse = spawnedWarehouse(fx);
        var spawned = spawnedPlayer(fx);
        long floorId = OcServerEngineService.apiId(warehouse.getInventories().get(0).getId());
        long bagId = OcServerEngineService.apiId(spawned.getInventories().get(0).getId());
        assertEquals(OcServerTestSupport.PLAYER,
                fx.engineService.getInventoryOwners().get(floorId),
                "the stock floor is claimed for the base's owner");
        assertEquals(OcServerTestSupport.PLAYER,
                fx.engineService.getInventoryOwners().get(bagId),
                "the player entity's bag is claimed alongside its body");

        // The browser transfer flow: opening ore moves from the warehouse floor into the own bag,
        // the source gate validates through the floor's claim and the task stages.
        var command = new OcServerApiCommand();
        command.setId(1L);
        command.setPlayerId(OcServerTestSupport.PLAYER);
        command.setType(OcServerApiCommandType.TRANSFER);
        command.setCreateTime(0L);
        command.setSourceInventoryId(floorId);
        command.setTargetInventoryId(bagId);
        command.setRecipeName(OcEngine.IRON_ORE_ITEM_KEY);
        command.setAmount("2");

        var staged = fx.engineService.submitCommand(command);
        assertTrue(staged instanceof OcEngineTransferTask,
                "the owner's warehouse transfer stages as a task");
    }

    @Test
    @DisplayName("清理：仓库离场后其地板的库存归属一并释放")
    void warehouseRemovalReleasesTheFloorClaim() {
        var fx = OcServerTestSupport.bareFixture();

        fx.engineService.stageOpeningBase(player(OcServerTestSupport.PLAYER));
        fx.engine.tick();

        var warehouse = spawnedWarehouse(fx);
        long floorId = OcServerEngineService.apiId(warehouse.getInventories().get(0).getId());
        assertEquals(OcServerTestSupport.PLAYER,
                fx.engineService.getInventoryOwners().get(floorId));

        // The host really leaves the world and the tracker books the removal key: the tick scan
        // releases the claims (the release decision runs on the tick thread), the persistence
        // pass deletes the document.
        var dimension = (io.github.sob1234509876.oc.engine.OcEngineDimension)
                warehouse.getLocation().getDimension();
        var chunkX = Math.floorDiv(warehouse.getLocation().getX(),
                io.github.sob1234509876.oc.engine.api.OcEngineApiChunk.DEFAULT_WIDTH);
        var chunkY = Math.floorDiv(warehouse.getLocation().getY(),
                io.github.sob1234509876.oc.engine.api.OcEngineApiChunk.DEFAULT_HEIGHT);
        dimension.loadChunk(chunkX, chunkY).removeBuilding(warehouse);
        fx.dirtyTracker.getRemovals().add("building:" + OcServerEngineService.apiId(warehouse.getId()));
        fx.engineService.tickOnce();
        fx.engineService.saveOnce();

        assertFalse(fx.engineService.getInventoryOwners().containsKey(floorId),
                "the floor claim follows the warehouse out of the world");
        assertFalse(fx.engineService.getHostInventories()
                        .containsKey(OcServerEngineService.apiId(warehouse.getId())),
                "the cleanup index drops the host entry");
    }

    @Test
    @DisplayName("登录序列：连续两轮 /player + /player/entity 只铸一个 player 身体与一份文档")
    void twoLoginSequencesSpawnExactlyOneBody() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerPlayerService(fx.playerDao, fx.engineService);
        var me = new OsaApiUser(List.of(), "", String.valueOf(OcServerTestSupport.PLAYER));
        me.setId(OcServerTestSupport.PLAYER);

        // Login one: /player resolves (and lazily creates) the record, /player/entity re-resolves
        // it a few ticks later — the grounding handshake and the mint complete in between.
        service.currentPlayer(me);
        fx.engineService.tickOnce();
        fx.engineService.tickOnce();
        fx.engineService.tickOnce();
        service.currentPlayer(me);
        fx.engineService.tickOnce();

        // Login two: the record persists in the dao, a real re-login re-reads exactly this state.
        service.currentPlayer(me);
        fx.engineService.tickOnce();
        fx.engineService.tickOnce();
        service.currentPlayer(me);
        fx.engineService.tickOnce();

        int bodies = 0;
        for (var dimension : fx.engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof io.github.sob1234509876.oc.engine.OcEngineChunk chunk))
                    continue;
                for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getType().getNameKey().equals(OcServerEngineService.PLAYER_ENTITY_KEY))
                        bodies++;
                }
            }
        }

        assertEquals(1, bodies, "one login sequence, one body — no matter how often it re-resolves");
    }

    @Test
    @DisplayName("复用不重铸：档案指向的活体若丢失归属，登录时重绑该身体而不是另铸一个")
    void aLiveRecordedBodyIsReboundNotReMinted() {
        var fx = OcServerTestSupport.fixture();
        var dimension = fx.engine.dimensions().get(0);
        var body = fx.spawnPlayer(2, 2);
        long bodyApiId = OcServerEngineService.apiId(body.getId());
        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        // The claim is lost (the recreated-record path, the old release-on-every-removal bug)
        // while the body stays alive, and the record still names it.
        fx.engineService.getEntityOwners().remove(bodyApiId);
        var record = new OcServerApiPlayer();
        record.setId(OcServerTestSupport.PLAYER);
        record.setEntityId(bodyApiId);
        record.setBaseSpawned(true);
        fx.playerDao.save(record);

        var service = new OcServerPlayerService(fx.playerDao, fx.engineService);
        var me = new OsaApiUser(List.of(), "", String.valueOf(OcServerTestSupport.PLAYER));
        me.setId(OcServerTestSupport.PLAYER);
        var player = service.currentPlayer(me);
        fx.engineService.tickOnce();
        fx.engineService.saveOnce();

        assertEquals(bodyApiId, player.getEntityId(), "the record rebinds the live body");
        assertEquals(OcServerTestSupport.PLAYER,
                fx.engineService.getEntityOwners().get(bodyApiId),
                "the body belongs to the account again");
        int bodies = 0;
        for (var raw : dimension.getLoadedChunks()) {
            if (!(raw instanceof io.github.sob1234509876.oc.engine.OcEngineChunk chunk))
                continue;
            for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                if (entity.getType().getNameKey().equals(OcServerEngineService.PLAYER_ENTITY_KEY))
                    bodies++;
            }
        }
        assertEquals(1, bodies, "the live body was rebound, not twinned");
    }

    // ---------- helpers ----------

    private OcServerApiPlayer player(long id) {
        var record = new OcServerApiPlayer();
        record.setId(id);
        return record;
    }

    private OcEngineDimension surface(OcServerTestSupport.Fixture fx) {
        return fx.engine.dimensions().get(0);
    }

    private OcEngineEntityInstance spawnedPlayer(OcServerTestSupport.Fixture fx) {
        return onlyEntityOfType(fx, OcEngine.PLAYER_ENTITY_KEY);
    }

    private OcEngineBuildingInstance spawnedWarehouse(OcServerTestSupport.Fixture fx) {
        OcEngineBuildingInstance found = null;
        for (OcEngineDimension dimension : fx.engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    if (building.getType().getNameKey().equals(OcEngine.WAREHOUSE_BUILDING_KEY)) {
                        if (found != null) {
                            throw new AssertionError("more than one warehouse in the world");
                        }
                        found = building;
                    }
                }
            }
        }
        assertNotNull(found, "no warehouse spawned");
        return found;
    }

    private OcEngineEntityInstance onlyEntityOfType(OcServerTestSupport.Fixture fx,
            String typeName) {
        OcEngineEntityInstance found = null;
        for (OcEngineDimension dimension : fx.engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getType().getNameKey().equals(typeName)) {
                        if (found != null) {
                            throw new AssertionError("more than one " + typeName + " in the world");
                        }
                        found = entity;
                    }
                }
            }
        }
        assertNotNull(found, "no " + typeName + " spawned");
        return found;
    }

    private int countEntitiesOfType(OcServerTestSupport.Fixture fx, String typeName) {
        int total = 0;
        for (OcEngineDimension dimension : fx.engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (var entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    if (entity.getType().getNameKey().equals(typeName)) {
                        total++;
                    }
                }
            }
        }
        return total;
    }

    private int countBuildingsOfType(OcServerTestSupport.Fixture fx, String typeName) {
        int total = 0;
        for (OcEngineDimension dimension : fx.engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    if (building.getType().getNameKey().equals(typeName)) {
                        total++;
                    }
                }
            }
        }
        return total;
    }

    // The engine quantities compare by value, never by identity.
    private void assertStock(OcEngineInventoryInstance stock, String itemName, long expected) {
        assertEquals(0L, OcEngineInventoryAccess.amountOf(stock, itemName)
                        .compareTo(OcEngineAmounts.natural(expected)),
                "the warehouse stock holds " + expected + " " + itemName);
    }

}
