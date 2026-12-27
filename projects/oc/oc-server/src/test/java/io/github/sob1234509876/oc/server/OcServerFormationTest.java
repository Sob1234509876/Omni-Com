package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// MOVE_GROUP: the classic RTS box formation. Every entity of the group gets its own slot around
// the clicked point, the slots are laid out as a grid centred on the point, and the units keep
// their relative order (the y ordering below is the lateral axis for an eastbound move). One
// behaviour group per @Test.
class OcServerFormationTest {

    private static OcServerApiCommand groupMove(OcServerTestSupport.Fixture fx,
            List<OcEngineEntityInstance> units, double x, double y) {
        var command = fx.command(OcServerApiCommandType.MOVE_GROUP);
        var ids = new ArrayList<Long>();
        for (var unit : units) {
            ids.add(OcServerEngineService.apiId(unit.getId()));
        }
        command.setEntityIds(ids);
        command.setDimensionId(0L);
        command.setX(x);
        command.setY(y);
        return command;
    }

    private static List<long[]> destinations(List<OcEngineEntityInstance> units) {
        var out = new ArrayList<long[]>();
        for (var unit : units) {
            var order = assertInstanceOf(OcEngineMoveOrder.class, unit.getOrderQueue().peek());
            out.add(new long[]{order.getDestination().getX(), order.getDestination().getY()});
        }
        return out;
    }

    @Test
    @DisplayName("组队移动：每个单位一个互不相同的槽位，围绕目标点成网格，且保留左右顺序")
    void groupMoveAssignsDistinctSlotsInAGridKeepingLateralOrder() {
        var fx = OcServerTestSupport.fixture();
        var units = new ArrayList<OcEngineEntityInstance>();
        for (long tileY = 5; tileY <= 8; tileY++) {
            units.add(fx.spawnPlayer(4L, tileY));
        }

        // The clicked point is due east of the group's centre, so the lateral axis is y.
        var result = fx.engineService.submitCommand(groupMove(fx, units, 12.5, 7.0));

        assertEquals(4, assertInstanceOf(List.class, result).size(), "one order per entity");
        var dests = destinations(units);
        var unique = new HashSet<String>();
        for (var dest : dests) {
            unique.add(dest[0] + "," + dest[1]);
            assertTrue(dest[0] >= 10L && dest[0] <= 15L && dest[1] >= 4L && dest[1] <= 9L,
                    "slot near the clicked point: " + dest[0] + "," + dest[1]);
        }
        assertEquals(4, unique.size(), "every unit gets its own slot: " + unique);
        // Units were spawned top to bottom (y ascending); the lateral axis of an eastbound move is
        // y, and the grid has two columns, so the top two units take the top slots and the bottom
        // two the bottom slots: the destinations' y never go down.
        for (int index = 1; index < dests.size(); index++) {
            assertTrue(dests.get(index)[1] >= dests.get(index - 1)[1],
                    "lateral order is preserved: (" + dests.get(index - 1)[0] + ","
                            + dests.get(index - 1)[1] + ") then (" + dests.get(index)[0] + ","
                            + dests.get(index)[1] + ")");
        }
    }

    @Test
    @DisplayName("单单位 MOVE_GROUP 等同于普通 MOVE：目标就是点击的格")
    void aSingleUnitGoesToTheClickedTile() {
        var fx = OcServerTestSupport.fixture();
        var unit = fx.spawnPlayer(2L, 2L);

        fx.engineService.submitCommand(groupMove(fx, List.of(unit), 5.5, 6.9));

        var order = assertInstanceOf(OcEngineMoveOrder.class,
                unit.getOrderQueue().peek());
        assertEquals(5L, order.getDestination().getX());
        assertEquals(6L, order.getDestination().getY());
    }

    @Test
    @DisplayName("attackMove=true 产成 ATTACK_MOVE 订单（路上遇敌照打），阵型槽位相同")
    void attackMoveGroupBuildsAttackMoveOrders() {
        var fx = OcServerTestSupport.fixture();
        var units = new ArrayList<OcEngineEntityInstance>();
        for (long tileX = 4L; tileX <= 6L; tileX++) {
            units.add(fx.spawnPlayer(tileX, 4L));
        }
        var command = groupMove(fx, units, 12.5, 12.5);
        command.setAttackMove(true);

        fx.engineService.submitCommand(command);

        for (var unit : units) {
            var order = assertInstanceOf(OcEngineAttackMoveOrder.class,
                    unit.getOrderQueue().peek());
            assertTrue(order.getDestination().getX() >= 10L && order.getDestination().getY() >= 10L);
        }
    }

    @Test
    @DisplayName("组队移动被拒：无 entityIds / 目标格不可通行 / 目标格被围死 → 400，且不留半个订单")
    void groupMoveIsRefusedWhole() {
        var fx = OcServerTestSupport.fixture();
        var units = new ArrayList<OcEngineEntityInstance>();
        for (long tileY = 5L; tileY <= 6L; tileY++) {
            units.add(fx.spawnPlayer(4L, tileY));
        }

        var missing = fx.command(OcServerApiCommandType.MOVE_GROUP);
        missing.setDimensionId(0L);
        missing.setX(10.5);
        missing.setY(10.5);
        var noIds = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(missing));
        assertEquals(400, noIds.getStatus());

        // A rock tile on the clicked point: the whole command is refused, nothing is queued.
        OcEngineChunk chunk = fx.engine.dimensions().get(0).loadChunk(0L, 0L);
        chunk.setTile(12, 12, new OcEngineTile("rock", "test rock", 0L, "#6b6b6b"));
        var ontoRock = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(groupMove(fx, units, 12.5, 12.5)));
        assertEquals(400, ontoRock.getStatus());
        assertEquals("Destination tile is impassable", ontoRock.getMessage());
        for (var unit : units) {
            assertTrue(unit.getOrderQueue().isEmpty(), "no half-queued group move");
        }

        // A slot that falls on the rock is nudged to a free walkable tile: the group still moves
        // and every order lands on passable ground.
        chunk.setTile(12, 12, new OcEngineTile("grass", "test grass", 0L, "#5a9e4b"));
        chunk.setTile(11, 11, new OcEngineTile("rock", "test rock", 0L, "#6b6b6b"));
        fx.engineService.submitCommand(groupMove(fx, units, 10.5, 10.5));
        var passability = fx.engine.passability(fx.engine.dimensions().get(0));
        var dests = destinations(units);
        for (var dest : dests) {
            assertTrue(passability.passable((int) dest[0], (int) dest[1]),
                    "slot " + dest[0] + "," + dest[1] + " is walkable ground");
        }
        assertTrue(dests.get(0)[0] != 11L || dests.get(0)[1] != 11L, "the rock tile is not a slot");
    }
}
