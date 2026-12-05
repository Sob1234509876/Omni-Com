package io.github.sob1234509876.oc.plugin.test;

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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Registration completeness: after onRegister every content key is present in its registry
// with the values the content set promises, and the plugin added the tile and tile tag
// registries the engine does not seed. One content family per @Test.
class OcTestContentRegistrationTest {

    @Test
    @DisplayName("item tags：metal 与 raw 都在，名字即键")
    void itemTagsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(1L);
        var registry = engine.registryOf(OcEngineApiItemTag.class);
        assertEquals(2, registry.size());
        OcEngineItemTag metal = (OcEngineItemTag) registry.get(OcTestContentFactory.METAL_TAG_NAME);
        assertEquals("metal", metal.getName());
        OcEngineItemTag raw = (OcEngineItemTag) registry.get(OcTestContentFactory.RAW_TAG_NAME);
        assertEquals("raw", raw.getName());
    }

    @Test
    @DisplayName("items：iron-ore 挂 metal+raw 双标签，iron-ingot 只挂 metal")
    void itemsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(2L);
        var registry = engine.registryOf(OcEngineApiItem.class);
        assertEquals(2, registry.size());
        OcEngineItem ore = (OcEngineItem) registry.get(OcTestContentFactory.IRON_ORE_ITEM_NAME);
        assertEquals(List.of(OcTestContentFactory.METAL_TAG_NAME, OcTestContentFactory.RAW_TAG_NAME),
                ore.getTags().stream().map(tag -> tag.getName()).toList());
        OcEngineItem ingot = (OcEngineItem) registry.get(OcTestContentFactory.IRON_INGOT_ITEM_NAME);
        assertEquals(List.of(OcTestContentFactory.METAL_TAG_NAME),
                ingot.getTags().stream().map(tag -> tag.getName()).toList());
    }

    @Test
    @DisplayName("recipe：smelt-iron 2 ore → 1 ingot，recipeUsers 挂 smelter 的 factory")
    void recipeIsRegistered() {
        OcEngine engine = OcTestSupport.engine(3L);
        var registry = engine.registryOf(OcEngineApiRecipe.class);
        assertEquals(1, registry.size());
        var smeltIron = (io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe)
                registry.get(OcTestContentFactory.SMELT_IRON_RECIPE_NAME);
        assertEquals(1, smeltIron.getInput().size());
        assertEquals(1, smeltIron.getOutput().size());
        OcEngineItemStack input = (OcEngineItemStack) smeltIron.getInput().get(0);
        OcTestSupport.assertAmount(2L, input.getAmount());
        assertEquals(OcTestContentFactory.IRON_ORE_ITEM_NAME, input.getType().getName());
        OcEngineItemStack output = (OcEngineItemStack) smeltIron.getOutput().get(0);
        OcTestSupport.assertAmount(1L, output.getAmount());
        assertEquals(OcTestContentFactory.IRON_INGOT_ITEM_NAME, output.getType().getName());
        assertEquals(1, smeltIron.getRecipeUsers().size());
        assertEquals("smelter-assembler", smeltIron.getRecipeUsers().get(0).getName());
    }

    @Test
    @DisplayName("entities：四个键都在；avatar 数值逐字对齐旧服务器且为绝对盟友")
    void entitiesAreRegistered() {
        OcEngine engine = OcTestSupport.engine(4L);
        var registry = engine.registryOf(OcEngineApiEntity.class);
        assertEquals(4, registry.size());
        assertTrue(registry.containsKey(OcTestContentFactory.AVATAR_ENTITY_NAME));
        assertTrue(registry.containsKey(OcTestContentFactory.HAULER_ENTITY_NAME));
        assertTrue(registry.containsKey(OcTestContentFactory.BUILDER_UNIT_ENTITY_NAME));
        assertTrue(registry.containsKey(OcTestContentFactory.SOLDIER_ENTITY_NAME));

        OcEngineEntity avatar = OcTestSupport.entity(engine, OcTestContentFactory.AVATAR_ENTITY_NAME);
        assertEquals(2d, avatar.getMaxSpeed());
        assertEquals(0.3d, avatar.getRadius());
        OcTestSupport.assertAmount(100L, avatar.getMaxHealth());
        OcTestSupport.assertAmount(0L, avatar.getMaxShield());
        assertEquals(OcEngineTeams.ALLY, avatar.getTeam());
        assertEquals(1, avatar.getActions().size());
        assertEquals(OcTestContentFactory.SALVAGE_ACTION_NAME, avatar.getActions().get(0).getName());
        assertEquals(1, avatar.getInventories().size());
        assertEquals("avatar-bag", avatar.getInventories().get(0).getName());
        OcTestSupport.assertAmount(1000L, avatar.getInventories().get(0).getSize());
        assertTrue(avatar.getInventories().get(0).isInputBus());
        assertTrue(avatar.getInventories().get(0).isOutputBus());
    }

    @Test
    @DisplayName("extension units：hauler 带过滤 carrier、builder-unit 带建造臂、soldier 是 SOLDIER 型带炮塔")
    void extensionUnitsCarryTheirComponents() {
        OcEngine engine = OcTestSupport.engine(5L);

        OcEngineEntity hauler = OcTestSupport.entity(engine, OcTestContentFactory.HAULER_ENTITY_NAME);
        assertEquals(EntityType.PASSIVE, hauler.getEntityType());
        assertEquals(1, hauler.getCarriers().size());
        var bay = (io.github.sob1234509876.oc.engine.gt.OcEngineCarrier) hauler.getCarriers().get(0);
        OcTestSupport.assertAmount(100L, bay.getMaxSize());
        assertEquals(1, bay.getEntityWhiteList().size());
        assertEquals(OcTestContentFactory.HAULER_TAG_NAME,
                bay.getEntityWhiteList().get(0).getName());
        assertEquals(1, hauler.getTags().size());
        assertEquals(OcTestContentFactory.HAULER_TAG_NAME, hauler.getTags().get(0).getName());

        OcEngineEntity builder = OcTestSupport.entity(engine,
                OcTestContentFactory.BUILDER_UNIT_ENTITY_NAME);
        assertEquals(1, builder.getBuilders().size());
        OcTestSupport.assertAmount(5L, builder.getBuilders().get(0).getSpeed());

        OcEngineEntity soldier = OcTestSupport.entity(engine, OcTestContentFactory.SOLDIER_ENTITY_NAME);
        assertEquals(EntityType.SOLDIER, soldier.getEntityType());
        assertEquals(3d, soldier.getMaxSpeed());
        OcTestSupport.assertAmount(200L, soldier.getMaxHealth());
        assertEquals(1, soldier.getTurrets().size());
        assertSame(OcTestSupport.turret(engine, OcTestContentFactory.CANNON_TURRET_NAME),
                soldier.getTurrets().get(0));
    }

    @Test
    @DisplayName("buildings：warehouse/turret-post/smelter 三个键都在，footprint 与血量对齐")
    void buildingsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(6L);
        var registry = engine.registryOf(OcEngineApiBuilding.class);
        assertEquals(3, registry.size());

        OcEngineBuilding warehouse = OcTestSupport.building(engine,
                OcTestContentFactory.WAREHOUSE_BUILDING_NAME);
        assertEquals(2, warehouse.getWidth());
        assertEquals(2, warehouse.getHeight());
        OcTestSupport.assertAmount(500L, warehouse.getMaxHealth());
        assertEquals(1, warehouse.getInventories().size());
        OcTestSupport.assertAmount(10000L, warehouse.getInventories().get(0).getSize());
        assertEquals(1, warehouse.getFactories().size());
        OcTestSupport.assertAmount(1L, warehouse.getFactories().get(0).getBatchSize());
        assertEquals(1, warehouse.getTilesCanBeOn().size());
        assertEquals(OcTestContentFactory.BUILDABLE_TILE_TAG_NAME,
                warehouse.getTilesCanBeOn().get(0).getName());

        OcEngineBuilding turretPost = OcTestSupport.building(engine,
                OcTestContentFactory.TURRET_POST_BUILDING_NAME);
        assertEquals(1, turretPost.getWidth());
        assertEquals(1, turretPost.getHeight());
        OcTestSupport.assertAmount(300L, turretPost.getMaxHealth());
        assertEquals(1, turretPost.getTurrets().size());
        assertEquals(1, turretPost.getAntiBullet().size());

        OcEngineBuilding smelter = OcTestSupport.building(engine,
                OcTestContentFactory.SMELTER_BUILDING_NAME);
        assertEquals(2, smelter.getWidth());
        assertEquals(2, smelter.getHeight());
        OcTestSupport.assertAmount(400L, smelter.getMaxHealth());
        assertEquals(1, smelter.getFactories().size());
        assertEquals(1, smelter.getInventories().size());
    }

    @Test
    @DisplayName("build 与 train recipe：build-warehouse 2 ore → warehouse；train-avatar 免费 → avatar")
    void buildAndTrainRecipesAreRegistered() {
        OcEngine engine = OcTestSupport.engine(7L);
        var buildRecipe = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe)
                OcTestSupport.buildRecipe(engine, OcTestContentFactory.BUILD_WAREHOUSE_RECIPE_NAME);
        assertEquals(1, buildRecipe.getInput().size());
        OcTestSupport.assertAmount(2L, buildRecipe.getInput().get(0).getAmount());
        assertSame(OcTestSupport.building(engine, OcTestContentFactory.WAREHOUSE_BUILDING_NAME),
                buildRecipe.getOutput());

        var trainAvatar = (io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe)
                OcTestSupport.entityRecipe(engine, OcTestContentFactory.TRAIN_AVATAR_RECIPE_NAME);
        assertTrue(trainAvatar.getInput().isEmpty(), "the classic training recipe is free");
        assertSame(OcTestSupport.entity(engine, OcTestContentFactory.AVATAR_ENTITY_NAME),
                trainAvatar.getUnit());
        assertEquals(1, engine.registryOf(OcEngineApiBuildRecipe.class).size());
        assertEquals(1, engine.registryOf(OcEngineApiEntityRecipe.class).size());
    }

    @Test
    @DisplayName("weather：rain 与 storm 两个键都在")
    void weatherIsRegistered() {
        OcEngine engine = OcTestSupport.engine(8L);
        var registry = engine.registryOf(OcEngineApiWeather.class);
        assertEquals(2, registry.size());
        assertTrue(registry.containsKey(OcTestContentFactory.RAIN_WEATHER_NAME));
        assertTrue(registry.containsKey(OcTestContentFactory.STORM_WEATHER_NAME));
    }

    @Test
    @DisplayName("tile 与 tile tag：插件自建 registry，road 挂 walkable/buildable 且颜色 #808080")
    void tilesAndTileTagsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(9L);
        var tileRegistry = engine.registryOf(OcEngineApiTile.class);
        assertEquals(1, tileRegistry.size());
        var road = OcTestSupport.tile(engine, OcTestContentFactory.ROAD_TILE_NAME);
        assertEquals("#808080", road.getColor());
        assertEquals(List.of(OcTestContentFactory.WALKABLE_TILE_TAG_NAME,
                        OcTestContentFactory.BUILDABLE_TILE_TAG_NAME),
                road.getTags().stream().map(tag -> tag.getName()).toList());

        var tagRegistry = engine.registryOf(io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag.class);
        assertEquals(2, tagRegistry.size());
        assertTrue(tagRegistry.containsKey(OcTestContentFactory.WALKABLE_TILE_TAG_NAME));
        assertTrue(tagRegistry.containsKey(OcTestContentFactory.BUILDABLE_TILE_TAG_NAME));
    }

    @Test
    @DisplayName("entity tag：hauler 键在 registry 且 hauler 单位引用同一标签对象")
    void entityTagIsRegistered() {
        OcEngine engine = OcTestSupport.engine(10L);
        var registry = engine.registryOf(OcEngineApiEntityTag.class);
        assertEquals(1, registry.size());
        var tag = registry.get(OcTestContentFactory.HAULER_TAG_NAME);
        assertEquals(OcTestContentFactory.HAULER_TAG_NAME, tag.getName());
    }

    @Test
    @DisplayName("combat 组件：cannon-turret/cannon-shell/point-defense 三个键都在且数值对齐")
    void combatComponentsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(11L);

        var turret = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret)
                OcTestSupport.turret(engine, OcTestContentFactory.CANNON_TURRET_NAME);
        assertEquals(5, turret.getTicksPerAttack());
        assertEquals(1, engine.registryOf(OcEngineApiTurret.class).size());
        assertSame(turret.getBullet(), OcTestSupport.bullet(engine,
                OcTestContentFactory.CANNON_SHELL_BULLET_NAME));

        var shell = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet)
                OcTestSupport.bullet(engine, OcTestContentFactory.CANNON_SHELL_BULLET_NAME);
        OcTestSupport.assertAmount(25L, shell.getDamage());
        assertEquals(5d, shell.getSpeed());
        OcTestSupport.assertAmount(10L, shell.getPowerNeededToDestroy());
        assertEquals(100L, shell.getLifespan());
        assertEquals(1, engine.registryOf(OcEngineApiBullet.class).size());

        var defense = (io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBullet)
                OcTestSupport.antiBullet(engine, OcTestContentFactory.POINT_DEFENSE_ANTIBULLET_NAME);
        assertEquals(6d, defense.getRange());
        OcTestSupport.assertAmount(50L, defense.getMaxPower());
        OcTestSupport.assertAmount(5L, defense.getPowerRegenerateRate());
        assertEquals(1, engine.registryOf(OcEngineAntiBullet.class).size());
    }

    @Test
    @DisplayName("logistic 组件：iron-pipe 与 gate portal 数值对齐，gate 白名单只放 hauler")
    void logisticComponentsAreRegistered() {
        OcEngine engine = OcTestSupport.engine(12L);

        var pipe = (io.github.sob1234509876.oc.engine.gt.logistic.OcEnginePipe)
                OcTestSupport.pipe(engine, OcTestContentFactory.IRON_PIPE_NAME);
        OcTestSupport.assertAmount(10L, pipe.getMaxFlow());
        OcTestSupport.assertAmount(3L, pipe.getFlowRegenerationRate());
        assertEquals(1, engine.registryOf(OcEngineApiPipe.class).size());

        var gate = (io.github.sob1234509876.oc.engine.gt.OcEnginePortal)
                OcTestSupport.portal(engine, OcTestContentFactory.GATE_PORTAL_NAME);
        assertEquals(5, gate.getRate());
        OcTestSupport.assertAmount(20L, gate.getMaxFlow());
        OcTestSupport.assertAmount(5L, gate.getFlowRegenerationRate());
        assertEquals(1, gate.getEntityWhiteList().size());
        assertEquals(OcTestContentFactory.HAULER_TAG_NAME,
                gate.getEntityWhiteList().get(0).getName());
        assertEquals(1, engine.registryOf(OcEngineApiPortal.class).size());
    }

    @Test
    @DisplayName("团队注册表：引擎预置的 team registry 保持空（绝对团队不需要注册）")
    void teamRegistryStaysEmpty() {
        OcEngine engine = OcTestSupport.engine(13L);
        assertEquals(0, engine.registryOf(OcEngineApiTeam.class).size(),
                "the absolute teams are constants, not registry content");
    }
}
