package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.OcEngineCarrier;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineBoardOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineDebarkOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Board and debark as order queue concerns: a board order marches the executor to the carrier
// owner, then capacity and the entity tag filter decide between boarding (out of the world, into
// carrier.getEntities()) and dropping the order; a debark order pops the passengers back onto the
// first passable tiles around the vehicle. One behaviour group per @Test.
class OcEngineCarrierTest {

    // Stamps the tiles up to the given coordinate walkable, so board marches stay on open ground.
    private static void stampGrass(OcEngineDimension dimension, long maxTileX, long maxTileY) {
        OcEngineTile grass = new OcEngineTile("grass", "test grass", 0L, "#5a9e4b");
        for (long cx = 0L; cx <= Math.floorDiv(maxTileX, OcEngineChunk.DEFAULT_WIDTH); cx++) {
            for (long cy = 0L; cy <= Math.floorDiv(maxTileY, OcEngineChunk.DEFAULT_HEIGHT); cy++) {
                OcEngineChunk stamped = dimension.loadChunk(cx, cy);
                for (int ty = 0; ty < OcEngineChunk.DEFAULT_HEIGHT; ty++) {
                    for (int tx = 0; tx < OcEngineChunk.DEFAULT_WIDTH; tx++) {
                        stamped.setTile(tx, ty, grass);
                    }
                }
            }
        }
    }

    // An entity type with the given carrier hold weight (crewSize); its collision size stays 1.
    private static OcEngineEntity crewType(String name, long crewSize) {
        OcEngineEntity type = OcEngineTestSupport.entity(name);
        type.setCrewSize(OcEngineAmounts.natural(crewSize));
        return type;
    }

    // A vehicle entity carrying one carrier component, spawned at the given tile.
    private static OcEngineEntityInstance vehicle(OcEngine engine, OcEngineDimension dimension,
            long maxSize, long tileX, long tileY) {
        OcEngineEntity type = OcEngineTestSupport.entity("truck");
        type.getCarriers().add(OcEngineTestSupport.carrier(maxSize));
        return OcEngineInstances.spawn(engine, type, dimension,
                tileX, tileY);
    }

    @Test
    @DisplayName("Board：接触后进舱——实体不在任何 chunk、usedSpace 增加、entities 含它、订单完成")
    void boardOrderLoadsTheEntityIntoTheCarrier() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 10L);
        OcEngineEntityInstance truck = vehicle(engine, dimension, 2L, 8L, 4L);
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) truck.getCarriers().get(0);
        OcEngineEntityInstance rider = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("rider"), dimension, 6L, 4L);
        rider.getOrderQueue().offer(new OcEngineBoardOrder("test", carrier));

        // Two marching ticks bring the rider into contact range, the third boards it.
        for (int i = 0; i < 3; i++) {
            engine.tick();
        }
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        assertFalse(OcEngineChunkAccess.entitiesIn(chunk).contains(rider),
                "the rider left the chunk's entity list");
        assertNull(rider.getChunk(), "the rider is out of the world");
        assertEquals(1, carrier.getEntities().size());
        assertTrue(carrier.getEntities().contains(rider), "the rider rides in the carrier");
        OcEngineTestSupport.assertAmount(1L, carrier.getUsedSpace());
        assertEquals(8.5d, rider.getLocation().getX(), "the ride position is the vehicle position");
        assertEquals(4.5d, rider.getLocation().getY());
        assertTrue(rider.getOrderQueue().getCurrent().get().isEmpty(), "the board order completed");
        assertEquals(1, OcEngineChunkAccess.entitiesIn(chunk).size(),
                "only the vehicle remains in the chunk; the frozen rider is not ticked any more");
    }

    @Test
    @DisplayName("Board 自登车拒绝：载具自己的 carrier 不会吞掉载具，订单被丢弃、车与世界都在")
    void selfBoardOrderIsDroppedAndTheVehicleStaysInTheWorld() {
        OcEngine engine = OcEngineTestSupport.engine(11L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 10L);
        OcEngineEntityInstance truck = vehicle(engine, dimension, 2L, 8L, 4L);
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) truck.getCarriers().get(0);
        truck.getOrderQueue().offer(new OcEngineBoardOrder("test", carrier));

        engine.tick();
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        assertTrue(OcEngineChunkAccess.entitiesIn(chunk).contains(truck),
                "the vehicle stays in the world");
        assertNotNull(truck.getChunk(), "the vehicle keeps its chunk back-reference");
        assertTrue(carrier.getEntities().isEmpty(), "the carrier did not swallow its own host");
        OcEngineTestSupport.assertAmount(0L, carrier.getUsedSpace());
        assertTrue(truck.getOrderQueue().getCurrent().get().isEmpty(),
                "the self-board order was dropped");
    }

    @Test
    @DisplayName("Board 容量按 crewSize 计：两辆坦克 50×2 占满 100（通用 size 仍为 1），第三个乘员被拒；Debark 按 crewSize 归还")
    void boardCapacityUsesCrewSize() {
        OcEngine engine = OcEngineTestSupport.engine(12L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 10L);
        OcEngineEntityInstance truck = vehicle(engine, dimension, 100L, 8L, 4L);
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) truck.getCarriers().get(0);
        OcEngineEntityInstance tankA = OcEngineInstances.spawn(engine, crewType("tank", 50L),
                dimension, 8L, 4L);
        OcEngineEntityInstance tankB = OcEngineInstances.spawn(engine, crewType("tank", 50L),
                dimension, 8L, 4L);
        OcEngineEntityInstance soldier = OcEngineInstances.spawn(engine, crewType("soldier", 5L),
                dimension, 8L, 4L);
        OcEngineTestSupport.assertAmount(1L, tankA.getType().getSize());
        OcEngineTestSupport.assertAmount(50L, tankA.getType().getCrewSize());

        tankA.getOrderQueue().offer(new OcEngineBoardOrder("test", carrier));
        engine.tick();
        assertTrue(carrier.getEntities().contains(tankA), "the first tank boarded");
        OcEngineTestSupport.assertAmount(50L, carrier.getUsedSpace(), "a tank takes 50 crew slots");

        tankB.getOrderQueue().offer(new OcEngineBoardOrder("test", carrier));
        engine.tick();
        assertTrue(carrier.getEntities().contains(tankB), "the second tank boarded");
        OcEngineTestSupport.assertAmount(100L, carrier.getUsedSpace(), "two tanks fill the bed");

        soldier.getOrderQueue().offer(new OcEngineBoardOrder("test", carrier));
        engine.tick();
        assertFalse(carrier.getEntities().contains(soldier), "the full bed refuses the soldier");
        assertNotNull(soldier.getChunk(), "the refused soldier stays in the world");
        assertTrue(soldier.getOrderQueue().getCurrent().get().isEmpty(),
                "the refused board order was dropped");
        OcEngineTestSupport.assertAmount(100L, carrier.getUsedSpace(), "the refusal changed nothing");

        truck.getOrderQueue().offer(new OcEngineDebarkOrder("test"));
        engine.tick();
        assertTrue(carrier.getEntities().isEmpty(), "both tanks are back in the world");
        OcEngineTestSupport.assertAmount(0L, carrier.getUsedSpace(), "debark released the crew weight");
    }

    @Test
    @DisplayName("Board 满舱拒绝：freeSpace 放不下该实体时订单被丢弃，实体留在世界")
    void boardOrderIsDroppedWhenTheCarrierIsFull() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 10L);
        OcEngineEntityInstance truck = vehicle(engine, dimension, 1L, 8L, 4L);
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) truck.getCarriers().get(0);
        // Pre-load the single slot directly, so the capacity check has something to refuse.
        OcEngineEntityInstance cargo = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("cargo"));
        carrier.getEntities().add(cargo);
        carrier.setUsedSpace(OcEngineAmounts.natural(1L));

        // Standing on the vehicle tile: contact range on the very first tick.
        OcEngineEntityInstance rider = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("rider"), dimension, 8L, 4L);
        rider.getOrderQueue().offer(new OcEngineBoardOrder("test", carrier));

        engine.tick();
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        assertTrue(OcEngineChunkAccess.entitiesIn(chunk).contains(rider),
                "the refused rider stays in the world");
        assertNotNull(rider.getChunk(), "the refused rider keeps its chunk back-reference");
        assertEquals(1, carrier.getEntities().size(), "the cargo slot was untouched");
        assertTrue(rider.getOrderQueue().getCurrent().get().isEmpty(),
                "the refused board order was dropped");
    }

    @Test
    @DisplayName("Board 过滤拒绝：实体 tags 未过 carrier 白名单时订单被丢弃")
    void boardOrderIsDroppedWhenTheTagsAreFiltered() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 10L);
        OcEngineEntity truckType = OcEngineTestSupport.entity("truck");
        OcEngineCarrier carrierType = OcEngineTestSupport.carrier(5L);
        carrierType.getEntityWhiteList().add(OcEngineTestSupport.entityTag("mech"));
        truckType.getCarriers().add(carrierType);
        OcEngineEntityInstance truck = OcEngineInstances.spawn(engine, truckType, dimension,
                8L, 4L);
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) truck.getCarriers().get(0);
        // The rider carries no tags, so the mech-only white list refuses it.
        OcEngineEntityInstance rider = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("rider"), dimension, 8L, 4L);
        rider.getOrderQueue().offer(new OcEngineBoardOrder("test", carrier));

        engine.tick();
        assertTrue(OcEngineChunkAccess.entitiesIn(dimension.loadChunk(0L, 0L)).contains(rider),
                "the filtered rider stays in the world");
        assertTrue(carrier.getEntities().isEmpty(), "nothing boarded");
        assertTrue(rider.getOrderQueue().getCurrent().get().isEmpty(),
                "the filtered board order was dropped");
    }

    @Test
    @DisplayName("Debark：乘客弹出回世界（可通行格）、usedSpace 递减、订单完成")
    void debarkOrderPopsThePassengersBackIntoTheWorld() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 10L);
        OcEngineEntityInstance truck = vehicle(engine, dimension, 5L, 8L, 4L);
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) truck.getCarriers().get(0);
        // Two passengers pre-loaded and out of the world (never spawned).
        OcEngineEntityInstance first = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("p1"));
        OcEngineEntityInstance second = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("p2"));
        carrier.getEntities().add(first);
        carrier.getEntities().add(second);
        carrier.setUsedSpace(OcEngineAmounts.natural(2L));

        truck.getOrderQueue().offer(new OcEngineDebarkOrder("test"));
        engine.tick();
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        assertTrue(OcEngineChunkAccess.entitiesIn(chunk).contains(first),
                "the first passenger re-entered the world");
        assertTrue(OcEngineChunkAccess.entitiesIn(chunk).contains(second),
                "the second passenger re-entered the world");
        assertNotNull(first.getChunk(), "the passenger rides its chunk again");
        assertTrue(Math.abs(first.getLocation().getX() - 8.5d) <= 1.5d
                        && Math.abs(first.getLocation().getY() - 4.5d) <= 1.5d,
                "the passenger landed on a tile around the vehicle, at "
                        + first.getLocation().getX() + "," + first.getLocation().getY());
        assertEquals(0, carrier.getEntities().size(), "the carrier is empty");
        OcEngineTestSupport.assertAmount(0L, carrier.getUsedSpace());
        assertTrue(truck.getOrderQueue().getCurrent().get().isEmpty(), "the order completed");
    }

    @Test
    @DisplayName("Debark 无处可放：四周全部不可通行时乘客留在舱内，订单仍完成（单轮清扫）")
    void debarkKeepsPassengersAboardWhenNoTileIsFree() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 10L);
        OcEngineEntityInstance truck = vehicle(engine, dimension, 5L, 8L, 4L);
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) truck.getCarriers().get(0);
        OcEngineEntityInstance passenger = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("p1"));
        carrier.getEntities().add(passenger);
        carrier.setUsedSpace(OcEngineAmounts.natural(1L));

        // Flood the 3x3 around the vehicle, so the spawn offset sweep finds nothing passable.
        OcEngineTile water = new OcEngineTile("water", "test water", 0L, "#3a6ea5");
        for (long ty = 3L; ty <= 5L; ty++) {
            for (long tx = 7L; tx <= 9L; tx++) {
                dimension.loadChunk(0L, 0L).setTile((int) tx, (int) ty, water);
            }
        }

        truck.getOrderQueue().offer(new OcEngineDebarkOrder("test"));
        engine.tick();
        assertNull(passenger.getChunk(), "no free tile: the passenger stays aboard");
        assertEquals(1, carrier.getEntities().size());
        OcEngineTestSupport.assertAmount(1L, carrier.getUsedSpace());
        assertTrue(truck.getOrderQueue().getCurrent().get().isEmpty(),
                "the one pass sweep completes the order either way");
    }
}
