package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurretInstance;
import io.github.sob1234509876.oc.googology.Natural;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Type to instance deep copy: id uniqueness, back references, initialized live state and the spawn
 * helper. One behaviour group per @Test.
 */
class OcEngineInstancesTest {

    @Test
    @DisplayName("Type→Instance 深拷贝：组件列表逐个实例化且 getType 回指")
    void instantiateDeepCopiesComponents() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineEntity type = OcEngineTestSupport.entity("hauler");
        type.getInventories().add(OcEngineTestSupport.inventory("bag", true, false, 100L));
        type.getCarriers().add(OcEngineTestSupport.carrier(5L));
        type.getTurrets().add(OcEngineTestSupport.turret(OcEngineTestSupport.bullet(1L, 4L, 1d, 1L), 3));
        type.getAntiBullet().add(OcEngineTestSupport.antiBullet(4d, 8L));

        OcEngineEntityInstance instance = OcEngineInstances.instantiate(engine, type);
        assertEquals(2, instance.getInventories().size(),
                "the support entity's default bag plus the test added one");
        assertEquals(1, instance.getCarriers().size());
        assertEquals(1, instance.getTurrets().size());
        assertEquals(1, instance.getAntiBullet().size());
        assertSame(type, instance.getType());
        assertSame(type.getInventories().get(1), instance.getInventories().get(1).getType());
        assertSame(type.getCarriers().get(0), instance.getCarriers().get(0).getType());
        assertSame(type.getTurrets().get(0), instance.getTurrets().get(0).getType());
        assertSame(type.getAntiBullet().get(0), instance.getAntiBullet().get(0).getType());
    }

    @Test
    @DisplayName("实例 id 唯一且实例自带活体初值（血满盾满、流量满、电量满、usedSpace 为零）")
    void instancesStartWithInitializedLiveState() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineEntity type = OcEngineTestSupport.entity("worker");
        type.setMaxHealth(Natural.of(30L));
        type.setMaxShield(Natural.of(5L));
        type.getCarriers().add(OcEngineTestSupport.carrier(9L));
        type.getPortals().add(OcEngineTestSupport.portal(12L, 2));
        type.getAntiBullet().add(OcEngineTestSupport.antiBullet(3d, 15L));

        OcEngineEntityInstance first = OcEngineInstances.instantiate(engine, type);
        OcEngineEntityInstance second = OcEngineInstances.instantiate(engine, type);
        assertNotEquals(first.getId(), second.getId());
        assertEquals(Natural.of(30L), first.getHealth());
        assertEquals(Natural.of(5L), first.getShield());
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) first.getCarriers().get(0);
        assertEquals(Natural.ZERO, carrier.getUsedSpace());
        OcEnginePortalInstance portal = (OcEnginePortalInstance) first.getPortals().get(0);
        assertEquals(Natural.of(12L), portal.getFlow());
        assertNull(portal.getDestination(), "destination must be assigned before use");
        OcEngineAntiBulletInstance battery =
                (OcEngineAntiBulletInstance) first.getAntiBullet().get(0);
        assertEquals(Natural.of(15L), battery.getCurrentPower());
    }

    @Test
    @DisplayName("spawn 放置在区块中心并登记进区块实体列表，含 chunk 回指")
    void spawnPlacesEntityIntoChunk() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance instance = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("scout"), dimension, 10L, 12L);
        assertEquals(10.5d, instance.getX());
        assertEquals(12.5d, instance.getY());
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        assertSame(chunk, instance.getChunk());
        assertTrue(chunk.getEntities().contains(instance));
        assertTrue(OcEngineChunkAccess.entitiesIn(chunk).contains(instance));
    }

    @Test
    @DisplayName("组件实例化记录 owner：工厂/建造器/搬运器都能回查宿主")
    void componentInstancesRememberTheirOwner() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        OcEngineEntity type = OcEngineTestSupport.entity("builder-bot");
        type.getFactories().add(OcEngineTestSupport.factory(1L, 1L));
        type.getBuilders().add(OcEngineTestSupport.builder(1L));
        type.getCarriers().add(OcEngineTestSupport.carrier(4L));

        OcEngineEntityInstance instance = OcEngineInstances.instantiate(engine, type);
        assertSame(instance, ((OcEngineFactoryInstance) instance.getFactories().get(0)).getOwner());
        assertSame(instance, ((OcEngineBuilderInstance) instance.getBuilders().get(0)).getOwner());
        assertSame(instance, ((OcEngineCarrierInstance) instance.getCarriers().get(0)).getOwner());
    }

    @Test
    @DisplayName("库存访问助手：take/put 保持 usedSpace 一致且容量封顶")
    void inventoryAccessKeepsUsedSpaceConsistent() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance holder = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("pack-mule"), dimension, 3L, 3L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) holder.getInventories().get(0);
        var ore = OcEngineTestSupport.item("ore");
        bag.getType().setSize(Natural.of(10L));

        assertEquals(Natural.of(7L), OcEngineInventoryAccess.put(bag, ore, Natural.of(7L)),
                "put returns the amount actually stored");
        assertEquals(Natural.of(7L), bag.getUsedSpace());
        assertEquals(Natural.of(3L),
                OcEngineInventoryAccess.put(bag, ore, Natural.of(99L)), "capacity caps the put");
        assertEquals(Natural.of(10L), bag.getUsedSpace());
        assertTrue(OcEngineInventoryAccess.hasAtLeast(bag, "ore", Natural.of(10L)));
        assertEquals(Natural.of(4L), OcEngineInventoryAccess.take(bag, "ore", Natural.of(4L)));
        assertEquals(Natural.of(6L), bag.getUsedSpace());
        assertEquals(1, bag.getItems().size(), "a partial take keeps the stack");
        OcEngineInventoryAccess.take(bag, "ore", Natural.of(6L));
        assertEquals(0, bag.getItems().size(), "an emptied stack leaves the list");
        assertEquals(Natural.ZERO, bag.getUsedSpace());
    }

    @Test
    @DisplayName("数量助手：subtractClamped 防负、min/max 与比较工具正确")
    void amountHelpersArithmetic() {
        assertEquals(Natural.ZERO, OcEngineAmounts.subtractClamped(Natural.of(2L), Natural.of(5L)));
        assertEquals(Natural.of(3L), OcEngineAmounts.subtractClamped(Natural.of(8L), Natural.of(5L)));
        assertEquals(Natural.of(2L), OcEngineAmounts.min(Natural.of(2L), Natural.of(9L)));
        assertEquals(Natural.of(9L), OcEngineAmounts.max(Natural.of(2L), Natural.of(9L)));
        assertTrue(OcEngineAmounts.atLeast(Natural.of(5L), Natural.of(5L)));
        assertTrue(OcEngineAmounts.lessThan(Natural.of(4L), Natural.of(5L)));
        OcEngineItemStack stack = OcEngineTestSupport.stack(OcEngineTestSupport.item("ore"), 3L);
        assertEquals(Natural.of(3L), stack.getAmount());
    }
}
