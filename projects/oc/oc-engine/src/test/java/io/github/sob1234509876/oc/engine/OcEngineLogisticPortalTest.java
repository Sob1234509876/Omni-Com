package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntityTag;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.task.OcEngineLoadTask;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.engine.task.OcEngineUnloadTask;
import io.github.sob1234509876.oc.googology.Natural;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Logistic and portal systems: transfers with capacity bounds, cargo loading/unloading with tag
 * filters and space limits, and the portal flow budget. One behaviour group per @Test.
 */
class OcEngineLogisticPortalTest {

    @Test
    @DisplayName("transfer 任务：源扣目标加，完成置 done 标记")
    void transferMovesItemsAndMarksDone() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var ore = OcEngineTestSupport.item("ore");
        OcEngineEntityInstance from = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("sender"), dimension, 4L, 4L);
        OcEngineEntityInstance to = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("receiver"), dimension, 6L, 6L);
        OcEngineInventoryAccess.put((OcEngineInventoryInstance) from.getInventories().get(0), ore,
                Natural.of(10L));
        OcEngineTransferTask task = new OcEngineTransferTask("test", 0L,
                (OcEngineInventoryInstance) from.getInventories().get(0),
                (OcEngineInventoryInstance) to.getInventories().get(0),
                OcEngineTestSupport.stack(ore, 6L));
        engine.submit(task);

        assertFalse(task.isDone());
        engine.tick();
        assertTrue(task.isDone(), "the logistic phase executed the task this tick");
        assertEquals(Natural.of(4L), OcEngineInventoryAccess.amountOf(
                (OcEngineInventoryInstance) from.getInventories().get(0), "ore"));
        assertEquals(Natural.of(6L), OcEngineInventoryAccess.amountOf(
                (OcEngineInventoryInstance) to.getInventories().get(0), "ore"));
        assertEquals(Natural.of(6L),
                ((OcEngineInventoryInstance) to.getInventories().get(0)).getUsedSpace());
    }

    @Test
    @DisplayName("transfer 不足部分：按源库存与目标容量取小，多余请求被裁剪")
    void transferIsBoundedByStockAndCapacity() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var ore = OcEngineTestSupport.item("ore");
        OcEngineEntityInstance from = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("thin-sender"), dimension, 4L, 4L);
        OcEngineEntityInstance to = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("small-receiver"), dimension, 6L, 6L);
        ((OcEngineInventoryInstance) to.getInventories().get(0)).getType().setSize(Natural.of(3L));
        OcEngineInventoryAccess.put((OcEngineInventoryInstance) from.getInventories().get(0), ore,
                Natural.of(9L));
        OcEngineTransferTask task = new OcEngineTransferTask("test", 0L,
                (OcEngineInventoryInstance) from.getInventories().get(0),
                (OcEngineInventoryInstance) to.getInventories().get(0),
                OcEngineTestSupport.stack(ore, 8L));
        engine.submit(task);

        engine.tick();
        assertEquals(Natural.of(6L), OcEngineInventoryAccess.amountOf(
                (OcEngineInventoryInstance) from.getInventories().get(0), "ore"),
                "only the 3 items the target could store left the source");
        assertEquals(Natural.of(3L), OcEngineInventoryAccess.amountOf(
                (OcEngineInventoryInstance) to.getInventories().get(0), "ore"));
        assertTrue(task.isDone(), "the attempt still completes the task");
    }

    @Test
    @DisplayName("load 任务：白/黑名单过滤且容量上限内装载，装载后实体离开区块")
    void loadRespectsTagsAndCapacity() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntity carrierType = OcEngineTestSupport.entity("carrier-bot");
        OcEngineCarrierInstance carrier = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.carrier(2L));
        OcEngineEntityInstance master = OcEngineInstances.spawn(engine, carrierType, dimension, 4L, 4L);
        carrier.setOwner(master);
        master.getCarriers().add(carrier);

        OcEngineEntity cargoType = OcEngineTestSupport.entity("crate");
        OcEngineEntityTag heavy = OcEngineTestSupport.entityTag("heavy");
        cargoType.getTags().add(heavy);
        OcEngineEntityInstance crateA = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("crate"), dimension, 5L, 4L);
        OcEngineEntityInstance crateB = OcEngineInstances.spawn(engine, cargoType, dimension, 6L, 4L);
        OcEngineEntityInstance crateC = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("crate"), dimension, 7L, 4L);

        carrier.getType().getEntityBlackList().add(heavy);
        OcEngineLoadTask task = new OcEngineLoadTask("test", 0L, carrier,
                List.of(crateA, crateB, crateC));
        engine.submit(task);

        engine.tick();
        assertEquals(2, carrier.getEntities().size(), "the heavy tagged crate was rejected");
        assertFalse(carrier.getEntities().contains(crateB));
        assertEquals(Natural.of(2L), carrier.getUsedSpace());
        assertNull(crateA.getChunk());
        assertNull(crateC.getChunk());
        assertFalse(dimension.loadChunk(0L, 0L).getEntities().contains(crateA));

        // A third crate would exceed the size 3 carrier together with the two already loaded.
        OcEngineEntityInstance crateD = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("crate"), dimension, 8L, 4L);
        OcEngineLoadTask overflow = new OcEngineLoadTask("test", 1L, carrier, List.of(crateD));
        engine.submit(overflow);
        engine.tick();
        assertEquals(2, carrier.getEntities().size(), "used 2 of maxSize 2: no room left");
        assertSame(dimension.loadChunk(0L, 0L), crateD.getChunk());
    }

    @Test
    @DisplayName("unload 任务：实体回到宿主位置所在区块，usedSpace 相应减少")
    void unloadPlacesEntitiesAtTheOwner() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntity carrierType = OcEngineTestSupport.entity("mule");
        OcEngineCarrierInstance carrier = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.carrier(5L));
        OcEngineEntityInstance master = OcEngineInstances.spawn(engine, carrierType, dimension, 9L, 9L);
        carrier.setOwner(master);
        master.getCarriers().add(carrier);
        OcEngineEntityInstance crate = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("crate"), dimension, 20L, 20L);
        OcEngineLoadTask load = new OcEngineLoadTask("test", 0L, carrier, List.of(crate));
        engine.submit(load);
        engine.tick();
        assertNull(crate.getChunk());

        OcEngineUnloadTask unload = new OcEngineUnloadTask("test", 1L, carrier, List.of(crate));
        engine.submit(unload);
        engine.tick();
        assertSame(dimension.loadChunk(0L, 0L), crate.getChunk());
        assertEquals(master.getX(), crate.getX(), "dropped at the owner's position");
        assertEquals(Natural.ZERO, carrier.getUsedSpace());
        assertTrue(dimension.loadChunk(0L, 0L).getEntities().contains(crate));
    }

    @Test
    @DisplayName("portal 任务：流预算校验、扣 flow、实体跨维度移动到目标点")
    void portalMovesTheEntityAcrossDimensions() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension surface = OcEngineTestSupport.dimension(engine);
        OcEngineDimension moon = OcEngineTestSupport.secondDimension(engine);
        OcEngineEntity travellerType = OcEngineTestSupport.entity("traveller");
        travellerType.getPortals().add(OcEngineTestSupport.portal(10L, 2));
        OcEngineEntityInstance traveller = OcEngineInstances.spawn(engine, travellerType, surface, 3L, 3L);
        OcEngineEntityInstance helper = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("helper"), moon, 1L, 1L);
        var portal = (io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance) traveller.getPortals().get(0);
        portal.setDestination(new OcEngineLocation(moon, 5L, 5L));

        engine.submit(new OcEnginePortalTask("test", 0L, portal, traveller));
        engine.tick();
        assertEquals(5.5d, traveller.getX());
        assertEquals(5.5d, traveller.getY());
        assertSame(moon.loadChunk(0L, 0L), traveller.getChunk());
        assertTrue(moon.loadChunk(0L, 0L).getEntities().contains(traveller));
        assertFalse(surface.loadChunk(0L, 0L).getEntities().contains(traveller));
        assertEquals(Natural.of(8L), portal.getFlow(), "flow 10 - rate 2 per entity");
    }

    @Test
    @DisplayName("portal 流量不足或未设目的地时跳过，实体留在原地")
    void portalSkipsWithoutBudgetOrDestination() {
        OcEngine engine = OcEngineTestSupport.engine(6L);
        OcEngineDimension surface = OcEngineTestSupport.dimension(engine);
        OcEngineDimension moon = OcEngineTestSupport.secondDimension(engine);
        OcEngineEntity travellerType = OcEngineTestSupport.entity("broke-traveller");
        travellerType.getPortals().add(OcEngineTestSupport.portal(1L, 5));
        OcEngineEntityInstance traveller = OcEngineInstances.spawn(engine, travellerType, surface, 3L, 3L);
        OcEngineInstances.spawn(engine, OcEngineTestSupport.entity("moon-keeper"), moon, 1L, 1L);
        var portal = (io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance) traveller.getPortals().get(0);
        portal.setDestination(new OcEngineLocation(moon, 5L, 5L));

        engine.submit(new OcEnginePortalTask("test", 0L, portal, traveller));
        engine.tick();
        assertSame(surface.loadChunk(0L, 0L), traveller.getChunk(),
                "flow 1 < rate 5: the task is skipped");
        assertEquals(Natural.of(1L), portal.getFlow(), "no budget was spent");

        portal.setDestination(null);
        portal.setFlow(Natural.of(10L));
        engine.submit(new OcEnginePortalTask("test", 1L, portal, traveller));
        engine.tick();
        assertSame(surface.loadChunk(0L, 0L), traveller.getChunk(), "no destination: skipped");
        assertEquals(3.5d, traveller.getX());
    }

    @Test
    @DisplayName("管道流量在再生阶段回复且不超过 maxFlow")
    void pipesRegenerateFlow() {
        OcEngine engine = OcEngineTestSupport.engine(7L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance holder = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("pipe-holder"), dimension, 4L, 4L);
        OcEngineInventoryInstance sink = (OcEngineInventoryInstance) holder.getInventories().get(0);
        var pipeType = OcEngineTestSupport.pipe(10L, 3L);
        var pipe = OcEngineInstances.instantiate(engine, pipeType, sink);
        pipe.setFlow(Natural.of(2L));
        dimension.loadChunk(0L, 0L).getPipes().add(pipe);

        engine.tick();
        assertEquals(Natural.of(5L), pipe.getFlow(), "2 + 3 regeneration");
        engine.tick();
        assertEquals(Natural.of(8L), pipe.getFlow());
        engine.tick();
        assertEquals(Natural.of(10L), pipe.getFlow(), "capped at maxFlow");
        engine.tick();
        assertEquals(Natural.of(10L), pipe.getFlow());
    }
}
