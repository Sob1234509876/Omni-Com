package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.engine.gt.OcEngineAction;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineTileTag;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineLoadOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineActionOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineTrainOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineUnloadOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The order progress system's completion effects, one order family at a time: attack move pauses
// for engagements and resumes on death, training spawns next to the factory with an optional
// rally move, goods pickup and delivery follow the bus pack priority (output/input bus first,
// plain packs next, list order inside a class), actions run on completion, and a freshly
// promoted build order on ground the recipe output forbids is dropped before its inputs are
// paid. One behaviour group per @Test.
class OcEngineOrderSystemTest {

    // Stamps the tiles up to the given coordinate walkable, so walks stay on open ground.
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

    @Test
    @DisplayName("AttackMove：射程内敌人暂停路径推进（战斗接管），敌人死亡后恢复并最终到达")
    void attackMovePausesForEngagementsAndResumesOnDeath() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 20L, 10L);
        // Camps under the "our side judges" rule: the enemy team shooter acquires the ally camp
        // walker, and would ignore a same-camp or neutral bystander outright.
        OcEngineEntity attackerType = OcEngineTestSupport.entity("attacker");
        attackerType.setTeam(OcEngineTeams.ENEMY);
        attackerType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5));
        OcEngineEntityInstance attacker = OcEngineInstances.spawn(engine, attackerType, dimension,
                10L, 10L);
        OcEngineEntity enemyType = OcEngineTestSupport.entity("enemy");
        enemyType.setTeam(OcEngineTeams.ALLY);
        OcEngineEntityInstance enemy = OcEngineInstances.spawn(engine, enemyType, dimension,
                11L, 10L);
        OcEngineAttackMoveOrder order = new OcEngineAttackMoveOrder("test",
                new OcEngineLocation(dimension, 20L, 10L));
        attacker.getOrderQueue().offer(order);

        // The engagement (enemy inside weapon range) freezes the path advance...
        for (int i = 0; i < 4; i++) {
            engine.tick();
        }
        assertEquals(10.5d, attacker.getLocation().getX(),
                "combat owns the tick: no path progress while the enemy stands in range");
        assertEquals(10.5d, attacker.getLocation().getY());

        // ...until the turrets kill the enemy; then the walk resumes and reaches the destination.
        for (int i = 0; i < 40 && attacker.getOrderQueue().getCurrent().get().isPresent(); i++) {
            engine.tick();
        }
        assertNull(enemy.getChunk(), "the engagement resolved lethally");
        assertEquals(20.5d, attacker.getLocation().getX(),
                "the walk resumed and finished the march");
        assertTrue(attacker.getOrderQueue().getCurrent().get().isEmpty(),
                "arrival completed the attack move order");
    }

    @Test
    @DisplayName("TrainOrder：完成后工厂旁出现新实体，rally 非空时新实体队列里有 MoveOrder")
    void trainOrderSpawnsANewUnitNextToTheFactory() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntity factoryType = OcEngineTestSupport.entity("barracks");
        factoryType.getFactories().add(OcEngineTestSupport.factory(1L, 1L));
        OcEngineEntityInstance factory = OcEngineInstances.spawn(engine, factoryType, dimension,
                5L, 5L);
        OcEngineEntity unitType = OcEngineTestSupport.entity("trained");
        OcEngineLocation rally = new OcEngineLocation(dimension, 8L, 8L);
        // Train orders ride the factory component queue (production/train mix), not the entity's.
        OcEngineApiOrderQueue<OcEngineApiOrder> factoryQueue =
                factory.getFactories().get(0).getOrderQueue();
        OcEngineEntityRecipe recipe = OcEngineTestSupport.entityRecipe("recruit",
                List.of(), unitType);
        factoryQueue.offer(new OcEngineTrainOrder("test", OcEngineAmounts.natural(2L), 0L, recipe, rally));

        for (int i = 0; i < 2; i++) {
            engine.tick();
        }
        assertTrue(factoryQueue.getCurrent().get().isEmpty(), "the order is done");
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        OcEngineEntityInstance trained = null;
        for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (entity.getType() == unitType) {
                trained = entity;
            }
        }
        assertNotNull(trained, "the trained unit spawned into the factory's chunk");
        assertTrue(Math.abs(trained.getLocation().getX() - 5.5d) <= 1.5d
                        && Math.abs(trained.getLocation().getY() - 5.5d) <= 1.5d,
                "the unit spawned next to the factory anchor, at " + trained.getLocation().getX()
                        + "," + trained.getLocation().getY());

        // One more tick: the rally move order becomes current and is lazily planned.
        engine.tick();
        OcEngineApiMoveOrder rallyMove = trained.getOrderQueue().getCurrent().get().orElse(null)
                instanceof OcEngineApiMoveOrder move ? move : null;
        assertNotNull(rallyMove, "the newborn unit received a rally move order");
        assertSame(rally, rallyMove.getDestination());
        assertEquals("test", rallyMove.getIssuer(), "the rally move traces back to the trainer");
    }

    @Test
    @DisplayName("TrainOrder 配方扣料：输入不足训练等待不出兵，足额后一次性扣料并出兵")
    void trainOrderPaysTheRecipeInputsBeforeSpawning() {
        OcEngine engine = OcEngineTestSupport.engine(7L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var ore = OcEngineTestSupport.item("ore");
        OcEngineEntity factoryType = OcEngineTestSupport.entity("barracks");
        factoryType.getFactories().add(OcEngineTestSupport.factory(1L, 1L));
        OcEngineEntityInstance factory = OcEngineInstances.spawn(engine, factoryType, dimension,
                5L, 5L);
        OcEngineInventoryInstance input = (OcEngineInventoryInstance) factory.getInventories().get(0);
        OcEngineEntity unitType = OcEngineTestSupport.entity("trained");
        OcEngineEntityRecipe recipe = OcEngineTestSupport.entityRecipe("recruit",
                List.of(OcEngineTestSupport.stack(ore, 2L)), unitType);
        OcEngineApiOrderQueue<OcEngineApiOrder> factoryQueue =
                factory.getFactories().get(0).getOrderQueue();
        factoryQueue.offer(new OcEngineTrainOrder("test", recipe, null));

        // One ore short: the training waits, nothing is consumed and no unit spawns.
        OcEngineInventoryAccess.put(input, ore, OcEngineAmounts.natural(1L));
        engine.tick();
        assertTrue(factoryQueue.getCurrent().get().isPresent(), "the order still runs");
        OcEngineTestSupport.assertAmount(0L, factoryQueue.getProgress().get().orElseThrow(),
                "no work while the inputs are missing");
        OcEngineTestSupport.assertAmount(1L, OcEngineInventoryAccess.amountOf(input, "ore"),
                "nothing was consumed");
        assertEquals(0, countUnits(engine, unitType), "no unit while the inputs are missing");

        // Topped up: the inputs go once, the unit spawns next to the factory.
        OcEngineInventoryAccess.put(input, ore, OcEngineAmounts.natural(1L));
        engine.tick();
        assertTrue(factoryQueue.getCurrent().get().isEmpty(), "the order is done");
        OcEngineTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(input, "ore"),
                "the recipe inputs were consumed exactly once");
        assertEquals(1, countUnits(engine, unitType), "the trained unit spawned");
    }

    // How many live entities of the given type exist over all loaded chunks.
    private static int countUnits(OcEngine engine, OcEngineEntity type) {
        int total = 0;
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (raw instanceof OcEngineChunk chunk) {
                    for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                        if (entity.getType() == type) {
                            total++;
                        }
                    }
                }
            }
        }
        return total;
    }

    @Test
    @DisplayName("LoadOrder 背包优先级：output bus 先于普通背包（列表序让位），入载体首个非满包")
    void loadOrderPrefersTheOutputBusPack() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var ore = OcEngineTestSupport.item("ore");
        // The plain pack sits FIRST in the list; the output bus pack must still win the pick.
        OcEngineEntity storeType = OcEngineTestSupport.entity("store");
        storeType.getInventories().clear();
        storeType.getInventories().add(OcEngineTestSupport.inventory("plain", false, false, 100L));
        storeType.getInventories().add(OcEngineTestSupport.inventory("outbox", false, true, 100L));
        OcEngineEntityInstance store = OcEngineInstances.spawn(engine, storeType, dimension, 6L, 4L);
        OcEngineInventoryInstance plain = (OcEngineInventoryInstance) store.getInventories().get(0);
        OcEngineInventoryInstance outbox = (OcEngineInventoryInstance) store.getInventories().get(1);
        OcEngineInventoryAccess.put(plain, ore, OcEngineAmounts.natural(5L));
        OcEngineInventoryAccess.put(outbox, ore, OcEngineAmounts.natural(7L));

        OcEngineEntity carrierType = OcEngineTestSupport.entity("porter");
        carrierType.getInventories().clear();
        carrierType.getInventories().add(OcEngineTestSupport.inventory("bag", false, false, 100L));
        OcEngineEntityInstance carrier = OcEngineInstances.spawn(engine, carrierType, dimension,
                4L, 4L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) carrier.getInventories().get(0);
        carrier.getOrderQueue().offer(new OcEngineLoadOrder("test",
                new OcEngineLocation(dimension, 6L, 4L), outbox, bag));

        engine.tick();
        assertTrue(carrier.getOrderQueue().getCurrent().get().isEmpty(), "pickup done in one tick");
        OcEngineTestSupport.assertAmount(7L, OcEngineInventoryAccess.amountOf(bag, "ore"),
                "the goods left the output bus pack, not the plain one ahead of it in list order");
        OcEngineTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(outbox, "ore"));
        OcEngineTestSupport.assertAmount(5L, OcEngineInventoryAccess.amountOf(plain, "ore"),
                "the plain pack was untouched");
    }

    @Test
    @DisplayName("LoadOrder 同优先级按背包列表序：两个 output bus 取列表靠前的")
    void loadOrderBreaksTiesByListOrder() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var ore = OcEngineTestSupport.item("ore");
        OcEngineEntity storeType = OcEngineTestSupport.entity("store");
        storeType.getInventories().clear();
        storeType.getInventories().add(OcEngineTestSupport.inventory("busA", false, true, 100L));
        storeType.getInventories().add(OcEngineTestSupport.inventory("busB", false, true, 100L));
        OcEngineEntityInstance store = OcEngineInstances.spawn(engine, storeType, dimension, 6L, 4L);
        OcEngineInventoryInstance busA = (OcEngineInventoryInstance) store.getInventories().get(0);
        OcEngineInventoryInstance busB = (OcEngineInventoryInstance) store.getInventories().get(1);
        OcEngineInventoryAccess.put(busA, ore, OcEngineAmounts.natural(3L));
        OcEngineInventoryAccess.put(busB, ore, OcEngineAmounts.natural(4L));

        OcEngineEntity carrierType = OcEngineTestSupport.entity("porter");
        carrierType.getInventories().clear();
        carrierType.getInventories().add(OcEngineTestSupport.inventory("bag", false, false, 100L));
        OcEngineEntityInstance carrier = OcEngineInstances.spawn(engine, carrierType, dimension,
                4L, 4L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) carrier.getInventories().get(0);
        carrier.getOrderQueue().offer(new OcEngineLoadOrder("test",
                new OcEngineLocation(dimension, 6L, 4L), busA, bag));

        engine.tick();
        OcEngineTestSupport.assertAmount(3L, OcEngineInventoryAccess.amountOf(bag, "ore"),
                "same priority: the first bus pack in list order was picked");
        OcEngineTestSupport.assertAmount(4L, OcEngineInventoryAccess.amountOf(busB, "ore"));
    }

    @Test
    @DisplayName("UnloadOrder 背包优先级：载体首个非空包出货，入目标 input bus 先于普通背包")
    void unloadOrderPrefersTheInputBusPack() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var ore = OcEngineTestSupport.item("ore");
        OcEngineEntity carrierType = OcEngineTestSupport.entity("porter");
        carrierType.getInventories().clear();
        carrierType.getInventories().add(OcEngineTestSupport.inventory("bag", false, false, 100L));
        OcEngineEntityInstance carrier = OcEngineInstances.spawn(engine, carrierType, dimension,
                4L, 4L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) carrier.getInventories().get(0);
        OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(5L));

        // The plain pack sits FIRST in the host's list; the input bus pack must still win.
        OcEngineEntity storeType = OcEngineTestSupport.entity("store");
        storeType.getInventories().clear();
        storeType.getInventories().add(OcEngineTestSupport.inventory("plain", false, false, 100L));
        storeType.getInventories().add(OcEngineTestSupport.inventory("inbox", true, false, 100L));
        OcEngineEntityInstance store = OcEngineInstances.spawn(engine, storeType, dimension, 6L, 4L);
        OcEngineInventoryInstance plain = (OcEngineInventoryInstance) store.getInventories().get(0);
        OcEngineInventoryInstance inbox = (OcEngineInventoryInstance) store.getInventories().get(1);

        carrier.getOrderQueue().offer(new OcEngineUnloadOrder("test",
                new OcEngineLocation(dimension, 6L, 4L), bag, inbox));

        engine.tick();
        assertTrue(carrier.getOrderQueue().getCurrent().get().isEmpty(), "delivery done in one tick");
        OcEngineTestSupport.assertAmount(5L, OcEngineInventoryAccess.amountOf(inbox, "ore"),
                "the goods landed in the input bus pack, not the plain one ahead of it");
        OcEngineTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(plain, "ore"));
        OcEngineTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(bag, "ore"),
                "the carrier's non-empty pack was drained");
    }

    @Test
    @DisplayName("ActionOrder：完成后 run 被调用")
    void actionOrderRunsItsActionOnCompletion() {
        OcEngine engine = OcEngineTestSupport.engine(6L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance worker = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("worker"), dimension, 4L, 4L);
        AtomicBoolean ran = new AtomicBoolean(false);
        OcEngineAction action = new OcEngineAction("skill", "test skill", 0L, () -> ran.set(true));
        worker.getOrderQueue().offer(new OcEngineActionOrder("test", OcEngineAmounts.natural(2L), 0L, action));

        engine.tick();
        assertFalse(ran.get(), "one tick of two: not yet");
        engine.tick();
        assertTrue(ran.get(), "the action ran on completion");
        assertTrue(worker.getOrderQueue().getCurrent().get().isEmpty());
    }

    // The ground for the build gate tests: a buildable tagged plot stamped onto one cell of the
    // tagless grass baseline, and the hut recipe that only accepts that tag (two ore per build).
    private static OcEngineBuildRecipe hutSetup(OcEngineDimension dimension, long plotX,
            long plotY) {
        OcEngineTileTag buildable = new OcEngineTileTag("buildable", "test tag", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        OcEngineTile plot = new OcEngineTile("plot", "test plot", 0L, "#7cb342");
        plot.getTags().add(buildable);
        dimension.loadChunk(0L, 0L).setTile((int) plotX, (int) plotY, plot);

        var ore = OcEngineTestSupport.item("ore");
        OcEngineBuilding hut = OcEngineTestSupport.building("hut", 1, 1);
        hut.getTilesCanBeOn().add(buildable);
        return OcEngineTestSupport.buildRecipe("raise-hut",
                List.of(OcEngineTestSupport.stack(ore, 2L)), hut);
    }

    // Offers the hut recipe at the given anchor tile on a fresh builder's component queue with
    // the recipe inputs in its bag; returns the builder instance.
    private static OcEngineEntityInstance offerHut(OcEngine engine, OcEngineBuildRecipe recipe,
            long tileX, long tileY) {
        OcEngineEntityInstance builder = OcEngineTestSupport.builder(engine, 10L, 4L, 4L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) builder.getInventories().get(0);
        OcEngineInventoryAccess.put(bag, (OcEngineItem) recipe.getInput().get(0).getType(),
                OcEngineAmounts.natural(2L));
        OcEngineInstances.offerBuild(engine,
                (OcEngineBuilderInstance) builder.getBuilders().get(0), recipe, tileX, tileY);
        return builder;
    }

    @Test
    @DisplayName("BuildOrder tilesCanBeOn：锚点 tile 缺要求的 tag，订单晋升首 tick 被丢弃且原料未扣")
    void buildOrderOnAForbiddenTileIsDroppedBeforeAnyInputIsPaid() {
        OcEngine engine = OcEngineTestSupport.engine(8L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 20L, 10L);
        OcEngineBuildRecipe recipe = hutSetup(dimension, 6L, 6L);
        OcEngineEntityInstance builder = offerHut(engine, recipe, 4L, 4L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) builder.getInventories().get(0);
        OcEngineApiOrderQueue<OcEngineApiOrder> queue =
                builder.getBuilders().get(0).getOrderQueue();

        engine.tick();
        assertTrue(queue.getCurrent().get().isEmpty(), "the mismatched order was dropped");
        OcEngineTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(bag, "ore"),
                "the drop happened before any input was consumed");
        assertTrue(OcEngineChunkAccess.buildingsIn(dimension.loadChunk(0L, 0L)).isEmpty(),
                "nothing was placed on the forbidden ground");
    }

    @Test
    @DisplayName("BuildOrder tilesCanBeOn：锚点 tile 带要求的 tag，正常建成并扣一次原料")
    void buildOrderOnAMatchingTileBuildsThrough() {
        OcEngine engine = OcEngineTestSupport.engine(9L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 20L, 10L);
        OcEngineBuildRecipe recipe = hutSetup(dimension, 6L, 6L);
        OcEngineEntityInstance builder = offerHut(engine, recipe, 6L, 6L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) builder.getInventories().get(0);
        OcEngineApiOrderQueue<OcEngineApiOrder> queue =
                builder.getBuilders().get(0).getOrderQueue();

        engine.tick();
        List<OcEngineBuildingInstance> buildings =
                OcEngineChunkAccess.buildingsIn(dimension.loadChunk(0L, 0L));
        assertEquals(1, buildings.size(), "the hut was built on the tagged ground");
        assertEquals(6L, buildings.get(0).getLocation().getX());
        assertEquals(6L, buildings.get(0).getLocation().getY());
        OcEngineTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(bag, "ore"),
                "the recipe inputs were paid exactly once");
        assertTrue(queue.getCurrent().get().isEmpty(), "the build order completed");
    }

    @Test
    @DisplayName("BuildOrder 足迹门禁：2x2 建筑跨在合规与违例 tile 边界被丢弃（原料未扣），全足迹合规才建成")
    void theBuildGateChecksTheWholeFootprint() {
        OcEngine engine = OcEngineTestSupport.engine(11L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 20L, 10L);
        // A two by two hall that only accepts the buildable plot: the straddling order sits on
        // one plot tile and three tagless baseline tiles, the compliant order stands on four.
        OcEngineTileTag buildable = new OcEngineTileTag("buildable", "test tag", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        OcEngineTile plot = new OcEngineTile("plot", "test plot", 0L, "#7cb342");
        plot.getTags().add(buildable);
        dimension.loadChunk(0L, 0L).setTile(6, 6, plot);
        for (long y = 10L; y <= 11L; y++) {
            for (long x = 10L; x <= 11L; x++) {
                dimension.loadChunk(0L, 0L).setTile((int) x, (int) y, plot);
            }
        }
        var ore = OcEngineTestSupport.item("ore");
        OcEngineBuilding hall = OcEngineTestSupport.building("hall", 2, 2);
        hall.getTilesCanBeOn().add(buildable);
        OcEngineBuildRecipe recipe = OcEngineTestSupport.buildRecipe("raise-hall",
                List.of(OcEngineTestSupport.stack(ore, 2L)), hall);

        // The straddling anchor passes, but the footprint reaches onto forbidden ground: the
        // order is dropped on its promotion tick and nothing is paid.
        OcEngineEntityInstance straddler = offerHut(engine, recipe, 6L, 6L);
        OcEngineInventoryInstance straddlerBag =
                (OcEngineInventoryInstance) straddler.getInventories().get(0);
        OcEngineApiOrderQueue<OcEngineApiOrder> straddlerQueue =
                straddler.getBuilders().get(0).getOrderQueue();
        engine.tick();
        assertTrue(straddlerQueue.getCurrent().get().isEmpty(),
                "the footprint straddling compliant and forbidden tiles was dropped");
        OcEngineTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(straddlerBag, "ore"),
                "the drop happened before any input was consumed");
        assertTrue(OcEngineChunkAccess.buildingsIn(dimension.loadChunk(0L, 0L)).isEmpty(),
                "nothing was placed on the half forbidden ground");

        // The same hall fully on plot tiles builds through and pays its inputs once.
        OcEngineEntityInstance builder = offerHut(engine, recipe, 10L, 10L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) builder.getInventories().get(0);
        OcEngineApiOrderQueue<OcEngineApiOrder> queue =
                builder.getBuilders().get(0).getOrderQueue();
        engine.tick();
        List<OcEngineBuildingInstance> buildings =
                OcEngineChunkAccess.buildingsIn(dimension.loadChunk(0L, 0L));
        assertEquals(1, buildings.size(), "the fully compliant footprint was built");
        assertEquals(10L, buildings.get(0).getLocation().getX());
        assertEquals(10L, buildings.get(0).getLocation().getY());
        OcEngineTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(bag, "ore"),
                "the recipe inputs were paid exactly once");
        assertTrue(queue.getCurrent().get().isEmpty(), "the build order completed");
    }

    @Test
    @DisplayName("BuildOrder tilesCanBeOn：违例订单丢弃后，队列里的下一个订单同一 tick 照常晋升并建成")
    void theNextQueuedOrderTakesOverAfterADroppedBuild() {
        OcEngine engine = OcEngineTestSupport.engine(10L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 20L, 10L);
        OcEngineBuildRecipe recipe = hutSetup(dimension, 6L, 6L);
        OcEngineEntityInstance builder = OcEngineTestSupport.builder(engine, 10L, 4L, 4L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) builder.getInventories().get(0);
        OcEngineInventoryAccess.put(bag, (OcEngineItem) recipe.getInput().get(0).getType(),
                OcEngineAmounts.natural(4L));
        OcEngineBuilderInstance builderComponent =
                (OcEngineBuilderInstance) builder.getBuilders().get(0);
        OcEngineInstances.offerBuild(engine, builderComponent, recipe, 4L, 4L);
        OcEngineInstances.offerBuild(engine, builderComponent, recipe, 6L, 6L);

        engine.tick();
        List<OcEngineBuildingInstance> buildings =
                OcEngineChunkAccess.buildingsIn(dimension.loadChunk(0L, 0L));
        assertEquals(1, buildings.size(), "only the order on the tagged ground was built");
        assertEquals(6L, buildings.get(0).getLocation().getX());
        assertEquals(6L, buildings.get(0).getLocation().getY());
        OcEngineTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(bag, "ore"),
                "the promoted order paid its own inputs, the dropped one never did");
        assertTrue(builderComponent.getOrderQueue().getCurrent().get().isEmpty(),
                "the takeover order completed the same tick");
    }
}
