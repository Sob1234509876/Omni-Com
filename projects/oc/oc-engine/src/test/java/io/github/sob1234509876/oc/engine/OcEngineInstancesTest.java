package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.collection.OccSubscription;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Type to instance deep copy: id uniqueness, back references, initialized live state and the
// spawn helper. One behaviour group per @Test.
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
        type.setMaxHealth(OcEngineAmounts.natural(30L));
        type.setMaxShield(OcEngineAmounts.natural(5L));
        type.getCarriers().add(OcEngineTestSupport.carrier(9L));
        type.getPortals().add(OcEngineTestSupport.portal(12L, 2));
        type.getAntiBullet().add(OcEngineTestSupport.antiBullet(3d, 15L));

        OcEngineEntityInstance first = OcEngineInstances.instantiate(engine, type);
        OcEngineEntityInstance second = OcEngineInstances.instantiate(engine, type);
        assertNotEquals(first.getId(), second.getId());
        OcEngineTestSupport.assertAmount(30L, first.getHealth());
        OcEngineTestSupport.assertAmount(5L, first.getShield());
        OcEngineCarrierInstance carrier = (OcEngineCarrierInstance) first.getCarriers().get(0);
        OcEngineTestSupport.assertAmount(0L, carrier.getUsedSpace());
        OcEnginePortalInstance portal = (OcEnginePortalInstance) first.getPortals().get(0);
        OcEngineTestSupport.assertAmount(12L, portal.getFlow());
        assertNull(portal.getDestination(), "destination must be assigned before use");
        OcEngineAntiBulletInstance battery =
                (OcEngineAntiBulletInstance) first.getAntiBullet().get(0);
        OcEngineTestSupport.assertAmount(15L, battery.getCurrentPower());
    }

    @Test
    @DisplayName("spawn 放置在区块中心并登记进区块实体列表，含 chunk 回指")
    void spawnPlacesEntityIntoChunk() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance instance = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("scout"), dimension, 10L, 12L);
        assertEquals(10.5d, instance.getLocation().getX());
        assertEquals(12.5d, instance.getLocation().getY());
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
        bag.getType().setSize(OcEngineAmounts.natural(10L));

        OcEngineTestSupport.assertAmount(7L, OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(7L)));
        OcEngineTestSupport.assertAmount(7L, bag.getUsedSpace());
        OcEngineTestSupport.assertAmount(3L,
                OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(99L)));
        OcEngineTestSupport.assertAmount(10L, bag.getUsedSpace());
        assertTrue(OcEngineInventoryAccess.hasAtLeast(bag, "ore", OcEngineAmounts.natural(10L)));
        OcEngineTestSupport.assertAmount(4L, OcEngineInventoryAccess.take(bag, "ore", OcEngineAmounts.natural(4L)));
        OcEngineTestSupport.assertAmount(6L, bag.getUsedSpace());
        assertEquals(1, bag.getItems().size(), "a partial take keeps the stack");
        OcEngineInventoryAccess.take(bag, "ore", OcEngineAmounts.natural(6L));
        assertEquals(0, bag.getItems().size(), "an emptied stack leaves the list");
        OcEngineTestSupport.assertAmount(0L, bag.getUsedSpace());
    }

    @Test
    @DisplayName("数量助手：subtractClamped 防负、min/max 与比较工具正确")
    void amountHelpersArithmetic() {
        OcEngineTestSupport.assertAmount(0L,
                OcEngineAmounts.subtractClamped(OcEngineAmounts.natural(2L), OcEngineAmounts.natural(5L)));
        OcEngineTestSupport.assertAmount(3L,
                OcEngineAmounts.subtractClamped(OcEngineAmounts.natural(8L), OcEngineAmounts.natural(5L)));
        OcEngineTestSupport.assertAmount(2L,
                OcEngineAmounts.min(OcEngineAmounts.natural(2L), OcEngineAmounts.natural(9L)));
        OcEngineTestSupport.assertAmount(9L,
                OcEngineAmounts.max(OcEngineAmounts.natural(2L), OcEngineAmounts.natural(9L)));
        assertTrue(OcEngineAmounts.atLeast(OcEngineAmounts.natural(5L), OcEngineAmounts.natural(5L)));
        assertTrue(OcEngineAmounts.lessThan(OcEngineAmounts.natural(4L), OcEngineAmounts.natural(5L)));
        OcEngineItemStack stack = OcEngineTestSupport.stack(OcEngineTestSupport.item("ore"), 3L);
        OcEngineTestSupport.assertAmount(3L, stack.getAmount().get().orElseThrow());
        // The BEYOND sentinel saturates sums at the exact standard range ceiling and stays above
        // every plain long quantity, which is the unbounded semantics the engine relies on.
        assertEquals(0, OcEngineAmounts.add(OcEngineAmounts.BEYOND, OcEngineAmounts.ONE)
                .compareTo(OcEngineAmounts.BEYOND), "sums saturate at BEYOND");
        assertTrue(OcEngineAmounts.atLeast(OcEngineAmounts.BEYOND,
                OcEngineAmounts.natural(Long.MAX_VALUE)));
    }

    @Test
    @DisplayName("物品组数量可观察：数量变化触发 subscribeOnSet，同值 set 不触发；put/take 经由该值派发")
    void stackAmountIsObservable() {
        var ore = OcEngineTestSupport.item("ore");

        // A standalone stack: direct observable writes fire only for a real change.
        OcEngineItemStack standalone = OcEngineItemStack.of(ore, OcEngineAmounts.natural(2L));
        var seen = new ArrayList<OcGggIntegerNumber>();
        try (OccSubscription subscription = standalone.getAmount().subscribeOnSet(seen::add)) {
            standalone.getAmount().set(OcEngineAmounts.natural(2L));
            assertTrue(seen.isEmpty(), "an equal set is silent");
            standalone.getAmount().set(OcEngineAmounts.natural(7L));
            assertEquals(1, seen.size());
            OcEngineTestSupport.assertAmount(7L, seen.get(0));
        }

        // The inventory access path changes the existing stack in place through the observable,
        // so quantity changes fire the stack's own subscription while the stack stays in the list.
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance holder = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("pack-mule"), dimension, 3L, 3L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) holder.getInventories().get(0);
        bag.getType().setSize(OcEngineAmounts.natural(10L));
        OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(2L));
        OcEngineItemStack stack = (OcEngineItemStack) bag.getItems().get(0);
        var changes = new ArrayList<OcGggIntegerNumber>();
        try (OccSubscription subscription = stack.getAmount().subscribeOnSet(changes::add)) {
            OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(3L));
            assertEquals(1, changes.size());
            OcEngineTestSupport.assertAmount(5L, changes.get(0));
            OcEngineInventoryAccess.take(bag, "ore", OcEngineAmounts.natural(2L));
            assertEquals(2, changes.size());
            OcEngineTestSupport.assertAmount(3L, changes.get(1));
            OcEngineTestSupport.assertAmount(3L, stack.getAmount().get().orElseThrow());
            OcEngineTestSupport.assertAmount(3L, bag.getUsedSpace());
        }
    }

    @Test
    @DisplayName("placeBuilding 即时放置：成品建筑落在锚定瓦上，足迹占位、血满、非工地体")
    void placeBuildingStandsAFinishedBodyOnItsAnchorTile() {
        OcEngine engine = OcEngineTestSupport.engine(9L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineBuilding tower = OcEngineTestSupport.building("tower", 2, 2);
        tower.setMaxHealth(OcEngineAmounts.natural(40L));

        OcEngineBuildingInstance placed = OcEngineInstances.placeBuilding(engine, tower,
                dimension, 5L, 7L);

        assertSame(tower, placed.getType());
        assertNotNull(placed.getChunk(), "the placed body answers to its anchor chunk");
        assertTrue(placed.getChunk().getX() == 0L && placed.getChunk().getY() == 0L,
                "the anchor tile (5,7) sits in chunk (0,0)");
        assertFalse(placed.isBuilding(), "instant placement lands a finished body, not a site");
        OcEngineTestSupport.assertAmount(40L, placed.getHealth(), "the body starts at full health");
        assertTrue(dimension.loadChunk(0L, 0L).getTileInstance(5, 7).getBuilding().isPresent(),
                "the anchor tile instance carries the building");
        assertTrue(OcEngineChunkAccess.buildingOn(dimension, 6, 8),
                "the whole footprint blocks movement like a finished build");
    }

    @Test
    @DisplayName("背包内容事件：栈增删/数量变化推进 contentVersion，事件前已重算 usedSpace，监听可自注销")
    void inventoryContentVersionTracksChanges() {
        OcEngine engine = OcEngineTestSupport.engine(6L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance holder = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("pack-mule"), dimension, 3L, 3L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) holder.getInventories().get(0);
        bag.getType().setSize(OcEngineAmounts.natural(10L));
        var ore = OcEngineTestSupport.item("ore");
        var ingot = OcEngineTestSupport.item("ingot");

        var versions = new ArrayList<Long>();
        var usedAtEvent = new ArrayList<OcGggIntegerNumber>();
        try (OccSubscription subscription = bag.getContentVersion().subscribeOnSet(version -> {
            versions.add(version);
            usedAtEvent.add(bag.getUsedSpace());
        })) {
            OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(2L));
            assertEquals(1, versions.size());
            assertEquals(1L, versions.get(0));
            OcEngineTestSupport.assertAmount(2L, bag.getUsedSpace());
            OcEngineTestSupport.assertAmount(2L, usedAtEvent.get(0), "usedSpace is in sync at the event");

            OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(3L));
            assertEquals(2, versions.size());
            assertEquals(2L, versions.get(1));
            OcEngineTestSupport.assertAmount(5L, bag.getUsedSpace());
            OcEngineTestSupport.assertAmount(5L, usedAtEvent.get(1));

            OcEngineItemStack oreStack = (OcEngineItemStack) bag.getItems().get(0);
            oreStack.getAmount().set(OcEngineAmounts.natural(4L));
            assertEquals(3, versions.size());
            assertEquals(3L, versions.get(2));
            OcEngineTestSupport.assertAmount(4L, bag.getUsedSpace(),
                    "usedSpace follows the stack before the event dispatches");
            OcEngineTestSupport.assertAmount(4L, usedAtEvent.get(2));

            OcEngineInventoryAccess.put(bag, ingot, OcEngineAmounts.natural(2L));
            assertEquals(4, versions.size());
            OcEngineTestSupport.assertAmount(6L, bag.getUsedSpace());
            OcEngineTestSupport.assertAmount(6L, usedAtEvent.get(3));

            OcEngineItemStack ingotStack = (OcEngineItemStack) bag.getItems().get(1);
            ingotStack.getAmount().set(OcEngineAmounts.natural(3L));
            assertEquals(5, versions.size());
            OcEngineTestSupport.assertAmount(7L, bag.getUsedSpace());
            OcEngineTestSupport.assertAmount(7L, usedAtEvent.get(4));

            bag.getItems().remove(ingotStack);
            assertEquals(6, versions.size());
            OcEngineTestSupport.assertAmount(4L, bag.getUsedSpace());
            OcEngineTestSupport.assertAmount(4L, usedAtEvent.get(5));

            ingotStack.getAmount().set(OcEngineAmounts.natural(5L));
            assertEquals(6, versions.size(), "a detached stack no longer changes the inventory");

            OcEngineInventoryAccess.take(bag, "ore", OcEngineAmounts.natural(4L));
            assertEquals(7, versions.size(), "emptying a stack is one inventory content change");
            OcEngineTestSupport.assertAmount(0L, bag.getUsedSpace());
            OcEngineTestSupport.assertAmount(0L, usedAtEvent.get(6));
            assertTrue(bag.getItems().isEmpty());
        }

        // A content listener can remove itself from inside its own callback.
        var calls = new int[1];
        OccSubscription[] handle = new OccSubscription[1];
        handle[0] = bag.subscribeOnContentChange(() -> {
            calls[0]++;
            handle[0].close();
        });
        OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(1L));
        OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(1L));
        assertEquals(1, calls[0], "the listener closed itself during its first callback");
    }

    @Test
    @DisplayName("建筑阵营：类型默认 neutral，instantiate/placeBuilding 把类型 team 复制到实例")
    void buildingInstancesInheritTheTypeTeam() {
        OcEngine engine = OcEngineTestSupport.engine(10L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineBuilding tower = OcEngineTestSupport.building("faction-tower", 1, 1);
        assertSame(OcEngineTeams.NEUTRAL, tower.getTeam(),
                "an unconfigured building type stays neutral");

        tower.setTeam(OcEngineTeams.ENEMY);
        OcEngineBuildingInstance instantiated = OcEngineInstances.instantiate(engine, tower);
        assertSame(OcEngineTeams.ENEMY, instantiated.getTeam(),
                "instantiate copies the type camp to the live building");
        OcEngineBuildingInstance placed = OcEngineInstances.placeBuilding(engine, tower,
                dimension, 4L, 4L);
        assertSame(OcEngineTeams.ENEMY, placed.getTeam(),
                "instant placement takes the same type to instance copy");
    }
}
