package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrier;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Boarding takes a body out of every chunk (it lives in the carrier while aboard). The scan
// sees that as a removal, and the claim cleanup used to treat it like a death: the rider lost
// its ownership claim (and its bag's) and could not be commanded again after debarking. These
// tests drive the real server tick path (dirty scan + claim release) around a full
// board -> debark round trip.
class OcServerCarrierOwnershipTest {

    @Test
    @DisplayName("乘员上车保留归属：下车后仍能下 MOVE，背包也能作为 TRANSFER 源")
    void boardedRiderKeepsOwnershipAndInventoryClaimAfterDebark() {
        var fx = OcServerTestSupport.fixture();
        var rider = fx.spawnPlayer(2, 2);
        var vehicle = spawnCarrierVehicle(fx, 6, 6);
        var carrier = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);

        var board = fx.command(OcServerApiCommandType.BOARD);
        board.setEntityId(OcServerEngineService.apiId(rider.getId()));
        board.setComponentId(OcServerEngineService.apiId(carrier.getId()));
        fx.engineService.submitCommand(board);

        // The server tick path: the rider marches to the truck and boards; the dirty scan then
        // files the removal and the claim cleanup runs on the same tick.
        boolean boarded = false;
        for (int tick = 0; tick < 200 && !boarded; tick++) {
            fx.engineService.tickOnce();
            boarded = !carrier.getEntities().isEmpty();
        }
        assertTrue(boarded, "the rider boarded the carrier");
        assertNull(rider.getChunk(), "the rider left the world while aboard");

        // Stay aboard long enough for the scan and cleanup to run while the rider is absent.
        for (int tick = 0; tick < 5; tick++) {
            fx.engineService.tickOnce();
        }
        assertTrue(!carrier.getEntities().isEmpty(), "the rider is still aboard");

        var debark = fx.command(OcServerApiCommandType.DEBARK);
        debark.setComponentId(OcServerEngineService.apiId(carrier.getId()));
        fx.engineService.submitCommand(debark);

        boolean outside = false;
        for (int tick = 0; tick < 50 && !outside; tick++) {
            fx.engineService.tickOnce();
            outside = rider.getChunk() != null;
        }
        assertTrue(outside, "the rider is back in the world");
        assertNotNull(rider.getType(), "the same rider instance came back");

        // The entity claim survived: the rider is still the player's to command.
        var move = fx.command(OcServerApiCommandType.MOVE);
        move.setEntityId(OcServerEngineService.apiId(rider.getId()));
        move.setDimensionId(0L);
        move.setX(3.5);
        move.setY(2.5);
        assertInstanceOf(OcEngineMoveOrder.class, fx.engineService.submitCommand(move),
                "the rider answers its owner's MOVE after debarking");

        // The inventory claim survived too: the rider's bag still works as a TRANSFER source.
        var riderBag = rider.getInventories().get(0);
        var vehicleBag = vehicle.getInventories().get(0);
        var transfer = fx.command(OcServerApiCommandType.TRANSFER);
        transfer.setSourceInventoryId(OcServerEngineService.apiId(riderBag.getId()));
        transfer.setTargetInventoryId(OcServerEngineService.apiId(vehicleBag.getId()));
        transfer.setRecipeName(OcEngine.IRON_ORE_ITEM_KEY);
        transfer.setAmount("1");
        assertInstanceOf(OcEngineTransferTask.class, fx.engineService.submitCommand(transfer),
                "the rider's bag is still owned by the player after debarking");
    }

    @Test
    @DisplayName("载具被摧毁时连同乘员归属一起释放（不会留下无法指挥的孤儿）")
    void destroyedVehicleReleasesItsPassengersClaims() {
        var fx = OcServerTestSupport.fixture();
        var rider = fx.spawnPlayer(2, 2);
        var vehicle = spawnCarrierVehicle(fx, 6, 6);
        var carrier = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);

        var board = fx.command(OcServerApiCommandType.BOARD);
        board.setEntityId(OcServerEngineService.apiId(rider.getId()));
        board.setComponentId(OcServerEngineService.apiId(carrier.getId()));
        fx.engineService.submitCommand(board);

        boolean boarded = false;
        for (int tick = 0; tick < 200 && !boarded; tick++) {
            fx.engineService.tickOnce();
            boarded = !carrier.getEntities().isEmpty();
        }
        assertTrue(boarded, "the rider boarded the carrier");
        // Let the scan file the rider's removal and the claim hold while it is aboard.
        for (int tick = 0; tick < 5; tick++) {
            fx.engineService.tickOnce();
        }

        // The truck is destroyed with its passenger aboard. The engine drops the rider with the
        // vehicle; the server must not keep a claim for a body that can never be commanded again.
        io.github.sob1234509876.oc.engine.sim.OcEngineCombatSystem.kill(vehicle);
        for (int tick = 0; tick < 5; tick++) {
            fx.engineService.tickOnce();
        }
        assertNull(vehicle.getChunk(), "the vehicle left the world");

        var riderId = OcServerEngineService.apiId(rider.getId());
        assertFalse(fx.engineService.getEntityOwners().containsKey(riderId),
                "the rider lost with its truck gives its claim back");
        assertFalse(fx.engineService.getEntityOwners().containsKey(
                        OcServerEngineService.apiId(vehicle.getId())),
                "the destroyed vehicle's claim is released too");
    }

    // A vehicle entity with one carrier component (the owner link is set by the spawn flow).
    @Test
    @DisplayName("BOARD 拒绝单位登入自己：400，订单不入队，载具货舱保持为空")
    void boardCommandRefusesSelfBoarding() {
        var fx = OcServerTestSupport.fixture();
        var vehicle = spawnCarrierVehicle(fx, 6, 6);
        var carrier = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);

        var board = fx.command(OcServerApiCommandType.BOARD);
        board.setEntityId(OcServerEngineService.apiId(vehicle.getId()));
        board.setComponentId(OcServerEngineService.apiId(carrier.getId()));
        var rejected = org.junit.jupiter.api.Assertions.assertThrows(
                io.github.sob1234509876.oc.server.service.OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(board));
        assertEquals(400, rejected.getStatus(), "a vehicle cannot board its own carrier");
        assertTrue(vehicle.getOrderQueue().isEmpty(), "no board order was queued");
        assertTrue(carrier.getEntities().isEmpty(), "the carrier is still empty");
    }

    private OcEngineEntityInstance spawnCarrierVehicle(OcServerTestSupport.Fixture fx,
            long tileX, long tileY) {
        var type = new OcEngineEntity("ownership-vehicle", "test vehicle", 0L);
        var bag = new OcEngineInventory("ownership-vehicle-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        type.getCarriers().add(new OcEngineCarrier("ownership-hold", "test carrier hold", 0L));

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0),
                tileX, tileY);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()),
                OcServerTestSupport.PLAYER);
        return instance;
    }
}
