package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineProductionOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineOrderProgressSystem;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The feedback batch against the real content plugin: the build path for the warehouse, the
// smelter and the hell gate (#5, #7), the 1/3 speed pass (#8), the unit-building collision and
// the footprint occupancy (#9), and the construction-site rules. One fresh engine with the
// plugin content per test, through OcTestSupport.
class OcTestContentFeedbackTest {

    private static final long CHUNK = OcEngineChunk.DEFAULT_WIDTH;

    // The builder with a stocked bag: the player body (its construction arm is speed 5, so a
    // build takes the default ten work units in two ticks). The stock covers every recipe.
    private OcEngineEntityInstance stockedPlayer(OcEngine engine, OcEngineDimension dimension,
            long tileX, long tileY) {
        var player = OcEngineInstances.spawn(engine,
                (OcEngineEntity) OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY),
                dimension, tileX, tileY);
        var bag = (OcEngineInventoryInstance) player.getInventories().get(0);
        OcEngineInventoryAccess.put(bag,
                (OcEngineItem) OcTestSupport.item(engine, OcEngine.IRON_ORE_ITEM_KEY),
                OcGggBigIntegerNumber.of(BigInteger.valueOf(500L)));
        OcEngineInventoryAccess.put(bag,
                (OcEngineItem) OcTestSupport.item(engine, OcEngine.IRON_INGOT_ITEM_KEY),
                OcGggBigIntegerNumber.of(BigInteger.valueOf(1_000L)));
        return player;
    }

    private OcEngineBuildOrder offerBuild(OcEngineEntityInstance player, OcEngineBuildRecipe recipe,
            long tileX, long tileY) {
        var dimension = (OcEngineDimension) player.getLocation().getDimension();
        var bag = (OcEngineInventoryInstance) player.getInventories().get(0);
        var order = new OcEngineBuildOrder("feedback", recipe,
                new OcEngineLocation(dimension, tileX, tileY), bag, bag);
        player.getBuilders().get(0).getOrderQueue().offer(order);
        return order;
    }

    // The building standing with its anchor on the tile, or null.
    private OcEngineBuildingInstance buildingAt(OcEngineDimension dimension, long tileX, long tileY) {
        var chunk = dimension.loadChunk(Math.floorDiv(tileX, CHUNK), Math.floorDiv(tileY, CHUNK));
        for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
            if (building.getLocation().getX() == tileX && building.getLocation().getY() == tileY) {
                return building;
            }
        }
        return null;
    }

    private long oreIn(OcEngineEntityInstance player) {
        return OcEngineInventoryAccess.amountOf(player.getInventories().get(0),
                OcEngine.IRON_ORE_ITEM_KEY).asBigIntegerNumber().get().getBigInteger().longValue();
    }

    private long ingotIn(OcEngineEntityInstance player) {
        return OcEngineInventoryAccess.amountOf(player.getInventories().get(0),
                OcEngine.IRON_INGOT_ITEM_KEY).asBigIntegerNumber().get().getBigInteger().longValue();
    }

    @Test
    @DisplayName("#5 仓库与熔炉：材料足够即开工——工地落在订单落点（哪怕在别的区块）、满血满盾、完工转正")
    void warehouseAndSmelterBuildStartAndComplete() {
        OcEngine engine = OcTestSupport.engine(101L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcTestSupport.stampGrass(engine, 4 * CHUNK, 4 * CHUNK);
        // The builder stands in chunk (2, 2); both sites lie in chunk (0, 0): the old code
        // placed the site through the BUILDER's chunk and wrapped the anchor into its grid.
        var player = stockedPlayer(engine, dimension, 2 * CHUNK + 3, 2 * CHUNK + 3);
        var warehouseRecipe = (OcEngineBuildRecipe) OcTestSupport.buildRecipe(engine,
                OcTestContentFactory.BUILD_WAREHOUSE_RECIPE_KEY);
        var smelterRecipe = (OcEngineBuildRecipe) OcTestSupport.buildRecipe(engine,
                OcTestContentFactory.BUILD_SMELTER_RECIPE_KEY);

        offerBuild(player, smelterRecipe, 20L, 20L);
        offerBuild(player, warehouseRecipe, 30L, 30L);
        engine.tick();

        var smelterSite = buildingAt(dimension, 20L, 20L);
        assertNotNull(smelterSite, "the smelter site stands on the ORDER's anchor after one tick");
        assertTrue(smelterSite.isBuilding());
        assertEquals(OcTestContentFactory.SMELTER_BUILDING_KEY, smelterSite.getType().getNameKey());
        // 满血满盾生成
        assertEquals(0, smelterSite.getHealth().compareTo(smelterSite.getType().getMaxHealth()));
        assertEquals(0, smelterSite.getShield().compareTo(smelterSite.getType().getMaxShield()));
        assertTrue(buildingAt(dimension, 2 * CHUNK + 20, 2 * CHUNK + 20) == null,
                "nothing is placed in the builder's own chunk");
        // Exactly the smelter's price was paid so far (10 ore).
        assertEquals(490L, oreIn(player));

        // The site occupies its whole 2x2 footprint while under construction.
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                assertFalse(engine.passability(dimension).passable(20 + dx, 20 + dy));
            }
        }

        engine.tick();
        assertFalse(smelterSite.isBuilding(), "the smelter is promoted on completion");
        engine.tick();
        var warehouseSite = buildingAt(dimension, 30L, 30L);
        assertNotNull(warehouseSite, "the next order starts right after");
        assertTrue(warehouseSite.isBuilding());
        assertEquals(488L, oreIn(player), "the warehouse's price (2 ore) is paid at its start");
        engine.tick();
        assertFalse(warehouseSite.isBuilding());

        assertTrue(player.getBuilders().get(0).getOrderQueue().getCurrent().get().isEmpty());
        assertEquals(2, OcEngineChunkAccess.buildingsIn(dimension.loadChunk(0, 0)).size());
        assertEquals(0, OcEngineChunkAccess.buildingsIn(
                dimension.loadChunk(2, 2)).size(), "the builder's chunk stays clean");
    }

    @Test
    @DisplayName("#5 占位防堆叠：压在工地/建筑足迹上的第二个订单在扣料前被丢弃（含非锚点格）")
    void overlappingBuildOrdersDropBeforePaying() {
        OcEngine engine = OcTestSupport.engine(102L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcTestSupport.stampGrass(engine, CHUNK, CHUNK);
        var player = stockedPlayer(engine, dimension, 3, 3);
        var smelterRecipe = (OcEngineBuildRecipe) OcTestSupport.buildRecipe(engine,
                OcTestContentFactory.BUILD_SMELTER_RECIPE_KEY);
        var mineRecipe = (OcEngineBuildRecipe) OcTestSupport.buildRecipe(engine,
                OcTestContentFactory.BUILD_IRON_MINE_RECIPE_KEY);

        // The smelter site at (10,10) covers (10..11, 10..11).
        offerBuild(player, smelterRecipe, 10L, 10L);
        // The 1x1 mine aimed at the smelter's off-anchor cell, then one on free ground.
        var blocked = offerBuild(player, mineRecipe, 11L, 11L);
        var free = offerBuild(player, mineRecipe, 12L, 10L);
        // Two ticks finish the smelter (speed 5, ten work units); the third promotes the
        // blocked order, drops it, and promotes the free one in the same tick.
        engine.tick();
        var site = buildingAt(dimension, 10L, 10L);
        assertNotNull(site);
        assertTrue(site.isBuilding(), "the site body stands while under construction");
        engine.tick();
        engine.tick();
        assertFalse(site.isBuilding(), "the smelter was promoted on completion");
        assertFalse(blocked.isStarted(), "the overlapping order was dropped unpaid");
        assertEquals(498L, ingotIn(player), "only the free mine's price (2 ingots) was paid");
        assertNotNull(buildingAt(dimension, 12L, 10L), "the free order started the same tick");
        assertNull(buildingAt(dimension, 11L, 11L), "nothing stands on the refused cell");

        // The command-time verdict names the refusal for the same site.
        String reason = OcEngineOrderProgressSystem.siteBlockReason(engine, mineRecipe,
                new OcEngineLocation(dimension, 11L, 10L));
        assertNotNull(reason);
        assertTrue(reason.contains("overlaps a standing building"));
        assertNull(OcEngineOrderProgressSystem.siteBlockReason(engine, mineRecipe,
                new OcEngineLocation(dimension, 13L, 13L)));
    }

    @Test
    @DisplayName("#5 地面预检：非可建造地面的订单在扣料前被丢弃，判定文案指向具体格子")
    void buildOnForbiddenGroundDropsBeforePaying() {
        OcEngine engine = OcTestSupport.engine(103L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        var generator = dimension.getGenerator();
        var sand = generator.getSand();
        var chunk = dimension.loadChunk(0, 0);
        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
                chunk.setTile(x, y, sand);
            }
        }
        var player = stockedPlayer(engine, dimension, 2, 2);
        var warehouseRecipe = (OcEngineBuildRecipe) OcTestSupport.buildRecipe(engine,
                OcTestContentFactory.BUILD_WAREHOUSE_RECIPE_KEY);

        String reason = OcEngineOrderProgressSystem.siteBlockReason(engine, warehouseRecipe,
                new OcEngineLocation(dimension, 1L, 1L));
        assertNotNull(reason, "sand carries no buildable tag");
        assertTrue(reason.contains("the ground at tile"));
        assertTrue(reason.contains(OcTestContentFactory.WAREHOUSE_BUILDING_KEY));

        offerBuild(player, warehouseRecipe, 1L, 1L);
        engine.tick();
        assertEquals(500L, oreIn(player), "a refused site never pays");
        assertTrue(OcEngineChunkAccess.buildingsIn(chunk).isEmpty());
    }

    @Test
    @DisplayName("#7 地狱门配方：20 铁锭 + 20 铁矿；材料不足不开工，足够则完工放门并拆工地")
    void gateRecipeCostsTwentyIngotsAndTwentyOre() {
        OcEngine engine = OcTestSupport.engine(104L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcTestSupport.stampGrass(engine, CHUNK, CHUNK);
        var recipe = (OcEngineBuildRecipe) OcTestSupport.buildRecipe(engine,
                OcTestContentFactory.BUILD_GATE_RECIPE_KEY);
        var costs = recipe.getInput();
        assertEquals(2, costs.size());
        assertEquals(OcEngine.IRON_INGOT_ITEM_KEY, costs.get(0).getType().getNameKey());
        assertEquals(0, OcEngineAmounts.natural(costs.get(0).getAmount().get().orElseThrow())
                .compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(20L))));
        assertEquals(OcEngine.IRON_ORE_ITEM_KEY, costs.get(1).getType().getNameKey());
        assertEquals(0, OcEngineAmounts.natural(costs.get(1).getAmount().get().orElseThrow())
                .compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(20L))));
        // The site reserves the gate's own footprint.
        var output = recipe.getOutput();
        assertEquals(2, output.getWidth());
        assertEquals(2, output.getHeight());

        // Short of ore: the order waits unpaid, no site, no gate.
        var poor = stockedPlayer(engine, dimension, 3, 3);
        OcEngineInventoryAccess.take((OcEngineInventoryInstance) poor.getInventories().get(0),
                OcEngine.IRON_ORE_ITEM_KEY,
                OcGggBigIntegerNumber.of(BigInteger.valueOf(485L)));
        var order = offerBuild(poor, recipe, 10L, 10L);
        for (var i = 0; i < 6; i++) {
            engine.tick();
        }
        assertFalse(order.isStarted(), "15 ore cannot pay 20");
        assertNull(buildingAt(dimension, 10L, 10L));
        assertTrue(dimension.getPortals().isEmpty());
        assertEquals(15L, oreIn(poor));

        // Stocked: the gate replaces the site on completion.
        OcEngineInventoryAccess.put(poor.getInventories().get(0),
                (OcEngineItem) OcTestSupport.item(engine, OcEngine.IRON_ORE_ITEM_KEY),
                OcGggBigIntegerNumber.of(BigInteger.valueOf(5L)));
        engine.tick();
        var site = buildingAt(dimension, 10L, 10L);
        assertNotNull(site, "the site stands once the materials cover the price");
        assertTrue(site.isBuilding());
        assertEquals(0L, oreIn(poor));
        assertEquals(480L, ingotIn(poor));
        engine.tick();
        assertNull(buildingAt(dimension, 10L, 10L), "completion lifted the site body");
        assertEquals(1, dimension.getPortals().size(), "one gate stands");
        assertEquals(10L, dimension.getPortals().get(0).getLocation().getX());
        assertEquals(10L, dimension.getPortals().get(0).getLocation().getY());
        assertTrue(engine.passability(dimension).passable(10, 10), "the tiles are free again");
    }

    @Test
    @DisplayName("#8 降速 1/3：全体单位 maxSpeed/转向、炮塔转向均为原值 1/3；加减速不小于 maxSpeed")
    void everyUnitAndTurretRunsAtOneThird() {
        OcEngine engine = OcTestSupport.engine(105L);
        // registry key -> the pre-slowdown maxSpeed.
        var before = new java.util.LinkedHashMap<String, Double>();
        before.put(OcTestContentFactory.PLAYER_ENTITY_KEY, 1d);
        before.put(OcTestContentFactory.BASE_TRUCK_ENTITY_KEY, 2d / 3d);
        before.put(OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY, 1d / 3d);
        before.put(OcTestContentFactory.SOLDIER_ENTITY_KEY, 1d);
        before.put(OcTestContentFactory.TANK_ENTITY_KEY, 1d / 3d);
        before.put(OcTestContentFactory.ZOMBIE_ENTITY_KEY, 1d / 3d);
        before.put(OcTestContentFactory.DEMON_ENTITY_KEY, 2d / 3d);
        before.put(OcTestContentFactory.HELLHOUND_ENTITY_KEY, 4d / 3d);

        for (var entry : before.entrySet()) {
            var type = (OcEngineEntity) OcTestSupport.entity(engine, entry.getKey());
            assertEquals(entry.getValue() / 3d, type.getMaxSpeed(), 1e-12,
                    entry.getKey() + " walks a third of its old speed");
            // The tank hull was slowed further on request: a full circle in two seconds.
            double turnRate = entry.getKey().equals(OcTestContentFactory.TANK_ENTITY_KEY) ? 1d / 20d
                    : 1d / 3d;
            assertEquals(turnRate, type.getRotationSpeed(), 1e-12, entry.getKey() + " turn rate");
            // The ramp judgement: both ramp rates stay at or above every maxSpeed, so the
            // speed saturates within one tick exactly as before and the arrival brake
            // (desired = min(maxSpeed, sqrt(2 * decel * dist)), step clamped to the distance)
            // converges for any decel.
            assertTrue(type.getAccelerationSpeed() >= type.getMaxSpeed(), entry.getKey());
            assertTrue(type.getDecelerationSpeed() >= type.getMaxSpeed(), entry.getKey());
        }

        for (var raw : engine.registryOf(OcEngineApiTurret.class).values()) {
            // Slowed further on request: every turret turns a full circle in one second.
            assertEquals(1d / 10d, ((OcEngineApiTurret) raw).getRotationSpeed(), 1e-12,
                    raw.getNameKey() + " turns a tenth of a circle per tick");
        }

        // Factories produce at a third of the rate: one advance every third tick. Unit
        // production sits on the arsenal now; the warehouse is pure storage and has none.
        for (var key : List.of(OcTestContentFactory.SMELTER_BUILDING_KEY,
                OcTestContentFactory.ARSENAL_BUILDING_KEY)) {
            var type = (OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class).get(key);
            for (var factory : type.getFactories()) {
                assertEquals(3, ((OcEngineFactory) factory).getTickStride(), key);
            }
        }
        assertTrue(((OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class)
                        .get(OcTestContentFactory.WAREHOUSE_BUILDING_KEY)).getFactories().isEmpty(),
                "the warehouse is pure storage and carries no factory");
    }

    @Test
    @DisplayName("#8 工厂产出耗时 ×3：3 批熔炼在 3 的倍数 tick 推进，第 7 tick 才完成（原为第 3 tick）")
    void factoryProductionTakesThreeTimesTheTicks() {
        OcEngine engine = OcTestSupport.engine(106L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcTestSupport.stampGrass(engine, CHUNK, CHUNK);
        var smelterType = (OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class).get(
                OcTestContentFactory.SMELTER_BUILDING_KEY);
        var smelter = OcEngineInstances.instantiate(engine, smelterType);
        smelter.setLocation(new OcEngineLocation(dimension, 10L, 10L));
        dimension.loadChunk(0, 0).placeBuilding(smelter);
        var stock = (OcEngineInventoryInstance) smelter.getInventories().get(0);
        OcEngineInventoryAccess.put(stock,
                (OcEngineItem) OcTestSupport.item(engine, OcEngine.IRON_ORE_ITEM_KEY),
                OcGggBigIntegerNumber.of(BigInteger.valueOf(6L)));
        var factory = (OcEngineFactoryInstance) smelter.getFactories().get(0);
        var recipe = (OcEngineApiRecipe) OcTestSupport.recipe(engine,
                OcTestContentFactory.SMELT_IRON_RECIPE_KEY);
        var order = new OcEngineProductionOrder("feedback", recipe,
                OcGggBigIntegerNumber.of(BigInteger.valueOf(3L)), stock, stock);
        factory.getOrderQueue().offer(order);

        // The pipeline runs under tick 0 first (0 % 3 == 0 advances), then 1, 2 (idle), 3...
        engine.tick();
        engine.tick();
        assertEquals(0, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_INGOT_ITEM_KEY)
                .compareTo(OcGggBigIntegerNumber.of(BigInteger.ONE)), "one batch after two ticks");
        for (var i = 2; i < 6; i++) {
            engine.tick();
        }
        assertEquals(0, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_INGOT_ITEM_KEY)
                .compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(2L))),
                "two batches after six ticks (the old rate had finished all three by now)");
        assertFalse(factory.getOrderQueue().getCurrent().get().isEmpty());
        engine.tick();
        assertTrue(factory.getOrderQueue().getCurrent().get().isEmpty(),
                "the third batch lands on tick 6: three times the old run");
        assertEquals(0, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_INGOT_ITEM_KEY)
                .compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(3L))));
    }

    @Test
    @DisplayName("#9 单位-建筑碰撞：建筑不动，圈内单位沿最近面被全额推出；足迹四格不可通行")
    void unitIsPushedOutOfTheBuildingItOverlaps() {
        OcEngine engine = OcTestSupport.engine(107L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcTestSupport.stampGrass(engine, CHUNK, CHUNK);
        var warehouse = placeWarehouse(engine, dimension, 10L, 10L);
        var type = (OcEngineEntity) OcTestSupport.entity(engine,
                OcTestContentFactory.PLAYER_ENTITY_KEY);
        // 0.2 tiles inside the west face, radius 0.3.
        var unit = spawnAt(engine, dimension, type, 10.2, 10.5);

        engine.tick();

        // The push-out parks it exactly on contact: 0.3 west of the face.
        assertEquals(10.0 - 0.3, unit.getLocation().getX(), 1e-9, "the unit takes the whole overlap");
        assertEquals(10.5, unit.getLocation().getY(), 1e-9, "the push is along the nearest face");
        assertEquals(10L, warehouse.getLocation().getX(), "the building never moves");
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                assertFalse(engine.passability(dimension).passable(10 + dx, 10 + dy),
                        "footprint tile (" + (10 + dx) + ", " + (10 + dy) + ") is solid");
            }
        }
    }

    @Test
    @DisplayName("#9 规划路径绕开建筑、全程不穿墙、订单完成（不触发 STALL）；目的地在建筑内则规划即失败")
    void plannedRouteGoesAroundBuildingsWithoutStalling() {
        OcEngine engine = OcTestSupport.engine(108L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcTestSupport.stampGrass(engine, CHUNK, CHUNK);
        placeWarehouse(engine, dimension, 10L, 10L);
        var type = (OcEngineEntity) OcTestSupport.entity(engine,
                OcTestContentFactory.PLAYER_ENTITY_KEY);

        var walker = spawnAt(engine, dimension, type, 8.5, 10.5);
        var order = new OcEngineMoveOrder("feedback", new OcEngineLocation(dimension, 13L, 10L));
        walker.getOrderQueue().offer(order);
        engine.tick(); // promotion plans the route
        assertTrue(order.getWaypoints().size() > 2, "the route has legs around the building");
        int ticks = 1;
        while (!walker.getOrderQueue().getCurrent().get().isEmpty() && ticks < 600) {
            engine.tick();
            ticks++;
            assertFalse(penetrates(walker, dimension, 10L, 10L),
                    "the walker is outside the footprint after tick " + ticks);
        }
        assertTrue(walker.getOrderQueue().getCurrent().get().isEmpty(),
                "the order completes on its own (no stall termination)");
        assertTrue(ticks < 600, "well inside the stall budget: " + ticks + " ticks");
        assertEquals(13.5, walker.getLocation().getX(), 1e-6);
        assertEquals(10.5, walker.getLocation().getY(), 1e-6);

        // A destination inside the building is refused by the planner on promotion — the order
        // fails at once instead of ramming the wall for the 600 tick stall budget.
        var doomed = spawnAt(engine, dimension, type, 8.5, 10.5);
        doomed.getOrderQueue().offer(new OcEngineMoveOrder("feedback",
                new OcEngineLocation(dimension, 10L, 10L)));
        engine.tick();
        engine.tick();
        assertTrue(doomed.getOrderQueue().getCurrent().get().isEmpty(),
                "the unplannable order is dropped on its promotion tick");
    }

    // Whether the body circle sinks into the footprint anchored at (x, y) (2x2).
    private boolean penetrates(OcEngineEntityInstance unit, OcEngineDimension dimension,
            long x, long y) {
        double ux = unit.getLocation().getX();
        double uy = unit.getLocation().getY();
        double cx = Math.min(Math.max(ux, x), x + 2);
        double cy = Math.min(Math.max(uy, y), y + 2);
        double dx = ux - cx;
        double dy = uy - cy;
        return dx * dx + dy * dy < unit.getType().getRadius() * unit.getType().getRadius() - 1e-9;
    }

    private OcEngineBuildingInstance placeWarehouse(OcEngine engine, OcEngineDimension dimension,
            long tileX, long tileY) {
        var type = (OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class).get(
                OcTestContentFactory.WAREHOUSE_BUILDING_KEY);
        var warehouse = OcEngineInstances.instantiate(engine, type);
        warehouse.setLocation(new OcEngineLocation(dimension, tileX, tileY));
        dimension.loadChunk(Math.floorDiv(tileX, CHUNK), Math.floorDiv(tileY, CHUNK))
                .placeBuilding(warehouse);
        return warehouse;
    }

    private OcEngineEntityInstance spawnAt(OcEngine engine, OcEngineDimension dimension,
            OcEngineEntity type, double x, double y) {
        var unit = OcEngineInstances.spawn(engine, type, dimension, (long) x, (long) y);
        unit.setLocation(new OcEnginePreciseLocation(dimension, x, y));
        return unit;
    }

}
