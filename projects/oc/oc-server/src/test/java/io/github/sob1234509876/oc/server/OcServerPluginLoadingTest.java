package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEnginePlugin;
import io.github.sob1234509876.oc.engine.OcEnginePlugins;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiWeather;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The plugin seam from the server side: a content plugin loads from the test classpath directory
// through the real OcEnginePlugins path (load and install), registers its content into the engine
// registries, and an engine without plugins degrades gracefully — the engine service stages no
// player and keeps serving terrain. The loaded content set itself (2 tags, 2 items, 1 recipe,
// 1 entity, 1 building, 1 build recipe, 1 entity recipe, 1 weather) mirrors the former server
// default content contract.
class OcServerPluginLoadingTest {

    @Test
    @DisplayName("load 从测试类路径目录装载插件，onRegister 按契约登记完整内容集")
    void loadsPluginFromClassDirectoryAndRegistersContent() {
        var engine = new OcEngine(42L);
        engine.init();

        var plugin = OcEnginePlugins.load(OcServerTestSupport.testClassesDirectory(), List.of(),
                OcServerTestContent.PLUGIN_CLASS);

        assertEquals(OcServerTestContent.PLUGIN_NAME, plugin.getName());
        plugin.onRegister(engine);

        assertClassicContentSet(engine, plugin);
    }

    @Test
    @DisplayName("install 把插件注册为 Spring 单例并登记内容（AnnotationConfigApplicationContext）")
    void installRegistersSpringSingletonAndContent() {
        var engine = new OcEngine(42L);
        engine.init();

        try (var context = new AnnotationConfigApplicationContext()) {
            context.refresh();

            OcEnginePlugins.install(engine, context, OcServerTestSupport.testClassesDirectory(),
                    List.of(), OcServerTestContent.PLUGIN_CLASS);

            assertNotNull(context.getBean(OcServerTestContent.PLUGIN_NAME));
            assertInstanceOf(OcEnginePlugin.class, context.getBean(OcServerTestContent.PLUGIN_NAME));
            assertClassicContentSet(engine, plugin(context.getBean(OcServerTestContent.PLUGIN_NAME)));
        }
    }

    @Test
    @DisplayName("无插件时开局基地照常生成：player/warehouse 是引擎内置内容，地形读取仍工作")
    void openingBaseSpawnsFromBuiltinsWithoutPlugins() {
        var fx = OcServerTestSupport.bareFixture();
        var player = newPlayer();

        fx.engineService.stageOpeningBase(player);
        fx.engine.tick();

        // The built-in player spawned and was claimed for the player.
        assertEquals(1, fx.engineService.getEntityOwners().size());
        assertEquals(OcServerTestSupport.PLAYER,
                fx.engineService.getEntityOwners().values().iterator().next());
        assertTrue(fx.engineService.getOpeningBaseStaging().isEmpty(),
                "the staging marker clears after the task ran");
        // The terrain pipeline still works without any content plugin.
        assertNotNull(fx.engineService.chunkView(0L, 0L, 0L));
        assertEquals(6, fx.engineService.chunkView(0L, 0L, 0L).getPalette().size());
    }

    @Test
    @DisplayName("有插件时开局基地生成 player 并登记属主；health/shield 为十进制字符串")
    void openingBaseSpawnsPluginAvatarWithDecimalQuantities() {
        var fx = OcServerTestSupport.fixture();
        var player = newPlayer();

        fx.engineService.stageOpeningBase(player);
        fx.engine.tick();

        assertEquals(1, fx.engineService.getEntityOwners().size());
        assertEquals(OcServerTestSupport.PLAYER,
                fx.engineService.getEntityOwners().values().iterator().next());

        fx.dirtyTracker.afterTick(fx.engine);
        // The warehouse rides the same dirty map as the player entity, so the entity payload is
        // picked out by type instead of taken as the first value.
        var entity = fx.dirtyTracker.drainDirty().values().stream()
                .filter(io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity.class::isInstance)
                .map(io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity.class::cast)
                .findFirst().orElseThrow();
        assertEquals(OcServerTestContent.PLAYER_ENTITY_KEY, entity.getTypeName());
        assertTrue(entity.getHealth().matches("\\d+"), "health must be a decimal string: "
                + entity.getHealth());
        assertTrue(entity.getShield().matches("\\d+"), "shield must be a decimal string: "
                + entity.getShield());
        assertEquals("100", entity.getHealth());
        assertEquals("0", entity.getShield());
    }

    // A fresh player record the staging call mutates (flag flip) without any persistence.
    private io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer newPlayer() {
        var player = new io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer();
        player.setId(OcServerTestSupport.PLAYER);
        return player;
    }

    // The former default content contract, now asserted against plugin-registered registries.
    private void assertClassicContentSet(OcEngine engine, OcEnginePlugin plugin) {
        assertEquals(OcServerTestContent.PLUGIN_NAME, plugin.getName());

        var itemTags = engine.registryOf(OcEngineApiItemTag.class);
        assertEquals(2, itemTags.size());
        assertTrue(itemTags.containsKey("oc.servertest.item-tag.metal"));
        assertTrue(itemTags.containsKey("oc.servertest.item-tag.raw"));

        var items = engine.registryOf(OcEngineApiItem.class);
        assertEquals(2, items.size());
        assertTrue(items.containsKey(OcEngine.IRON_ORE_ITEM_KEY));
        assertTrue(items.containsKey(OcEngine.IRON_INGOT_ITEM_KEY));

        assertEquals(1, engine.registryOf(OcEngineApiRecipe.class).size());
        assertTrue(engine.registryOf(OcEngineApiRecipe.class).containsKey(OcServerTestContent.SMELT_IRON_RECIPE_KEY));

        var player = (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class)
                .get(OcServerTestContent.PLAYER_ENTITY_KEY);
        assertNotNull(player);
        assertEquals(1, player.getInventories().size());
        assertEquals(0L, player.getCreationTime());
        assertEquals(OcEngineTeams.ALLY, player.getTeam(),
                "the player is the player's own unit: absolute ally");

        var warehouseType = engine.registryOf(OcEngineApiBuilding.class)
                .get(OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        assertNotNull(warehouseType);

        var buildRecipe = (OcEngineBuildRecipe) engine.registryOf(OcEngineApiBuildRecipe.class)
                .get(OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY);
        assertNotNull(buildRecipe);
        assertEquals(OcServerTestContent.WAREHOUSE_BUILDING_KEY, buildRecipe.getOutput().getNameKey());

        var entityRecipe = (OcEngineEntityRecipe) engine.registryOf(OcEngineApiEntityRecipe.class)
                .get(OcServerTestContent.PLAYER_RECIPE_KEY);
        assertNotNull(entityRecipe);
        assertEquals(OcServerTestContent.PLAYER_ENTITY_KEY, entityRecipe.getUnit().getNameKey());

        assertTrue(engine.registryOf(OcEngineApiWeather.class).containsKey("oc.servertest.weather.rain"));
    }

    private OcEnginePlugin plugin(Object bean) {
        return (OcEnginePlugin) bean;
    }

}
