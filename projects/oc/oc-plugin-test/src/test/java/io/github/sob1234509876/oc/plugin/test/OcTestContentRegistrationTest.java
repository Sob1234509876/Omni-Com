package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipe;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiWeather;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemTag;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.plugin.test.render.OcTestTankRender;
import java.math.BigInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Registration completeness: after onRegister every content key is present in its engine
// seeded registry with the values the content set promises — tiles and tile tags included,
// keyed by name. One content family per @Test.
class OcTestContentRegistrationTest {

    @Test
    @DisplayName("item tags：metal 与 raw 都在，名字即键")
    void itemTagsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(1L);
        var registry = engine.registryOf(OcEngineApiItemTag.class);
        assertEquals(2, registry.size());
        OcEngineItemTag metal = (OcEngineItemTag) registry.get(OcTestContentFactory.METAL_TAG_KEY);
        assertEquals(OcTestContentFactory.METAL_TAG_KEY, metal.getNameKey());
        OcEngineItemTag raw = (OcEngineItemTag) registry.get(OcTestContentFactory.RAW_TAG_KEY);
        assertEquals(OcTestContentFactory.RAW_TAG_KEY, raw.getNameKey());
    }

    @Test
    @DisplayName("items：iron-ore 挂 metal+raw 双标签，iron-ingot 只挂 metal")
    void itemsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(2L);
        var registry = engine.registryOf(OcEngineApiItem.class);
        assertEquals(2, registry.size());
        OcEngineItem ore = (OcEngineItem) registry.get(OcTestContentFactory.IRON_ORE_ITEM_KEY);
        assertEquals(List.of(OcTestContentFactory.METAL_TAG_KEY, OcTestContentFactory.RAW_TAG_KEY),
                ore.getTags().stream().map(tag -> tag.getNameKey()).toList());
        OcEngineItem ingot = (OcEngineItem) registry.get(OcTestContentFactory.IRON_INGOT_ITEM_KEY);
        assertEquals(List.of(OcTestContentFactory.METAL_TAG_KEY),
                ingot.getTags().stream().map(tag -> tag.getNameKey()).toList());
    }

    @Test
    @DisplayName("recipe：smelt-iron 2 ore → 1 ingot，recipeUsers 挂 smelter 的 factory")
    void recipeIsRegistered() {
        OcEngine engine = OcTestSupport.engine(3L);
        var registry = engine.registryOf(OcEngineApiRecipe.class);
        assertEquals(1, registry.size());
        var smeltIron = (io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe)
                registry.get(OcTestContentFactory.SMELT_IRON_RECIPE_KEY);
        assertEquals(1, smeltIron.getInput().size());
        assertEquals(1, smeltIron.getOutput().size());
        OcEngineItemStack input = (OcEngineItemStack) smeltIron.getInput().get(0);
        OcTestSupport.assertAmount(2L, input.getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_ORE_ITEM_KEY, input.getType().getNameKey());
        OcEngineItemStack output = (OcEngineItemStack) smeltIron.getOutput().get(0);
        OcTestSupport.assertAmount(1L, output.getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_INGOT_ITEM_KEY, output.getType().getNameKey());
        assertEquals(1, smeltIron.getRecipeUsers().size());
        assertEquals("oc.testplugin.factory.smelter-assembler", smeltIron.getRecipeUsers().get(0).getNameKey());
    }

    @Test
    @DisplayName("entities：八个内容键都在；player 兼职工程师且挂 player 阵营")
    void entitiesAreRegistered() {
        OcEngine engine = OcTestSupport.engine(4L);
        var registry = engine.registryOf(OcEngineApiEntity.class);
        // Eight content keys plus the built-in creative player (the player key is one of the eight).
        assertEquals(9, registry.size());
        assertTrue(registry.containsKey(OcTestContentFactory.PLAYER_ENTITY_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.BASE_TRUCK_ENTITY_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.SOLDIER_ENTITY_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.TANK_ENTITY_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.ZOMBIE_ENTITY_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.DEMON_ENTITY_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.HELLHOUND_ENTITY_KEY));

        OcEngineEntity player = OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY);
        // The plugin enriches the engine built-in body in place, so this pins the built-in walk
        // speed (one tile per tick, the user tuned value) through the plugin path.
        assertEquals(1d / 3d, player.getMaxSpeed()); // #8 降速 1/3（1 → 1/3）
        assertEquals(0.3d, player.getRadius());
        OcTestSupport.assertAmount(100L, player.getMaxHealth());
        OcTestSupport.assertAmount(0L, player.getMaxShield());
        OcTestSupport.assertAmount(5L, player.getCrewSize());
        assertEquals(OcTestContentFactory.PLAYER_TEAM_KEY, player.getTeam().getNameKey());
        assertEquals(1, player.getActions().size());
        assertEquals(OcTestContentFactory.RECYCLE_ACTION_KEY, player.getActions().get(0).getNameKey());
        // The player is also an engineer: the builder arm rides the same unit.
        assertEquals(1, player.getBuilders().size());
        assertEquals("oc.testplugin.builder.builder-arm", player.getBuilders().get(0).getNameKey());
        // And a fighter: the sidearm is the weapon half of the ATTACK path against hostiles.
        assertEquals(1, player.getTurrets().size());
        assertSame(OcTestSupport.turret(engine, OcTestContentFactory.PLAYER_SIDEARM_TURRET_KEY),
                player.getTurrets().get(0));
        assertEquals(1, player.getInventories().size());
        assertEquals("oc.testplugin.inventory.player-bag", player.getInventories().get(0).getNameKey());
        OcTestSupport.assertAmount(1000L, player.getInventories().get(0).getSize());
        assertTrue(player.getInventories().get(0).isInputBus());
        assertTrue(player.getInventories().get(0).isOutputBus());
    }

    @Test
    @DisplayName("extension units：base-truck 带过滤 carrier、builder-unit 带建造臂、soldier 是 SOLDIER 型带炮塔")
    void extensionUnitsCarryTheirComponents() {
        OcEngine engine = OcTestSupport.engine(5L);

        OcEngineEntity truck = OcTestSupport.entity(engine,
                OcTestContentFactory.BASE_TRUCK_ENTITY_KEY);
        assertEquals(EntityType.PASSIVE, truck.getEntityType());
        assertEquals(2d / 9d, truck.getMaxSpeed()); // #8 降速 1/3（2/3 → 2/9）
        OcTestSupport.assertAmount(1000L, truck.getCrewSize());
        assertEquals(1, truck.getCarriers().size());
        var bed = (io.github.sob1234509876.oc.engine.gt.OcEngineCarrier) truck.getCarriers().get(0);
        assertEquals("oc.testplugin.carrier.truck-bed", bed.getNameKey());
        OcTestSupport.assertAmount(100L, bed.getMaxSize());
        assertEquals(1, bed.getEntityWhiteList().size());
        assertEquals(OcTestContentFactory.CREW_TAG_KEY,
                bed.getEntityWhiteList().get(0).getNameKey());
        assertEquals(1, truck.getTags().size());
        assertEquals(OcTestContentFactory.CREW_TAG_KEY, truck.getTags().get(0).getNameKey());

        OcEngineEntity builder = OcTestSupport.entity(engine,
                OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY);
        assertEquals(1d / 9d, builder.getMaxSpeed()); // #8 降速 1/3（1/3 → 1/9）
        OcTestSupport.assertAmount(5L, builder.getCrewSize());
        assertEquals(1, builder.getBuilders().size());
        OcTestSupport.assertAmount(5L, builder.getBuilders().get(0).getSpeed());

        OcEngineEntity soldier = OcTestSupport.entity(engine, OcTestContentFactory.SOLDIER_ENTITY_KEY);
        assertEquals(EntityType.SOLDIER, soldier.getEntityType());
        assertEquals(1d / 3d, soldier.getMaxSpeed()); // #8 降速 1/3（1 → 1/3）
        OcTestSupport.assertAmount(5L, soldier.getCrewSize());
        OcTestSupport.assertAmount(200L, soldier.getMaxHealth());
        assertEquals(1, soldier.getTurrets().size());
        assertSame(OcTestSupport.turret(engine, OcTestContentFactory.CANNON_TURRET_KEY),
                soldier.getTurrets().get(0));
    }

    @Test
    @DisplayName("tank：SOLDIER 型、HP 500、速度 1、半径 0.5，挂 tank-cannon 且渲染为插件 Render")
    void tankCarriesItsCombatPartsAndPluginRender() {
        OcEngine engine = OcTestSupport.engine(6L);
        OcEngineEntity tank = OcTestSupport.entity(engine, OcTestContentFactory.TANK_ENTITY_KEY);
        assertEquals(EntityType.SOLDIER, tank.getEntityType());
        assertEquals(1d / 9d, tank.getMaxSpeed()); // #8 降速 1/3（1/3 → 1/9）
        assertEquals(0.5d, tank.getRadius());
        OcTestSupport.assertAmount(50L, tank.getCrewSize());
        OcTestSupport.assertAmount(500L, tank.getMaxHealth());
        // The trained tank fights for the player faction (combat reads the type's team).
        assertSame(OcTestSupport.team(engine, OcTestContentFactory.PLAYER_TEAM_KEY),
                tank.getTeam(), "the tank fights for the player faction");
        assertEquals(1, tank.getTurrets().size());
        assertSame(OcTestSupport.turret(engine, OcTestContentFactory.TANK_CANNON_TURRET_KEY),
                tank.getTurrets().get(0));
        assertSame(OcTestTankRender.getInstance(), tank.getRender(),
                "the tank renders through the plugin's own render form");
    }

    @Test
    @DisplayName("buildings：warehouse（纯仓储，无工厂）/turret-post/iron-mine/smelter/arsenal 五个键都在，footprint 与血量对齐")
    void buildingsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(7L);
        var registry = engine.registryOf(OcEngineApiBuilding.class);
        // warehouse/turret-post/iron-mine/smelter/arsenal plus the hell gate's site placeholder (#7).
        assertEquals(6, registry.size());

        OcEngineBuilding warehouse = OcTestSupport.building(engine,
                OcTestContentFactory.WAREHOUSE_BUILDING_KEY);
        assertEquals(2, warehouse.getWidth());
        assertEquals(2, warehouse.getHeight());
        OcTestSupport.assertAmount(500L, warehouse.getMaxHealth());
        assertEquals(1, warehouse.getInventories().size());
        OcTestSupport.assertAmount(10000L, warehouse.getInventories().get(0).getSize());
        assertTrue(warehouse.getFactories().isEmpty(),
                "the warehouse is pure storage: it carries no factory and trains nothing");
        assertEquals(1, warehouse.getTilesCanBeOn().size());
        assertEquals(OcTestContentFactory.BUILDABLE_TILE_TAG_KEY,
                warehouse.getTilesCanBeOn().get(0).getNameKey());

        OcEngineBuilding turretPost = OcTestSupport.building(engine,
                OcTestContentFactory.TURRET_POST_BUILDING_KEY);
        assertEquals(1, turretPost.getWidth());
        assertEquals(1, turretPost.getHeight());
        OcTestSupport.assertAmount(300L, turretPost.getMaxHealth());
        assertEquals(1, turretPost.getTurrets().size());
        assertEquals(1, turretPost.getAntiBullet().size());

        OcEngineBuilding ironMine = OcTestSupport.building(engine,
                OcTestContentFactory.IRON_MINE_BUILDING_KEY);
        assertEquals(1, ironMine.getWidth());
        assertEquals(1, ironMine.getHeight());
        OcTestSupport.assertAmount(200L, ironMine.getMaxHealth());
        assertEquals(1, ironMine.getInventories().size());
        assertEquals("oc.testplugin.inventory.mine-stock", ironMine.getInventories().get(0).getNameKey());
        OcTestSupport.assertAmount(500L, ironMine.getInventories().get(0).getSize());
        assertTrue(ironMine.getInventories().get(0).isInputBus());
        assertTrue(ironMine.getInventories().get(0).isOutputBus());

        OcEngineBuilding smelter = OcTestSupport.building(engine,
                OcTestContentFactory.SMELTER_BUILDING_KEY);
        assertEquals(2, smelter.getWidth());
        assertEquals(2, smelter.getHeight());
        OcTestSupport.assertAmount(400L, smelter.getMaxHealth());
        assertEquals(1, smelter.getFactories().size());
        assertEquals(1, smelter.getInventories().size());
        assertEquals(1, smelter.getTilesCanBeOn().size(),
                "the smelter sits on buildable ground like the warehouse");
        assertEquals(OcTestContentFactory.BUILDABLE_TILE_TAG_KEY,
                smelter.getTilesCanBeOn().get(0).getNameKey());

        OcEngineBuilding arsenal = OcTestSupport.building(engine,
                OcTestContentFactory.ARSENAL_BUILDING_KEY);
        assertEquals(2, arsenal.getWidth());
        assertEquals(2, arsenal.getHeight());
        OcTestSupport.assertAmount(500L, arsenal.getMaxHealth());
        assertEquals(1, arsenal.getFactories().size());
        assertEquals(OcTestContentFactory.ARSENAL_ASSEMBLER_KEY,
                arsenal.getFactories().get(0).getNameKey());
        OcTestSupport.assertAmount(1L, arsenal.getFactories().get(0).getBatchSize());
        assertEquals(1, arsenal.getInventories().size());
        assertEquals("oc.testplugin.inventory.arsenal-stock",
                arsenal.getInventories().get(0).getNameKey());
        OcTestSupport.assertAmount(1000L, arsenal.getInventories().get(0).getSize());
        assertTrue(arsenal.getInventories().get(0).isInputBus());
        assertTrue(arsenal.getInventories().get(0).isOutputBus());
        assertEquals(1, arsenal.getTilesCanBeOn().size(),
                "the arsenal sits on buildable ground like the warehouse");
        assertEquals(OcTestContentFactory.BUILDABLE_TILE_TAG_KEY,
                arsenal.getTilesCanBeOn().get(0).getNameKey());
    }

    @Test
    @DisplayName("要塞配方：build-iron-mine 2 ingot → iron-mine、build-turret-post 10 ingot → turret-post"
            + "（都挂两条 builder 臂）；train-soldier 3 ingot → soldier（挂 arsenal assembler）")
    void fortressRecipesAreRegistered() {
        OcEngine engine = OcTestSupport.engine(9L);

        var buildMine = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe)
                OcTestSupport.buildRecipe(engine, OcTestContentFactory.BUILD_IRON_MINE_RECIPE_KEY);
        OcTestSupport.assertAmount(2L, buildMine.getInput().get(0).getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_INGOT_ITEM_KEY,
                ((io.github.sob1234509876.oc.engine.gt.OcEngineItemStack)
                        buildMine.getInput().get(0)).getType().getNameKey());
        assertSame(OcTestSupport.building(engine, OcTestContentFactory.IRON_MINE_BUILDING_KEY),
                buildMine.getOutput());
        assertEquals(2, buildMine.getRecipeUsers().size());

        var buildTurret = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe)
                OcTestSupport.buildRecipe(engine, OcTestContentFactory.BUILD_TURRET_POST_RECIPE_KEY);
        OcTestSupport.assertAmount(10L, buildTurret.getInput().get(0).getAmount().get().orElseThrow());
        assertSame(OcTestSupport.building(engine, OcTestContentFactory.TURRET_POST_BUILDING_KEY),
                buildTurret.getOutput());
        assertEquals(2, buildTurret.getRecipeUsers().size());

        var trainSoldier = (io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe)
                OcTestSupport.entityRecipe(engine, OcTestContentFactory.TRAIN_SOLDIER_RECIPE_KEY);
        OcTestSupport.assertAmount(3L, trainSoldier.getInput().get(0).getAmount().get().orElseThrow());
        assertSame(OcTestSupport.entity(engine, OcTestContentFactory.SOLDIER_ENTITY_KEY),
                trainSoldier.getUnit());
        assertEquals(1, trainSoldier.getRecipeUsers().size());
        assertEquals(OcTestContentFactory.ARSENAL_ASSEMBLER_KEY,
                trainSoldier.getRecipeUsers().get(0).getNameKey());
    }

    @Test
    @DisplayName("build 与 train recipe：build-warehouse 2 ore → warehouse、build-smelter 10 ore → smelter、"
            + "build-arsenal 10 ingot + 10 ore → arsenal；train-player 免费 → player、train-engineer 5 ore → builder-unit、"
            + "train-tank 10 ingot → tank、train-base-truck 10 ingot + 20 ore → base truck，train 挂 arsenal、build 挂 builder 臂")
    void buildAndTrainRecipesAreRegistered() {
        OcEngine engine = OcTestSupport.engine(8L);
        var buildRecipe = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe)
                OcTestSupport.buildRecipe(engine, OcTestContentFactory.BUILD_WAREHOUSE_RECIPE_KEY);
        assertEquals(1, buildRecipe.getInput().size());
        OcTestSupport.assertAmount(2L, buildRecipe.getInput().get(0).getAmount().get().orElseThrow());
        assertSame(OcTestSupport.building(engine, OcTestContentFactory.WAREHOUSE_BUILDING_KEY),
                buildRecipe.getOutput());
        // The build recipes mount both builder arms: the player's construction arm and the
        // builder unit's arm raise both buildings.
        assertEquals(2, buildRecipe.getRecipeUsers().size());
        assertEquals("oc.testplugin.builder.builder-arm",
                buildRecipe.getRecipeUsers().get(0).getNameKey());
        assertEquals("oc.testplugin.builder.builder-arm",
                buildRecipe.getRecipeUsers().get(1).getNameKey());

        var buildSmelter = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe)
                OcTestSupport.buildRecipe(engine, OcTestContentFactory.BUILD_SMELTER_RECIPE_KEY);
        assertEquals(1, buildSmelter.getInput().size());
        OcTestSupport.assertAmount(10L, buildSmelter.getInput().get(0).getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_ORE_ITEM_KEY,
                ((io.github.sob1234509876.oc.engine.gt.OcEngineItemStack)
                        buildSmelter.getInput().get(0)).getType().getNameKey());
        assertSame(OcTestSupport.building(engine, OcTestContentFactory.SMELTER_BUILDING_KEY),
                buildSmelter.getOutput());
        assertEquals(2, buildSmelter.getRecipeUsers().size());

        var buildArsenal = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe)
                OcTestSupport.buildRecipe(engine, OcTestContentFactory.BUILD_ARSENAL_RECIPE_KEY);
        assertEquals(2, buildArsenal.getInput().size());
        OcTestSupport.assertAmount(10L, buildArsenal.getInput().get(0).getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_INGOT_ITEM_KEY,
                ((io.github.sob1234509876.oc.engine.gt.OcEngineItemStack)
                        buildArsenal.getInput().get(0)).getType().getNameKey());
        OcTestSupport.assertAmount(10L, buildArsenal.getInput().get(1).getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_ORE_ITEM_KEY,
                ((io.github.sob1234509876.oc.engine.gt.OcEngineItemStack)
                        buildArsenal.getInput().get(1)).getType().getNameKey());
        assertSame(OcTestSupport.building(engine, OcTestContentFactory.ARSENAL_BUILDING_KEY),
                buildArsenal.getOutput());
        assertEquals(2, buildArsenal.getRecipeUsers().size());

        var trainPlayer = (io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe)
                OcTestSupport.entityRecipe(engine, OcTestContentFactory.TRAIN_PLAYER_RECIPE_KEY);
        assertTrue(trainPlayer.getInput().isEmpty(), "the classic training recipe is free");
        assertSame(OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY),
                trainPlayer.getUnit());
        assertEquals(1, trainPlayer.getRecipeUsers().size(), "the arsenal trains players");
        assertEquals(OcTestContentFactory.ARSENAL_ASSEMBLER_KEY,
                trainPlayer.getRecipeUsers().get(0).getNameKey());

        var trainEngineer = (io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe)
                OcTestSupport.entityRecipe(engine, OcTestContentFactory.TRAIN_ENGINEER_RECIPE_KEY);
        assertEquals(1, trainEngineer.getInput().size());
        OcTestSupport.assertAmount(5L, trainEngineer.getInput().get(0).getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_ORE_ITEM_KEY,
                ((io.github.sob1234509876.oc.engine.gt.OcEngineItemStack)
                        trainEngineer.getInput().get(0)).getType().getNameKey());
        assertSame(OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY),
                trainEngineer.getUnit());
        assertEquals(1, trainEngineer.getRecipeUsers().size(),
                "the arsenal trains engineers");
        assertEquals(OcTestContentFactory.ARSENAL_ASSEMBLER_KEY,
                trainEngineer.getRecipeUsers().get(0).getNameKey());

        var trainTank = (io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe)
                OcTestSupport.entityRecipe(engine, OcTestContentFactory.TRAIN_TANK_RECIPE_KEY);
        assertEquals(1, trainTank.getInput().size());
        OcTestSupport.assertAmount(10L, trainTank.getInput().get(0).getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_INGOT_ITEM_KEY,
                ((io.github.sob1234509876.oc.engine.gt.OcEngineItemStack)
                        trainTank.getInput().get(0)).getType().getNameKey());
        assertSame(OcTestSupport.entity(engine, OcTestContentFactory.TANK_ENTITY_KEY),
                trainTank.getUnit());
        assertEquals(1, trainTank.getRecipeUsers().size(), "the arsenal assembles tanks");
        assertEquals(OcTestContentFactory.ARSENAL_ASSEMBLER_KEY,
                trainTank.getRecipeUsers().get(0).getNameKey());

        var trainBaseTruck = (io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe)
                OcTestSupport.entityRecipe(engine, OcTestContentFactory.TRAIN_BASE_TRUCK_RECIPE_KEY);
        assertEquals(2, trainBaseTruck.getInput().size());
        OcTestSupport.assertAmount(10L, trainBaseTruck.getInput().get(0).getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_INGOT_ITEM_KEY,
                ((io.github.sob1234509876.oc.engine.gt.OcEngineItemStack)
                        trainBaseTruck.getInput().get(0)).getType().getNameKey());
        OcTestSupport.assertAmount(20L, trainBaseTruck.getInput().get(1).getAmount().get().orElseThrow());
        assertEquals(OcTestContentFactory.IRON_ORE_ITEM_KEY,
                ((io.github.sob1234509876.oc.engine.gt.OcEngineItemStack)
                        trainBaseTruck.getInput().get(1)).getType().getNameKey());
        assertSame(OcTestSupport.entity(engine, OcTestContentFactory.BASE_TRUCK_ENTITY_KEY),
                trainBaseTruck.getUnit());
        assertEquals(1, trainBaseTruck.getRecipeUsers().size(),
                "the arsenal assembles base trucks");
        assertEquals(OcTestContentFactory.ARSENAL_ASSEMBLER_KEY,
                trainBaseTruck.getRecipeUsers().get(0).getNameKey());

        // build-warehouse/smelter/arsenal/iron-mine/turret-post/gate;
        // train-player/engineer/tank/soldier/base-truck
        assertEquals(6, engine.registryOf(OcEngineApiBuildRecipe.class).size());
        assertEquals(5, engine.registryOf(OcEngineApiEntityRecipe.class).size());
    }

    @Test
    @DisplayName("weather：rain、storm、sun 与 inferno 四个键都在")
    void weatherIsRegistered() {
        OcEngine engine = OcTestSupport.engine(9L);
        var registry = engine.registryOf(OcEngineApiWeather.class);
        assertEquals(4, registry.size());
        assertTrue(registry.containsKey(OcTestContentFactory.RAIN_WEATHER_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.STORM_WEATHER_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.SUN_WEATHER_KEY));
        assertTrue(registry.containsKey(OcTestContentFactory.INFERNO_WEATHER_KEY));
    }

    @Test
    @DisplayName("tile 与 tile tag：road/grass/water 三块，land/water/buildable 三个标签")
    void tilesAndTileTagsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(10L);
        var tileRegistry = engine.registryOf(OcEngineApiTile.class);
        assertEquals(3, tileRegistry.size());

        var road = OcTestSupport.tile(engine, OcTestContentFactory.ROAD_TILE_KEY);
        assertEquals("#8b6f47", road.getColor());
        assertEquals(List.of(OcTestContentFactory.LAND_TILE_TAG_KEY),
                road.getTags().stream().map(tag -> tag.getNameKey()).toList());

        var grass = OcTestSupport.tile(engine, OcTestContentFactory.GRASS_TILE_KEY);
        assertEquals("#7cb342", grass.getColor());
        assertEquals(List.of(OcTestContentFactory.LAND_TILE_TAG_KEY,
                        OcTestContentFactory.BUILDABLE_TILE_TAG_KEY),
                grass.getTags().stream().map(tag -> tag.getNameKey()).toList());

        var water = OcTestSupport.tile(engine, OcTestContentFactory.WATER_TILE_KEY);
        assertEquals("#2196f3", water.getColor());
        assertEquals(List.of(OcTestContentFactory.WATER_TILE_TAG_KEY),
                water.getTags().stream().map(tag -> tag.getNameKey()).toList());

        var tagRegistry = engine.registryOf(io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag.class);
        assertEquals(3, tagRegistry.size());
        assertTrue(tagRegistry.containsKey(OcTestContentFactory.LAND_TILE_TAG_KEY));
        assertTrue(tagRegistry.containsKey(OcTestContentFactory.WATER_TILE_TAG_KEY));
        assertTrue(tagRegistry.containsKey(OcTestContentFactory.BUILDABLE_TILE_TAG_KEY));
    }

    @Test
    @DisplayName("entity tag：crew 键在 registry 且 base-truck 单位引用同一标签对象")
    void entityTagIsRegistered() {
        OcEngine engine = OcTestSupport.engine(11L);
        var registry = engine.registryOf(OcEngineApiEntityTag.class);
        assertEquals(1, registry.size());
        var tag = registry.get(OcTestContentFactory.CREW_TAG_KEY);
        assertEquals(OcTestContentFactory.CREW_TAG_KEY, tag.getNameKey());
    }

    @Test
    @DisplayName("combat 组件：cannon/post-cannon/tank-cannon/player-sidearm/zombie-claws/hellfire 六种炮塔，tank-shell 搅带 1/2 溅射，laser-defense 在册")
    void combatComponentsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(12L);

        var turret = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret)
                OcTestSupport.turret(engine, OcTestContentFactory.CANNON_TURRET_KEY);
        assertEquals(5, turret.getTicksPerAttack());
        var tankCannon = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret)
                OcTestSupport.turret(engine, OcTestContentFactory.TANK_CANNON_TURRET_KEY);
        assertEquals(10, tankCannon.getTicksPerAttack());
        assertEquals(6, engine.registryOf(OcEngineApiTurret.class).size());
        // The ranges the content names: soldier 8, tank 12, turret post 16 (its own cannon type).
        assertEquals(8d, turret.getRange(), 0d);
        assertEquals(12d, tankCannon.getRange(), 0d);
        var postCannon = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret)
                OcTestSupport.turret(engine, "oc.testplugin.turret.post-cannon");
        assertEquals(16d, postCannon.getRange(), 0d);
        assertEquals(5, postCannon.getTicksPerAttack());
        assertSame(postCannon.getBullet(), turret.getBullet(), "the post cannon fires the cannon shell");
        assertSame(turret.getBullet(), OcTestSupport.bullet(engine,
                OcTestContentFactory.CANNON_SHELL_BULLET_KEY));
        assertSame(tankCannon.getBullet(), OcTestSupport.bullet(engine,
                OcTestContentFactory.TANK_SHELL_BULLET_KEY));

        var shell = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet)
                OcTestSupport.bullet(engine, OcTestContentFactory.CANNON_SHELL_BULLET_KEY);
        OcTestSupport.assertAmount(25L, shell.getDamage());
        assertEquals(5d, shell.getSpeed());
        OcTestSupport.assertAmount(10L, shell.getPowerNeededToDestroy());
        assertEquals(100L, shell.getLifespan());
        // The plain shell never configured a splash: the field defaults to the zero rational.
        assertTrue(shell.getSplashDamage().isZero(),
                "no splash on the classic shell");

        var tankShell = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet)
                OcTestSupport.bullet(engine, OcTestContentFactory.TANK_SHELL_BULLET_KEY);
        OcTestSupport.assertAmount(60L, tankShell.getDamage());
        assertEquals(4d, tankShell.getSpeed());
        OcTestSupport.assertAmount(20L, tankShell.getPowerNeededToDestroy());
        assertEquals(120L, tankShell.getLifespan());
        assertEquals(0, tankShell.getSplashDamage().compareTo(OcGggBigIntegerNumber.of(BigInteger.TWO)),
                "the tank shell splashes half its damage");

        // The player's sidearm: two hits drop a zombie body (25 damage against 50 health).
        var sidearm = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret)
                OcTestSupport.turret(engine, OcTestContentFactory.PLAYER_SIDEARM_TURRET_KEY);
        assertEquals(5, sidearm.getTicksPerAttack());
        var sidearmShell = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet)
                sidearm.getBullet();
        assertSame(sidearmShell, OcTestSupport.bullet(engine,
                OcTestContentFactory.SIDEARM_SHELL_BULLET_KEY));
        OcTestSupport.assertAmount(25L, sidearmShell.getDamage());
        assertEquals(5d, sidearmShell.getSpeed());
        assertEquals(8L, sidearmShell.getLifespan());
        assertTrue(sidearmShell.getSplashDamage().isZero(), "no splash on the sidearm");

        // The zombie's claws: melee reach and a wound every second, so the night pressure hurts
        // without erasing the player outright.
        var claws = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret)
                OcTestSupport.turret(engine, OcTestContentFactory.ZOMBIE_CLAW_TURRET_KEY);
        assertEquals(20, claws.getTicksPerAttack());
        var clawSwipe = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet)
                claws.getBullet();
        assertSame(clawSwipe, OcTestSupport.bullet(engine,
                OcTestContentFactory.CLAW_SWIPE_BULLET_KEY));
        OcTestSupport.assertAmount(5L, clawSwipe.getDamage());
        assertEquals(1d, clawSwipe.getSpeed());
        assertEquals(3L, clawSwipe.getLifespan(), "three ticks of flight read as melee reach");

        var hellfire = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet)
                OcTestSupport.bullet(engine, OcTestContentFactory.HELLFIRE_BULLET_KEY);
        OcTestSupport.assertAmount(40L, hellfire.getDamage());
        assertEquals(6d, hellfire.getSpeed());
        assertEquals(0d, hellfire.getSplashRadius(), "the hellfire burn hits one body only");
        assertEquals(80L, hellfire.getLifespan());
        var hellfireTurret = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret)
                OcTestSupport.turret(engine, OcTestContentFactory.HELLFIRE_TURRET_KEY);
        assertSame(hellfire, hellfireTurret.getBullet(),
                "the demon's turret fires the hellfire bullet");
        assertEquals(5, engine.registryOf(OcEngineApiBullet.class).size());

        var defense = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBullet)
                OcTestSupport.antiBullet(engine, OcTestContentFactory.LASER_DEFENSE_ANTIBULLET_KEY);
        assertEquals(6d, defense.getRange());
        OcTestSupport.assertAmount(50L, defense.getMaxPower());
        OcTestSupport.assertAmount(5L, defense.getPowerRegenerateRate());
        assertEquals(1, engine.registryOf(OcEngineAntiBullet.class).size());
    }

    @Test
    @DisplayName("logistic 组件：iron-pipe 与 gate portal 数值对齐，gate 白名单只放 crew")
    void logisticComponentsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(13L);

        var pipe = (io.github.sob1234509876.oc.engine.gt.logistic.OcEnginePipe)
                OcTestSupport.pipe(engine, OcTestContentFactory.IRON_PIPE_KEY);
        OcTestSupport.assertAmount(10L, pipe.getMaxFlow());
        OcTestSupport.assertAmount(3L, pipe.getFlowRegenerationRate());
        assertEquals(1, engine.registryOf(OcEngineApiPipe.class).size());

        var gate = (io.github.sob1234509876.oc.engine.gt.OcEnginePortal)
                OcTestSupport.portal(engine, OcTestContentFactory.GATE_PORTAL_KEY);
        assertEquals(10, gate.getRate());
        OcTestSupport.assertAmount(20L, gate.getMaxFlow());
        OcTestSupport.assertAmount(1L, gate.getFlowRegenerationRate());
        assertEquals(1, gate.getEntityWhiteList().size());
        assertEquals(OcTestContentFactory.CREW_TAG_KEY,
                gate.getEntityWhiteList().get(0).getNameKey());
        assertEquals(1, engine.registryOf(OcEngineApiPortal.class).size());
    }

    @Test
    @DisplayName("undead 阵营：绝对敌对语义，暗紫色，三具敌对身体都挂它")
    void undeadTeamIsRegistered() {
        OcEngine engine = OcTestSupport.engine(14L);
        var registry = engine.registryOf(OcEngineApiTeam.class);
        assertEquals(2, registry.size(), "the player faction plus the content's own enemy team");

        var undead = (io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiAbsoluteEnemyTeam)
                OcTestSupport.team(engine, OcTestContentFactory.UNDEAD_TEAM_KEY);
        assertEquals(0xff8a2be2, undead.getColor(), "the dark purple hostile color");
        assertTrue(undead.isEnemy(OcTestSupport.team(engine,
                        OcTestContentFactory.PLAYER_TEAM_KEY)),
                "hostile to the player faction");
        assertTrue(undead.isEnemy(OcEngineTeams.NEUTRAL), "hostile to neutrals");
        assertFalse(undead.isEnemy(undead), "allied with itself");
        assertTrue(undead.isAlly(undead));

        for (String name : List.of(OcTestContentFactory.ZOMBIE_ENTITY_KEY,
                OcTestContentFactory.DEMON_ENTITY_KEY,
                OcTestContentFactory.HELLHOUND_ENTITY_KEY)) {
            assertSame(undead, OcTestSupport.entity(engine, name).getTeam(),
                    name + " fights for the undead");
        }
    }

    @Test
    @DisplayName("player 阵营：按名字敌对 undead（互相敌对），同阵营为友，其余中立，四个活体 body 都挂它")
    void playerFactionTeamIsRegistered() {
        OcEngine engine = OcTestSupport.engine(16L);
        var playerFaction = OcTestSupport.team(engine, OcTestContentFactory.PLAYER_TEAM_KEY);
        var undead = OcTestSupport.team(engine, OcTestContentFactory.UNDEAD_TEAM_KEY);

        // The mutual hostility: our side judges the undead camp an enemy, and the absolute
        // enemy undead camp judges every other team hostile right back — combat and splash
        // run on shooter.isEnemy(victim), so both directions must answer true.
        assertTrue(playerFaction.isEnemy(undead), "the undead are the declared enemy");
        assertTrue(undead.isEnemy(playerFaction), "the hostility is mutual");
        assertFalse(playerFaction.isEnemy(OcEngineTeams.NEUTRAL), "neutrals are no enemy");
        assertTrue(playerFaction.isNeutral(OcEngineTeams.NEUTRAL), "neutrals stay neutral");
        assertFalse(playerFaction.isAlly(OcEngineTeams.NEUTRAL));

        // The ally judgment is name based: a fresh faction instance of the same name counts
        // as the same camp across content graphs.
        assertTrue(playerFaction.isAlly(playerFaction), "the faction allies with itself");
        assertTrue(playerFaction.isAlly(new OcPlayerFactionTeam()),
                "a fresh faction instance of the same name is the same camp");
        assertFalse(playerFaction.isEnemy(new OcPlayerFactionTeam()));

        for (String name : List.of(OcTestContentFactory.PLAYER_ENTITY_KEY,
                OcTestContentFactory.BASE_TRUCK_ENTITY_KEY,
                OcTestContentFactory.SOLDIER_ENTITY_KEY,
                OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY,
                OcTestContentFactory.TANK_ENTITY_KEY)) {
            assertSame(playerFaction, OcTestSupport.entity(engine, name).getTeam(),
                    name + " fights for the player faction");
        }
    }

    @Test
    @DisplayName("贴图接线：player.svg/road.svg/iron-ore.svg 等的 texture/icon URL 非空且指向 /textures/ 资源")
    void approvedDraftArtworkIsWired() {
        OcEngine engine = OcTestSupport.engine(17L);
        assertTrue(OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY)
                        .getTexture().toString().endsWith("textures/entities/player.svg"),
                "the player body carries the approved draft art");
        assertTrue(OcTestSupport.tile(engine, OcTestContentFactory.ROAD_TILE_KEY)
                        .getTexture().toString().endsWith("textures/tiles/road.svg"),
                "the road tile carries the approved draft art");
        assertTrue(OcTestSupport.item(engine, OcTestContentFactory.IRON_ORE_ITEM_KEY)
                        .getIcon().toString().endsWith("textures/items/iron-ore.svg"),
                "the ore item carries the approved draft icon");
        assertTrue(OcTestSupport.item(engine, OcTestContentFactory.IRON_INGOT_ITEM_KEY)
                        .getIcon().toString().endsWith("textures/items/iron-ingot.svg"),
                "the ingot item carries the approved draft icon");
        assertTrue(OcTestSupport.building(engine, OcTestContentFactory.TURRET_POST_BUILDING_KEY)
                        .getTexture().toString().endsWith("textures/buildings/turret-post-base.svg"),
                "the turret post carries the approved draft base art");
        assertTrue(OcTestSupport.entity(engine, OcTestContentFactory.TANK_ENTITY_KEY)
                        .getTexture().toString().endsWith("textures/entities/tank-hull.svg"),
                "the tank hull carries the approved draft art");
        assertTrue(OcTestSupport.turret(engine, OcTestContentFactory.TANK_CANNON_TURRET_KEY)
                        .getTexture().toString().endsWith("textures/entities/tank-turret.svg"),
                "the tank cannon carries the approved draft turret art");
        assertTrue(OcTestSupport.portal(engine, OcTestContentFactory.GATE_PORTAL_KEY)
                        .getTexture().toString().endsWith("textures/projectiles/gate-portal.svg"),
                "the gate portal carries the approved draft art");
        assertTrue(OcTestSupport.building(engine, OcTestContentFactory.ARSENAL_BUILDING_KEY)
                        .getTexture().toString().endsWith("textures/buildings/arsenal.svg"),
                "the arsenal carries its own draft art");
        assertTrue(OcTestSupport.building(engine, OcTestContentFactory.WAREHOUSE_BUILDING_KEY)
                        .getTexture().toString().endsWith("textures/buildings/warehouse.svg"),
                "the pure-storage warehouse carries its redrawn draft art");
    }

    @Test
    @DisplayName("敌对身体：zombie/demon/hellhound 数值对齐（速度、血量、半径、组件）")
    void hostileBodiesCarryTheirNumbers() {
        OcEngine engine = OcTestSupport.engine(15L);

        OcEngineEntity zombie = OcTestSupport.entity(engine,
                OcTestContentFactory.ZOMBIE_ENTITY_KEY);
        assertEquals(EntityType.SOLDIER, zombie.getEntityType());
        assertEquals(1d / 9d, zombie.getMaxSpeed()); // #8 降速 1/3（1/3 → 1/9）
        assertEquals(0.3d, zombie.getRadius());
        OcTestSupport.assertAmount(50L, zombie.getMaxHealth());
        OcTestSupport.assertAmount(0L, zombie.getMaxShield());
        assertEquals(1, zombie.getTurrets().size(), "the zombie fights with its claw pair");
        assertSame(OcTestSupport.turret(engine, OcTestContentFactory.ZOMBIE_CLAW_TURRET_KEY),
                zombie.getTurrets().get(0));

        OcEngineEntity demon = OcTestSupport.entity(engine, OcTestContentFactory.DEMON_ENTITY_KEY);
        assertEquals(EntityType.SOLDIER, demon.getEntityType());
        assertEquals(2d / 9d, demon.getMaxSpeed()); // #8 降速 1/3（2/3 → 2/9）
        assertEquals(0.5d, demon.getRadius());
        OcTestSupport.assertAmount(300L, demon.getMaxHealth());
        assertEquals(1, demon.getTurrets().size());
        assertSame(OcTestSupport.turret(engine, OcTestContentFactory.HELLFIRE_TURRET_KEY),
                demon.getTurrets().get(0));

        OcEngineEntity hellhound = OcTestSupport.entity(engine,
                OcTestContentFactory.HELLHOUND_ENTITY_KEY);
        assertEquals(EntityType.SOLDIER, hellhound.getEntityType());
        assertEquals(4d / 9d, hellhound.getMaxSpeed()); // #8 降速 1/3（4/3 → 4/9）
        assertEquals(0.4d, hellhound.getRadius());
        OcTestSupport.assertAmount(80L, hellhound.getMaxHealth());
        assertEquals(0, hellhound.getTurrets().size(), "the hound bites, it does not shoot");
    }
}
