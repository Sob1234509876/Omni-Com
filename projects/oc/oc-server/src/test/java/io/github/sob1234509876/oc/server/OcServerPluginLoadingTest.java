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
// avatar and keeps serving terrain. The loaded content set itself (2 tags, 2 items, 1 recipe,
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
    @DisplayName("无插件时 ensureAvatar 优雅跳过：不生成、不报错、供应标记清空")
    void ensureAvatarSkipsGracefullyWithoutPlugins() {
        var fx = OcServerTestSupport.bareFixture();

        fx.engineService.ensureAvatar(OcServerTestSupport.PLAYER);
        fx.engine.tick();

        assertTrue(fx.engineService.getEntityOwners().isEmpty());
        assertTrue(fx.engineService.getAvatarProvisioning().isEmpty());
        // The terrain pipeline still works without any content plugin.
        assertNotNull(fx.engineService.chunkView(0L, 0L, 0L));
        assertEquals(6, fx.engineService.chunkView(0L, 0L, 0L).getPalette().size());
    }

    @Test
    @DisplayName("有插件时 ensureAvatar 生成 avatar 并登记属主；health/shield 为十进制字符串")
    void ensureAvatarSpawnsPluginAvatarWithDecimalQuantities() {
        var fx = OcServerTestSupport.fixture();

        fx.engineService.ensureAvatar(OcServerTestSupport.PLAYER);
        fx.engine.tick();

        assertEquals(1, fx.engineService.getEntityOwners().size());
        assertEquals(OcServerTestSupport.PLAYER,
                fx.engineService.getEntityOwners().values().iterator().next());

        fx.dirtyTracker.afterTick(fx.engine);
        var payload = fx.dirtyTracker.drainDirty().values().iterator().next();
        var entity = assertInstanceOf(io.github.sob1234509876.oc.server.api.entity.OcApiEntity.class, payload);
        assertEquals("avatar", entity.getTypeName());
        assertTrue(entity.getHealth().matches("\\d+"), "health must be a decimal string: "
                + entity.getHealth());
        assertTrue(entity.getShield().matches("\\d+"), "shield must be a decimal string: "
                + entity.getShield());
        assertEquals("100", entity.getHealth());
        assertEquals("0", entity.getShield());
    }

    // The former default content contract, now asserted against plugin-registered registries.
    private void assertClassicContentSet(OcEngine engine, OcEnginePlugin plugin) {
        assertEquals(OcServerTestContent.PLUGIN_NAME, plugin.getName());

        var itemTags = engine.registryOf(OcEngineApiItemTag.class);
        assertEquals(2, itemTags.size());
        assertTrue(itemTags.containsKey("metal"));
        assertTrue(itemTags.containsKey("raw"));

        var items = engine.registryOf(OcEngineApiItem.class);
        assertEquals(2, items.size());
        assertTrue(items.containsKey("iron-ore"));
        assertTrue(items.containsKey("iron-ingot"));

        assertEquals(1, engine.registryOf(OcEngineApiRecipe.class).size());
        assertTrue(engine.registryOf(OcEngineApiRecipe.class).containsKey("smelt-iron"));

        var avatar = (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class)
                .get(OcServerTestContent.AVATAR_ENTITY_NAME);
        assertNotNull(avatar);
        assertEquals(1, avatar.getInventories().size());
        assertEquals(0L, avatar.getCreationTime());
        assertEquals(OcEngineTeams.ALLY, avatar.getTeam(),
                "the avatar is the player's own unit: absolute ally");

        var warehouseType = engine.registryOf(OcEngineApiBuilding.class)
                .get(OcServerTestContent.WAREHOUSE_BUILDING_NAME);
        assertNotNull(warehouseType);

        var buildRecipe = (OcEngineBuildRecipe) engine.registryOf(OcEngineApiBuildRecipe.class)
                .get("build-warehouse");
        assertNotNull(buildRecipe);
        assertEquals("warehouse", buildRecipe.getOutput().getName());

        var entityRecipe = (OcEngineEntityRecipe) engine.registryOf(OcEngineApiEntityRecipe.class)
                .get(OcServerTestContent.AVATAR_RECIPE_NAME);
        assertNotNull(entityRecipe);
        assertEquals("avatar", entityRecipe.getUnit().getName());

        assertTrue(engine.registryOf(OcEngineApiWeather.class).containsKey("rain"));
    }

    private OcEnginePlugin plugin(Object bean) {
        return (OcEnginePlugin) bean;
    }

}
