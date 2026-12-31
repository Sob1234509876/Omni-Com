package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.gt.logistic.OcEnginePipeInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineActionOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineBoardOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineDebarkOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineTrainOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Mechanic coverage over the registered content: every engine content path the plugin
// mounts (movement, turret, anti bullet, pipe, portal, production, training, building,
// action, carrier, tile, the mine ticker) driven through the real tick pipeline with the
// content types from the registries. One behaviour group per @Test.
class OcTestContentMechanicsTest {

    @Test
    @DisplayName("soldier 的 MOVE 订单：一次直接行军到终点格心，队列清空")
    void soldierMoveOrderMarchesToTheDestination() {
        OcEngine engine = OcTestSupport.engine(1L);
        OcTestSupport.stampRoad(engine, 8L, 8L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance soldier = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.SOLDIER_ENTITY_KEY),
                dimension, 4L, 4L);
        // One direct move to the far tile: the movement system's kinematic arrival brake clamps
        // every step to the remaining distance, so the speed 1 soldier consumes the one tile
        // spaced waypoints exactly instead of oscillating across them — the former chained
        // single hop workaround is obsolete since the livelock fix.
        soldier.getOrderQueue().offer(new OcEngineMoveOrder("test",
                new io.github.sob1234509876.oc.engine.OcEngineLocation(dimension, 5L, 5L)));

        OcTestSupport.runUntilIdle(engine, soldier, 20);
        assertEquals(5.5d, soldier.getLocation().getX(),
                "the soldier ended on the destination tile centre, at "
                        + soldier.getLocation().getX());
        assertEquals(5.5d, soldier.getLocation().getY());
        assertTrue(soldier.getOrderQueue().isEmpty(), "the move order completed");
    }

    @Test
    @DisplayName("turret-post 开火：第 5 tick 发射 cannon-shell，第 6 tick 接触帧，第 7 tick 结算命中（25 伤害）")
    void turretPostFiresCannonShellsAndHitsTheZombie() {
        OcEngine engine = OcTestSupport.engine(2L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        // The post fights for the player faction: the undead body walking into range is the
        // hostile it acquires (a same faction body would be ignored by the camp filter). The
        // faction arrives through the content type — no manual setTeam on the instance: the
        // instantiate factory copies the type camp, which is the path the real build flow uses.
        OcEngineBuildingInstance post = OcEngineInstances.instantiate(engine,
                OcTestSupport.building(engine, OcTestContentFactory.TURRET_POST_BUILDING_KEY));
        assertSame(OcTestSupport.team(engine, OcTestContentFactory.PLAYER_TEAM_KEY),
                post.getType().getTeam(), "the turret post content type carries the player faction");
        assertSame(post.getType().getTeam(), post.getTeam(),
                "the instantiate factory copies the type camp onto the building");
        post.setLocation(new io.github.sob1234509876.oc.engine.OcEngineLocation(dimension,
                10L, 10L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(post);
        OcEngineEntityInstance zombie = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                dimension, 15L, 10L);

        // Five cooldown ticks: exactly one shell in flight (the five tile flight covers the
        // turret centre to the zombie centre distance in one move step).
        for (int i = 0; i < 5; i++) {
            engine.tick();
        }
        assertEquals(1, OcTestSupport.bulletCount(engine), "the cannon fired on cooldown");
        OcTestSupport.assertAmount(50L, zombie.getHealth(), "no damage while flying");

        // First flight step: the shell stops on the zombie's contact edge and reports the contact
        // frame; the hit settles on the next tick, so the client gets two bullet frames (muzzle +
        // contact) and the shell never draws inside the zombie.
        engine.tick();
        assertEquals(1, OcTestSupport.bulletCount(engine), "the shell reports its contact frame");
        OcTestSupport.assertAmount(50L, zombie.getHealth(), "no damage before the shell lands");

        engine.tick();
        assertEquals(0, OcTestSupport.bulletCount(engine), "the contact settled");
        OcTestSupport.assertAmount(25L, zombie.getHealth(), "25 shell damage");
        OcTestSupport.assertAmount(300L, post.getHealth(), "the turret post stands unharmed");
    }

    @Test
    @DisplayName("turret-post 远距离开火：激光防御不拦自己主人的炮弹，15 格外仍命中 zombie")
    void turretPostDoesNotInterceptItsOwnCannonShell() {
        OcEngine engine = OcTestSupport.engine(2L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        // The post mounts a cannon and a laser defense (range 6). A zombie 15 tiles out is
        // inside the cannon's declared 16 tile range: the shell has to cross the battery's
        // radius and keep flying, or the effective range collapses to about five tiles.
        OcEngineBuildingInstance post = OcEngineInstances.instantiate(engine,
                OcTestSupport.building(engine, OcTestContentFactory.TURRET_POST_BUILDING_KEY));
        post.setLocation(new io.github.sob1234509876.oc.engine.OcEngineLocation(dimension,
                10L, 10L));
        dimension.loadChunk(0L, 0L).placeBuilding(post);
        OcEngineEntityInstance zombie = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                dimension, 25L, 10L);
        var battery = (OcEngineAntiBulletInstance) post.getAntiBullet().get(0);

        // Tick 5: shot; ticks 6-7: the shell crosses the battery's 6 tile radius untouched;
        // tick 8: the third five tile stride reaches the zombie and reports the contact frame;
        // tick 9: the contact settles.
        for (int i = 0; i < 7; i++) {
            engine.tick();
        }
        assertEquals(1, OcTestSupport.bulletCount(engine), "the shell is still flying");
        OcTestSupport.assertAmount(50L, zombie.getHealth(), "not hit yet");
        OcTestSupport.assertAmount(50L, battery.getCurrentPower(),
                "the battery did not spend power on its owner's shell");
        engine.tick();
        assertEquals(1, OcTestSupport.bulletCount(engine), "the shell reports its contact frame");
        OcTestSupport.assertAmount(50L, zombie.getHealth(), "no damage before the contact settles");
        OcTestSupport.assertAmount(50L, battery.getCurrentPower(),
                "the battery did not take the contacting shell");
        engine.tick();
        assertEquals(0, OcTestSupport.bulletCount(engine), "the shell hit");
        OcTestSupport.assertAmount(25L, zombie.getHealth(), "25 shell damage at 15 tiles");
    }

    @Test
    @DisplayName("laser-defense 拦截：范围内 shell 被摧毁并扣 power，再生阶段回充")
    void laserDefenseInterceptsShellsAndRegenerates() {
        OcEngine engine = OcTestSupport.engine(3L);
        OcTestSupport.stampRoad(engine, 16L, 10L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        // The battery-only rig: the turret is cleared from the instance so the only shooter
        // is the soldier and the only interceptor is the laser defense battery.
        OcEngineBuildingInstance post = OcEngineInstances.instantiate(engine,
                OcTestSupport.building(engine, OcTestContentFactory.TURRET_POST_BUILDING_KEY));
        post.getTurrets().clear();
        post.setLocation(new io.github.sob1234509876.oc.engine.OcEngineLocation(dimension,
                10L, 10L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(post);
        OcEngineEntityInstance shooter = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.SOLDIER_ENTITY_KEY),
                dimension, 4L, 10L);
        // The bait is an undead body: the soldier faction judges it hostile and opens fire,
        // while a same faction body would be ignored by the acquisition filter. It stands
        // beyond one cannon flight (the hit now sweeps the flight segment, so a bait inside
        // the first five tile stride would be struck instead of flown over) and inside the
        // soldier's 8 tile range.
        OcEngineEntityInstance bait = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                dimension, 11L, 10L);
        var battery = (OcEngineAntiBulletInstance) post.getAntiBullet().get(0);

        // The soldier's cannon acquires the bait, fires on tick 5 and the shell passes over
        // the battery's ground on tick 6, where the laser defense shreds it. The
        // regeneration phase runs after interception in the same tick, so the spend and the
        // recharge of one tick are visible together.
        engine.tick();
        engine.tick();
        engine.tick();
        engine.tick();
        engine.tick();
        assertEquals(1, OcTestSupport.bulletCount(engine), "one shell in flight");
        engine.tick();
        assertEquals(0, OcTestSupport.bulletCount(engine), "the battery intercepted the shell");
        OcTestSupport.assertAmount(45L, battery.getCurrentPower(),
                "power 50 - 10 to destroy, plus 5 regenerated the same tick");
        OcTestSupport.assertAmount(50L, bait.getHealth(), "the bait was never hit");
        engine.tick();
        OcTestSupport.assertAmount(50L, battery.getCurrentPower(), "recharged back to the cap");
    }

    @Test
    @DisplayName("iron-pipe：流量再生按 regen 回复并在 maxFlow 封顶")
    void ironPipeRegeneratesItsFlowBudget() {
        OcEngine engine = OcTestSupport.engine(4L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance holder = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BASE_TRUCK_ENTITY_KEY),
                dimension, 4L, 4L);
        OcEngineInventoryInstance sink = OcTestSupport.bag(holder);
        var pipe = (OcEnginePipeInstance) OcEngineInstances.instantiate(engine,
                (io.github.sob1234509876.oc.engine.gt.logistic.OcEnginePipe)
                        OcTestSupport.pipe(engine, OcTestContentFactory.IRON_PIPE_KEY), sink);
        pipe.setFlow(OcEngineAmounts.natural(2L));
        dimension.loadChunk(0L, 0L).getPipes().add(pipe);

        engine.tick();
        OcTestSupport.assertAmount(5L, pipe.getFlow(), "2 + 3 regeneration");
        engine.tick();
        OcTestSupport.assertAmount(8L, pipe.getFlow());
        engine.tick();
        OcTestSupport.assertAmount(10L, pipe.getFlow(), "capped at maxFlow 10");
        engine.tick();
        OcTestSupport.assertAmount(10L, pipe.getFlow());
    }

    @Test
    @DisplayName("gate portal：crew 单位（truck/player）过白名单付 rate 跨维度；无 crew 的僵尸被拒绝留在原地")
    void gatePortalMovesCrewBodiesAndRefusesTheUntagged() {
        OcEngine engine = OcTestSupport.engine(5L);
        OcTestSupport.stampRoad(engine, 10L, 6L);
        OcEngineDimension surface = OcTestSupport.dimension(engine);
        OcEngineDimension moon = OcTestSupport.secondDimension(engine);
        // The pipe test covers flow regeneration; zeroing the gate's regen here keeps the
        // rate spend observable (the regeneration phase would refill within the same tick).
        ((io.github.sob1234509876.oc.engine.gt.OcEnginePortal)
                OcTestSupport.portal(engine, OcTestContentFactory.GATE_PORTAL_KEY))
                .setFlowRegenerationRate(OcEngineAmounts.ZERO);
        OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BASE_TRUCK_ENTITY_KEY),
                moon, 1L, 1L);

        // The truck carries a gate portal instance; the white list admits crew tags — which
        // every player-faction body carries (truck, player, builder unit, soldier, tank).
        OcEngineEntityInstance traveller = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BASE_TRUCK_ENTITY_KEY),
                surface, 3L, 3L);
        traveller.getPortals().add(OcEngineInstances.instantiate(engine,
                (io.github.sob1234509876.oc.engine.gt.OcEnginePortal)
                        OcTestSupport.portal(engine, OcTestContentFactory.GATE_PORTAL_KEY)));
        var gate = (OcEnginePortalInstance) traveller.getPortals().get(0);
        gate.setDestination(new io.github.sob1234509876.oc.engine.OcEngineLocation(moon, 5L, 5L));
        engine.submit(new OcEnginePortalTask("test", 0L, gate, traveller));
        engine.tick();
        assertEquals(5.5d, traveller.getLocation().getX(), "the truck crossed over");
        assertEquals(5.5d, traveller.getLocation().getY());
        assertSame(moon.loadChunk(0L, 0L), traveller.getChunk());
        OcTestSupport.assertAmount(10L, gate.getFlow(), "flow 20 - rate 10");

        // The player faction counts as crew now: the player crosses too.
        OcEngineEntityInstance player = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY),
                surface, 9L, 9L);
        player.getPortals().add(OcEngineInstances.instantiate(engine,
                (io.github.sob1234509876.oc.engine.gt.OcEnginePortal)
                        OcTestSupport.portal(engine, OcTestContentFactory.GATE_PORTAL_KEY)));
        var playerGate = (OcEnginePortalInstance) player.getPortals().get(0);
        playerGate.setDestination(new io.github.sob1234509876.oc.engine.OcEngineLocation(moon, 2L, 2L));
        engine.submit(new OcEnginePortalTask("test", 1L, playerGate, player));
        engine.tick();
        assertSame(moon.loadChunk(0L, 0L), player.getChunk(),
                "the player's faction bodies are crew and cross");
        assertEquals(2.5d, player.getLocation().getX());
        OcTestSupport.assertAmount(10L, playerGate.getFlow(), "the player's own gate instance starts fresh: 20 - rate 10");

        // The zombie carries no crew tag: the gate refuses, nothing is spent — the undead
        // stay locked out on both sides of the pair.
        OcEngineEntityInstance zombie = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                surface, 12L, 12L);
        zombie.getPortals().add(OcEngineInstances.instantiate(engine,
                (io.github.sob1234509876.oc.engine.gt.OcEnginePortal)
                        OcTestSupport.portal(engine, OcTestContentFactory.GATE_PORTAL_KEY)));
        var zombieGate = (OcEnginePortalInstance) zombie.getPortals().get(0);
        zombieGate.setDestination(new io.github.sob1234509876.oc.engine.OcEngineLocation(moon, 7L, 7L));
        engine.submit(new OcEnginePortalTask("test", 2L, zombieGate, zombie));
        engine.tick();
        assertSame(surface.loadChunk(0L, 0L), zombie.getChunk(),
                "the crew-less zombie was refused by the white list");
        assertEquals(12.5d, zombie.getLocation().getX());
        OcTestSupport.assertAmount(20L, zombieGate.getFlow(), "no budget was spent");
    }

    @Test
    @DisplayName("smelter 生产：2 批 smelt-iron 消耗 4 ore 产出 2 iron-ingot")
    void smelterSmeltsOreIntoIngots() {
        OcEngine engine = OcTestSupport.engine(6L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineBuildingInstance smelter = OcEngineInstances.instantiate(engine,
                OcTestSupport.building(engine, OcTestContentFactory.SMELTER_BUILDING_KEY));
        smelter.setLocation(new io.github.sob1234509876.oc.engine.OcEngineLocation(dimension,
                20L, 20L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(smelter);
        OcEngineInventoryInstance stock = (OcEngineInventoryInstance) smelter.getInventories()
                .get(0);
        var ore = OcTestSupport.item(engine, OcTestContentFactory.IRON_ORE_ITEM_KEY);
        OcEngineInventoryAccess.put(stock, ore, OcEngineAmounts.natural(4L));
        var recipe = (io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe)
                OcTestSupport.recipe(engine, OcTestContentFactory.SMELT_IRON_RECIPE_KEY);
        OcEngineInstances.offerProduction(
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance)
                        smelter.getFactories().get(0), recipe, OcEngineAmounts.natural(2L));

        // #8 工厂速率 ÷3（tickStride 3）：首批在 tick 0 推进，下一批等到 tick 3。
        engine.tick();
        OcTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_ORE_ITEM_KEY),
                "one batch (two ore) ran on the stride tick");
        OcTestSupport.assertAmount(1L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_INGOT_ITEM_KEY));
        engine.tick();
        engine.tick();
        OcTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_ORE_ITEM_KEY),
                "no advance between stride ticks");
        engine.tick();
        OcTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_ORE_ITEM_KEY));
        OcTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_INGOT_ITEM_KEY));
        assertTrue(smelter.getFactories().get(0).getOrderQueue().getCurrent().get().isEmpty(),
                "the production order is done");
    }

    @Test
    @DisplayName("arsenal 训练：train-player 免费配方一 tick 出 player，player 阵营与背包齐全")
    void arsenalTrainsPlayer() {
        OcEngine engine = OcTestSupport.engine(7L);
        OcTestSupport.stampRoad(engine, 24L, 24L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineBuildingInstance arsenal = OcEngineInstances.instantiate(engine,
                OcTestSupport.building(engine, OcTestContentFactory.ARSENAL_BUILDING_KEY));
        arsenal.setLocation(new io.github.sob1234509876.oc.engine.OcEngineLocation(dimension,
                20L, 20L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(arsenal);
        var recipe = (io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe)
                OcTestSupport.entityRecipe(engine, OcTestContentFactory.TRAIN_PLAYER_RECIPE_KEY);
        arsenal.getFactories().get(0).getOrderQueue()
                .offer(new OcEngineTrainOrder("test", recipe, null));

        engine.tick();
        assertTrue(arsenal.getFactories().get(0).getOrderQueue().getCurrent().get().isEmpty(),
                "the free recipe trains in one tick");
        assertEquals(1, OcTestSupport.countUnits(engine,
                        OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY)),
                "the player spawned next to the arsenal");
        OcEngineEntityInstance trained = null;
        for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (entity.getType().getNameKey().equals(OcTestContentFactory.PLAYER_ENTITY_KEY)) {
                trained = entity;
            }
        }
        assertNotNull(trained);
        assertTrue(Math.abs(trained.getLocation().getX() - 20.5d) <= 1.5d
                && Math.abs(trained.getLocation().getY() - 20.5d) <= 1.5d,
                "the player spawned on a free tile around the assembly line, at "
                        + trained.getLocation().getX() + "," + trained.getLocation().getY());
        assertEquals(1, trained.getInventories().size(), "the player-bag came with the unit");
        assertSame(OcTestSupport.team(engine, OcTestContentFactory.PLAYER_TEAM_KEY),
                trained.getType().getTeam(), "the trained player carries the player faction");
    }

    @Test
    @DisplayName("builder-unit 建造：build-warehouse 累计工时后 warehouse 落在 buildable 草地并消耗 2 ore")
    void builderUnitRaisesAWarehouse() {
        OcEngine engine = OcTestSupport.engine(8L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        // The warehouse only accepts buildable ground: the tile gate checks the anchor tile at
        // promotion, so the build site is stamped with the grass tile (land plus buildable).
        OcTestSupport.stampGrass(engine, 30L, 30L);
        OcEngineEntityInstance builder = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY),
                dimension, 6L, 8L);
        OcEngineInventoryInstance bag = OcTestSupport.bag(builder);
        var ore = OcTestSupport.item(engine, OcTestContentFactory.IRON_ORE_ITEM_KEY);
        OcEngineInventoryAccess.put(bag, ore, OcEngineAmounts.natural(2L));
        var recipe = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe)
                OcTestSupport.buildRecipe(engine, OcTestContentFactory.BUILD_WAREHOUSE_RECIPE_KEY);
        OcEngineInstances.offerBuild(engine,
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                        builder.getBuilders().get(0), recipe, 30L, 30L);

        // Speed 5 against BUILD_WORK 10: two working ticks. The build order rides the
        // builder component queue, not the entity's own mixed queue.
        OcTestSupport.runUntilIdle(engine, builder.getBuilders().get(0).getOrderQueue(), 20);
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        List<OcEngineBuildingInstance> buildings = OcEngineChunkAccess.buildingsIn(chunk);
        assertEquals(1, buildings.size(), "the warehouse landed");
        OcEngineBuildingInstance built = buildings.get(0);
        assertSame(OcTestSupport.building(engine, OcTestContentFactory.WAREHOUSE_BUILDING_KEY),
                built.getType());
        assertEquals(30L, built.getLocation().getX());
        assertEquals(30L, built.getLocation().getY());
        OcTestSupport.assertAmount(500L, built.getHealth());
        assertSame(built, chunk.getTileInstance(30, 30).getBuilding().orElse(null),
                "the warehouse stands on its anchor tile");
        OcTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(bag, OcEngine.IRON_ORE_ITEM_KEY),
                "the recipe inputs were consumed");
        assertTrue(builder.getBuilders().get(0).getOrderQueue().getCurrent().get().isEmpty());
    }

    @Test
    @DisplayName("recycle action：player 的 ACTION 订单完成后 run 计入插件计数器")
    void recycleActionRunsThroughTheActionOrder() {
        OcTestContentPlugin plugin = new OcTestContentPlugin();
        OcEngine engine = OcTestSupport.engine(plugin, 9L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance player = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY),
                dimension, 4L, 4L);
        var recycle = player.getType().getActions().get(0);
        assertEquals(0L, plugin.getRecycleRuns().get(), "nothing ran yet");
        player.getOrderQueue().offer(new OcEngineActionOrder("test", recycle));

        engine.tick();
        assertEquals(1L, plugin.getRecycleRuns().get(), "the action ran on completion");
        assertTrue(player.getOrderQueue().getCurrent().get().isEmpty(),
                "the action order completed");
        engine.tick();
        assertEquals(1L, plugin.getRecycleRuns().get(), "an idle queue does not re-run");
    }

    @Test
    @DisplayName("board：基地卡车 1000 > 车斗 100，卡车无法登入另一辆卡车（订单丢弃、留在世界）")
    void baseTruckCannotBoardAnotherTruck() {
        OcEngine engine = OcTestSupport.engine(10L);
        OcTestSupport.stampRoad(engine, 16L, 10L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance vehicle = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BASE_TRUCK_ENTITY_KEY),
                dimension, 8L, 4L);
        OcEngineEntityInstance rider = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BASE_TRUCK_ENTITY_KEY),
                dimension, 6L, 4L);
        var bed = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);
        rider.getOrderQueue().offer(new OcEngineBoardOrder("test", bed));

        OcTestSupport.runUntilIdle(engine, rider, 20);
        assertNotNull(rider.getChunk(),
                "the truck stays in the world: 1000 crew slots never fit a 100 slot bed");
        assertTrue(bed.getEntities().isEmpty(), "the truck bed refused the truck");
        OcTestSupport.assertAmount(0L, bed.getUsedSpace());
        assertTrue(rider.getOrderQueue().getCurrent().get().isEmpty(),
                "the refused board order was dropped");
    }

    @Test
    @DisplayName("board/debark：坦克 50、士兵 5 —— 两辆坦克占满 100，第三辆（士兵）被拒；下车释放占位")
    void crewWeightsFillTheTruckBed() {
        OcEngine engine = OcTestSupport.engine(12L);
        OcTestSupport.stampRoad(engine, 16L, 10L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance vehicle = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BASE_TRUCK_ENTITY_KEY),
                dimension, 8L, 4L);
        var bed = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);
        OcEngineEntityInstance tankA = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.TANK_ENTITY_KEY), dimension, 8L, 4L);
        OcEngineEntityInstance tankB = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.TANK_ENTITY_KEY), dimension, 8L, 4L);
        OcEngineEntityInstance soldier = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.SOLDIER_ENTITY_KEY), dimension, 8L, 4L);

        tankA.getOrderQueue().offer(new OcEngineBoardOrder("test", bed));
        engine.tick();
        assertTrue(bed.getEntities().contains(tankA), "the first tank boarded");
        OcTestSupport.assertAmount(50L, bed.getUsedSpace(), "a tank takes 50 crew slots");

        tankB.getOrderQueue().offer(new OcEngineBoardOrder("test", bed));
        engine.tick();
        assertTrue(bed.getEntities().contains(tankB), "the second tank boarded");
        OcTestSupport.assertAmount(100L, bed.getUsedSpace(), "two tanks fill the 100-slot bed");

        soldier.getOrderQueue().offer(new OcEngineBoardOrder("test", bed));
        engine.tick();
        assertFalse(bed.getEntities().contains(soldier), "the full bed refuses even a 5-slot soldier");
        assertNotNull(soldier.getChunk(), "the refused soldier stays in the world");
        assertTrue(soldier.getOrderQueue().getCurrent().get().isEmpty(),
                "the refused board order was dropped");
        OcTestSupport.assertAmount(100L, bed.getUsedSpace(), "the refusal changed nothing");

        vehicle.getOrderQueue().offer(new OcEngineDebarkOrder("test"));
        OcTestSupport.runUntilIdle(engine, vehicle, 10);
        assertTrue(bed.getEntities().isEmpty(), "both tanks are back in the world");
        OcTestSupport.assertAmount(0L, bed.getUsedSpace(), "debark released the crew weight");
        assertNotNull(tankA.getChunk());
        assertNotNull(tankB.getChunk());
    }

    @Test
    @DisplayName("board 过滤：无 crew 标签的僵尸登车订单被丢弃并留在世界；player 是 crew 可正常登车")
    void theCrewWhitelistFiltersBoarding() {
        OcEngine engine = OcTestSupport.engine(11L);
        OcTestSupport.stampRoad(engine, 16L, 10L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance vehicle = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BASE_TRUCK_ENTITY_KEY),
                dimension, 8L, 4L);
        // The zombie carries no crew tag: its board order is dropped, it stays in the world.
        OcEngineEntityInstance zombie = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                dimension, 8L, 4L);
        var bed = (OcEngineCarrierInstance) vehicle.getCarriers().get(0);
        zombie.getOrderQueue().offer(new OcEngineBoardOrder("test", bed));

        engine.tick();
        assertNotNull(zombie.getChunk(), "the refused zombie stays in the world");
        assertTrue(OcEngineChunkAccess.entitiesIn(dimension.loadChunk(0L, 0L)).contains(zombie));
        assertEquals(0, bed.getEntities().size(), "nothing boarded");
        assertTrue(zombie.getOrderQueue().getCurrent().get().isEmpty(),
                "the filtered board order was dropped");

        // The player's faction bodies are crew: boarding the player's own truck succeeds.
        OcEngineEntityInstance player = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY),
                dimension, 8L, 4L);
        player.getOrderQueue().offer(new OcEngineBoardOrder("test", bed));
        engine.tick();
        assertTrue(bed.getEntities().contains(player),
                "the crew-tagged player boarded the truck bed");
    }

    @Test
    @DisplayName("road tile：setTile 替换格实例（类型换、id 换、无建筑）")
    void roadTileReplacesTheCellInstance() {
        OcEngine engine = OcTestSupport.engine(12L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        var before = chunk.getTileInstance(5, 5);
        var road = OcTestSupport.tile(engine, OcTestContentFactory.ROAD_TILE_KEY);

        chunk.setTile(5, 5, road);

        var after = chunk.getTileInstance(5, 5);
        assertSame(road, after.getType(), "the cell now carries the road type");
        assertNotEquals(before.getId(), after.getId(),
                "setTile mints a fresh generation id instead of mutating");
        assertTrue(after.getBuilding().isEmpty(), "the new generation starts bare");
        assertNotSame(before, after, "the previous generation instance is retired");
        assertNotEquals(road, chunk.getTileInstance(4, 5).getType(),
                "neighbouring cells are untouched");
    }

    @Test
    @DisplayName("tilesCanBeOn 全足迹门禁：water 锚点丢弃、2x2 跨边界丢弃（原料未扣）、全 buildable 草地建成")
    void tilesCanBeOnGateChecksTheWholeFootprint() {
        OcEngine engine = OcTestSupport.engine(13L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        // Real content tiles over the noise baseline: water (no buildable) at the pure
        // forbidden anchor, and a grass (land plus buildable) two by two plot whose last
        // corner starts as water — the straddling case — before being repaired to grass.
        chunk.setTile(3, 3, OcTestSupport.tile(engine, OcTestContentFactory.WATER_TILE_KEY));
        chunk.setTile(6, 6, OcTestSupport.tile(engine, OcTestContentFactory.GRASS_TILE_KEY));
        chunk.setTile(6, 7, OcTestSupport.tile(engine, OcTestContentFactory.GRASS_TILE_KEY));
        chunk.setTile(7, 6, OcTestSupport.tile(engine, OcTestContentFactory.GRASS_TILE_KEY));
        chunk.setTile(7, 7, OcTestSupport.tile(engine, OcTestContentFactory.WATER_TILE_KEY));

        var warehouseType = OcTestSupport.building(engine, OcTestContentFactory.WAREHOUSE_BUILDING_KEY);
        assertEquals(OcTestContentFactory.BUILDABLE_TILE_TAG_KEY,
                warehouseType.getTilesCanBeOn().get(0).getNameKey());
        var recipe = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe)
                OcTestSupport.buildRecipe(engine, OcTestContentFactory.BUILD_WAREHOUSE_RECIPE_KEY);
        var ore = OcTestSupport.item(engine, OcTestContentFactory.IRON_ORE_ITEM_KEY);

        // The build order onto water is dropped on its promotion tick, before anything is paid.
        OcEngineEntityInstance waterBuilder = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY),
                dimension, 9L, 4L);
        OcEngineInventoryInstance waterBag = OcTestSupport.bag(waterBuilder);
        OcEngineInventoryAccess.put(waterBag, ore, OcEngineAmounts.natural(2L));
        OcEngineInstances.offerBuild(engine,
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                        waterBuilder.getBuilders().get(0), recipe, 3L, 3L);
        engine.tick();
        assertTrue(waterBuilder.getBuilders().get(0).getOrderQueue().getCurrent().get().isEmpty(),
                "the water anchored order was dropped");
        OcTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(waterBag, OcEngine.IRON_ORE_ITEM_KEY),
                "nothing was paid for the dropped order");
        assertEquals(0, OcEngineChunkAccess.buildingsIn(chunk).size(), "nothing was placed");

        // The footprint gate: the compliant anchor tile is not enough — the two by two
        // footprint reaches onto the water corner, so the order is dropped unpaid as well.
        OcEngineEntityInstance straddler = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY),
                dimension, 9L, 4L);
        OcEngineInventoryInstance straddlerBag = OcTestSupport.bag(straddler);
        OcEngineInventoryAccess.put(straddlerBag, ore, OcEngineAmounts.natural(2L));
        OcEngineInstances.offerBuild(engine,
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                        straddler.getBuilders().get(0), recipe, 6L, 6L);
        engine.tick();
        assertTrue(straddler.getBuilders().get(0).getOrderQueue().getCurrent().get().isEmpty(),
                "the footprint straddling buildable and water was dropped");
        OcTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(straddlerBag, OcEngine.IRON_ORE_ITEM_KEY),
                "nothing was paid for the straddling order");
        assertEquals(0, OcEngineChunkAccess.buildingsIn(chunk).size(), "nothing was placed");

        // The last corner repaired to buildable grass: the same order now builds through
        // and pays its inputs once.
        chunk.setTile(7, 7, OcTestSupport.tile(engine, OcTestContentFactory.GRASS_TILE_KEY));
        OcEngineEntityInstance grassBuilder = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY),
                dimension, 9L, 4L);
        OcEngineInventoryInstance grassBag = OcTestSupport.bag(grassBuilder);
        OcEngineInventoryAccess.put(grassBag, ore, OcEngineAmounts.natural(2L));
        OcEngineInstances.offerBuild(engine,
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                        grassBuilder.getBuilders().get(0), recipe, 6L, 6L);
        OcTestSupport.runUntilIdle(engine, grassBuilder.getBuilders().get(0).getOrderQueue(), 20);
        var buildings = OcEngineChunkAccess.buildingsIn(chunk);
        assertEquals(1, buildings.size(), "the warehouse was built on the buildable ground");
        assertSame(OcTestSupport.building(engine, OcTestContentFactory.WAREHOUSE_BUILDING_KEY),
                buildings.get(0).getType());
        assertEquals(6L, buildings.get(0).getLocation().getX());
        assertEquals(6L, buildings.get(0).getLocation().getY());
        OcTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(grassBag, OcEngine.IRON_ORE_ITEM_KEY),
                "the recipe inputs were paid exactly once");
    }

    @Test
    @DisplayName("iron-mine 自动产矿：每 20 tick +1 入首个非满库存，第一库存满则进第二库存，全满不出矿")
    void ironMineFeedsItsStockOnItsOwn() {
        OcEngine engine = OcTestSupport.engine(14L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineBuildingInstance mine = OcEngineInstances.instantiate(engine,
                OcTestSupport.building(engine, OcTestContentFactory.IRON_MINE_BUILDING_KEY));
        mine.setLocation(new io.github.sob1234509876.oc.engine.OcEngineLocation(dimension,
                10L, 10L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(mine);
        // A second pile behind the stock floor: the single-inventory behaviour must not
        // change, but a full first inventory hands the sweep's ore to the next one instead
        // of minting one ore per inventory.
        var overflowType = new io.github.sob1234509876.oc.engine.gt.OcEngineInventory(
                "overflow", "The mine's overflow pile.", 0L);
        overflowType.setInputBus(true);
        overflowType.setOutputBus(true);
        overflowType.setSize(OcEngineAmounts.natural(500L));
        mine.getInventories().add(OcEngineInstances.instantiate(engine, overflowType));
        var stock = mine.getInventories().get(0);
        var overflow = mine.getInventories().get(1);
        var ore = OcTestSupport.item(engine, OcTestContentFactory.IRON_ORE_ITEM_KEY);

        // The mine task sweeps on its 20 tick cadence: nothing before the first sweep.
        engine.tick();
        engine.tick();
        OcTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_ORE_ITEM_KEY),
                "no ore before the first sweep");

        // Tick 20 is the first sweep: one ore in the stock (the plugin submitted its
        // self-continuing task in onRegister, before the first tick).
        for (int i = 0; i < 18; i++) {
            engine.tick();
        }
        OcTestSupport.assertAmount(1L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_ORE_ITEM_KEY),
                "the first sweep landed one ore");

        // The next sweep, another 20 ticks later: two ores in total — one per mine, never
        // one per inventory.
        for (int i = 0; i < 20; i++) {
            engine.tick();
        }
        OcTestSupport.assertAmount(2L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_ORE_ITEM_KEY),
                "the sweep keeps the cadence");
        OcTestSupport.assertAmount(0L, OcEngineInventoryAccess.amountOf(overflow, OcEngine.IRON_ORE_ITEM_KEY),
                "the non full first inventory keeps taking the ore");

        // Capacity clamp: fill the stock to its 500 cap; the next sweep skips the full
        // inventory and the ore lands in the overflow pile instead.
        OcEngineInventoryAccess.put(stock, ore, OcEngineAmounts.natural(600L));
        OcTestSupport.assertAmount(500L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_ORE_ITEM_KEY),
                "the fill clamped at the mine-stock capacity");
        for (int i = 0; i < 20; i++) {
            engine.tick();
        }
        OcTestSupport.assertAmount(500L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_ORE_ITEM_KEY),
                "the full first inventory is skipped, not overflowed");
        OcTestSupport.assertAmount(1L, OcEngineInventoryAccess.amountOf(overflow, OcEngine.IRON_ORE_ITEM_KEY),
                "the first non full inventory takes the sweep's ore");

        // The both-full case: with every pile at its cap the sweep yields nothing at all.
        OcEngineInventoryAccess.put(overflow, ore, OcEngineAmounts.natural(600L));
        for (int i = 0; i < 20; i++) {
            engine.tick();
        }
        OcTestSupport.assertAmount(500L, OcEngineInventoryAccess.amountOf(stock, OcEngine.IRON_ORE_ITEM_KEY));
        OcTestSupport.assertAmount(500L, OcEngineInventoryAccess.amountOf(overflow, OcEngine.IRON_ORE_ITEM_KEY),
                "a mine whose every inventory is full produces nothing");
        assertEquals(1, OcEngineChunkAccess.buildingsIn(chunk).size(),
                "the mine itself stayed on its chunk through every sweep");
    }

    @Test
    @DisplayName("炮塔索敌阵营过滤：player 阵营炮塔对同阵营单位不开火，undead 进入立即开火")
    void turretPostIgnoresSameFactionBodiesAndFiresOnTheUndead() {
        OcEngine engine = OcTestSupport.engine(15L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        // The post fights for the player faction: the walker of its own camp standing inside
        // the derived range is never acquired, and the undead body stepping into the same
        // range is judged hostile and fired on. No manual setTeam: the instance inherits the
        // player faction from the content type.
        OcEngineBuildingInstance post = OcEngineInstances.instantiate(engine,
                OcTestSupport.building(engine, OcTestContentFactory.TURRET_POST_BUILDING_KEY));
        assertSame(OcTestSupport.team(engine, OcTestContentFactory.PLAYER_TEAM_KEY),
                post.getTeam(), "the turret post instance inherits the player faction");
        post.setLocation(new io.github.sob1234509876.oc.engine.OcEngineLocation(dimension,
                10L, 10L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(post);
        var walker = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY),
                dimension, 13L, 10L);

        for (int i = 0; i < 6; i++) {
            engine.tick();
        }
        assertEquals(0, OcTestSupport.bulletCount(engine),
                "the same faction walker inside the range is no target");

        // The walker now carries its own sidearm (and the undead body its claws), so it steps
        // into a neighbouring chunk before the hostile phase: the chunk scoped acquisition
        // keeps this test about the post's cannon alone.
        OcEngineChunkAccess.place(walker, dimension, 80.5d, 10.5d);

        // The zombie stands exactly one cannon flight from the turret centre: the shell stops on
        // the contact point on its first flight step (contact frame), and the hit settles on the
        // following tick.
        var zombie = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                dimension, 15L, 10L);
        engine.tick();
        assertEquals(1, OcTestSupport.bulletCount(engine),
                "the undead body is acquired and fired on");
        engine.tick();
        assertEquals(1, OcTestSupport.bulletCount(engine),
                "the shell reports its contact frame");
        engine.tick();
        assertEquals(0, OcTestSupport.bulletCount(engine), "the contact settled");
        OcTestSupport.assertAmount(25L, zombie.getHealth(), "25 shell damage");
    }
}
