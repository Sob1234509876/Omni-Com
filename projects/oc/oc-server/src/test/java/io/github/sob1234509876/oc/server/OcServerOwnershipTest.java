package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

// The ownership gate: only the player an instance was claimed for may command it, and an unclaimed
// instance (foreign entity) belongs to nobody. Inventory claims follow their host: claimed at
// spawn, validated straight off the inventoryOwners map, released when the host leaves the world.
class OcServerOwnershipTest {

    @Test
    @DisplayName("非属主玩家下达 MOVE 拒绝（403）")
    void nonOwnerMoveRejected() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);

        var command = fx.command(OcServerApiCommandType.MOVE);
        command.setPlayerId(OcServerTestSupport.PLAYER + 1);
        command.setEntityId(OcServerEngineService.apiId(player.getId()));
        command.setDimensionId(0L);
        command.setX(5d);
        command.setY(5d);

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(command));
        assertEquals(403, rejected.getStatus());
    }

    @Test
    @DisplayName("未被任何玩家领取的实体拒绝（403）")
    void unclaimedEntityRejected() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        fx.engineService.getEntityOwners().clear();

        var command = fx.command(OcServerApiCommandType.MOVE);
        command.setEntityId(OcServerEngineService.apiId(player.getId()));
        command.setDimensionId(0L);
        command.setX(5d);
        command.setY(5d);

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(command));
        assertEquals(403, rejected.getStatus());
    }

    @Test
    @DisplayName("非属主玩家的库存作为 TRANSFER 来源拒绝（403）")
    void nonOwnerSourceInventoryRejected() {
        var fx = OcServerTestSupport.fixture();
        var giver = fx.spawnPlayer(2, 2);
        var taker = fx.spawnPlayer(3, 3);

        var command = fx.command(OcServerApiCommandType.TRANSFER);
        command.setPlayerId(OcServerTestSupport.PLAYER + 1);
        command.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        command.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        command.setRecipeName("iron-ore");
        command.setAmount("2");

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(command));
        assertEquals(403, rejected.getStatus());
    }

    @Test
    @DisplayName("非属主玩家的仓库地板作为 TRANSFER 来源拒绝（403）")
    void nonOwnerWarehouseFloorRejected() {
        var fx = OcServerTestSupport.fixture();
        fx.engineService.stageOpeningBase(playerRecord(OcServerTestSupport.PLAYER));
        fx.engine.tick();
        var floor = warehouseFloor(fx);

        var command = fx.command(OcServerApiCommandType.TRANSFER);
        command.setPlayerId(OcServerTestSupport.PLAYER + 1);
        command.setSourceInventoryId(OcServerEngineService.apiId(floor.getId()));
        command.setTargetInventoryId(OcServerEngineService.apiId(floor.getId()));
        command.setRecipeName("iron-ore");
        command.setAmount("2");

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(command));
        assertEquals(403, rejected.getStatus());
    }

    @Test
    @DisplayName("宿主移除后释放认领：实体与其背包的库存归属一并清理")
    void hostRemovalReleasesTheClaims() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        long entityId = OcServerEngineService.apiId(player.getId());
        long bagId = OcServerEngineService.apiId(player.getInventories().get(0).getId());
        assertEquals(OcServerTestSupport.PLAYER, fx.engineService.getEntityOwners().get(entityId));
        assertEquals(OcServerTestSupport.PLAYER, fx.engineService.getInventoryOwners().get(bagId),
                "claim() covers the entity's inventory components");

        // The host really leaves the world (a death unstands the body), then the dirty tracker's
        // removal key follows: the tick scan releases the claims of a body that is gone (the
        // decision needs a live-world walk, so it runs on the tick thread), and the persistence
        // pass deletes the document. A removal key alone (a chunk crossing books the same key
        // for a body that is still alive elsewhere) keeps the claim.
        ((io.github.sob1234509876.oc.engine.OcEngineDimension) player.getLocation().getDimension())
                .loadChunk(0, 0).getEntities().remove(player);
        fx.dirtyTracker.getRemovals().add("entity:" + entityId);
        fx.engineService.tickOnce();
        fx.engineService.saveOnce();

        assertFalse(fx.engineService.getEntityOwners().containsKey(entityId),
                "the entity claim follows the host out of the world");
        assertFalse(fx.engineService.getInventoryOwners().containsKey(bagId),
                "the bag claim follows the host out of the world");
    }

    // ---------- helpers ----------

    private OcServerApiPlayer playerRecord(long id) {
        var record = new OcServerApiPlayer();
        record.setId(id);
        return record;
    }

    // The opening warehouse's stock floor: the only building type in the fixture world after a
    // fresh base spawn.
    private OcEngineApiInventoryInstance warehouseFloor(OcServerTestSupport.Fixture fx) {
        for (OcEngineDimension dimension : fx.engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    if (building.getType().getNameKey().equals(OcEngine.WAREHOUSE_BUILDING_KEY)) {
                        return building.getInventories().get(0);
                    }
                }
            }
        }
        throw new AssertionError("no warehouse floor in the world");
    }

}
