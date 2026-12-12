package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// The ownership gate: only the player an instance was claimed for may command it, and an unclaimed
// instance (foreign entity) belongs to nobody.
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

}
