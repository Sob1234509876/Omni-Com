package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The plugin's language packs: OcTestContentFactory registers zh-CN and en-US ResourceBundles
// loaded from the plugin's own lang/testplugin_<locale>.properties files, covering every plugin
// key plus the oc.engine.* built-ins (the en-US pack replaces the engine built-in one wholesale,
// so it must carry the engine keys to keep them resolvable). One behaviour group per @Test.
class OcTestContentI18nTest {

    @Test
    @DisplayName("工厂注册 zh-CN 与 en-US 两个语言包，键为语言代码")
    void factoryRegistersBothLanguagePacks() {
        OcEngine engine = OcTestSupport.engine(1L);

        assertTrue(engine.i18nRegistry().byLanguage("zh-CN").isPresent());
        assertTrue(engine.i18nRegistry().byLanguage("en-US").isPresent());
        assertFalse(engine.i18nRegistry().byLanguage("fr-FR").isPresent());
    }

    @Test
    @DisplayName("zh-CN 包覆盖插件全部键，并携带 oc.engine.* 内置键的中文翻译")
    void zhCnPackCoversPluginAndEngineKeys() {
        OcEngine engine = OcTestSupport.engine(2L);
        var merged = engine.i18nRegistry().mergedBundle("zh-CN");

        // Plugin content keys, Chinese copy.
        assertEquals("丧尸", merged.getProperty(OcTestContentFactory.ZOMBIE_ENTITY_KEY));
        assertEquals("熔炉", merged.getProperty(OcTestContentFactory.SMELTER_BUILDING_KEY));
        assertEquals("熔炼铁锭", merged.getProperty(OcTestContentFactory.SMELT_IRON_RECIPE_KEY));
        // The production-loop recipes read Chinese too: train the engineer, train the tank,
        // build the smelter.
        assertEquals("训练工程单位", merged.getProperty(OcTestContentFactory.TRAIN_ENGINEER_RECIPE_KEY));
        assertEquals("训练坦克", merged.getProperty(OcTestContentFactory.TRAIN_TANK_RECIPE_KEY));
        assertEquals("建造熔炉", merged.getProperty(OcTestContentFactory.BUILD_SMELTER_RECIPE_KEY));
        assertEquals("兵工厂", merged.getProperty(OcTestContentFactory.ARSENAL_BUILDING_KEY));
        assertEquals("建造兵工厂", merged.getProperty(OcTestContentFactory.BUILD_ARSENAL_RECIPE_KEY));
        assertEquals("训练基地卡车", merged.getProperty(OcTestContentFactory.TRAIN_BASE_TRUCK_RECIPE_KEY));
        // Engine built-in keys ride the plugin pack: the client default language reads Chinese.
        assertEquals("玩家", merged.getProperty(OcEngine.PLAYER_ENTITY_KEY));
        assertEquals("仓库", merged.getProperty(OcEngine.WAREHOUSE_BUILDING_KEY));
        assertEquals("铁矿石", merged.getProperty(OcEngine.IRON_ORE_ITEM_KEY));
        assertEquals("铁锭", merged.getProperty(OcEngine.IRON_INGOT_ITEM_KEY));
        // Description keys too, so the registry endpoint never falls back for these.
        assertTrue(merged.containsKey(OcTestContentFactory.ZOMBIE_ENTITY_KEY + ".description"));
        assertTrue(merged.containsKey(OcEngine.PLAYER_ENTITY_KEY + ".description"));
    }

    @Test
    @DisplayName("en-US 包替换引擎内置包后仍携带 oc.engine.* 的英文文本")
    void enUsPackKeepsTheEngineBuiltInKeysResolvable() {
        OcEngine engine = OcTestSupport.engine(3L);
        var merged = engine.i18nRegistry().mergedBundle("en-US");

        assertEquals("Zombie", merged.getProperty(OcTestContentFactory.ZOMBIE_ENTITY_KEY));
        // The plugin pack replaced the engine's en-US pack (later registration wins), so the
        // engine keys must come from the plugin file now.
        assertEquals("Player", merged.getProperty(OcEngine.PLAYER_ENTITY_KEY));
        assertEquals("Warehouse", merged.getProperty(OcEngine.WAREHOUSE_BUILDING_KEY));
        assertEquals("Arsenal", merged.getProperty(OcTestContentFactory.ARSENAL_BUILDING_KEY));
        assertEquals("Train Base Truck", merged.getProperty(OcTestContentFactory.TRAIN_BASE_TRUCK_RECIPE_KEY));
        assertEquals("Iron Ore", merged.getProperty(OcEngine.IRON_ORE_ITEM_KEY));
        assertEquals("Iron Ingot", merged.getProperty(OcEngine.IRON_INGOT_ITEM_KEY));
    }

    @Test
    @DisplayName("类型键即注册键：zombie 的 nameKey 与注册表键一致")
    void typeNameKeysAreTheRegistryKeys() {
        OcEngine engine = OcTestSupport.engine(4L);

        var zombie = OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY);
        assertEquals(OcTestContentFactory.ZOMBIE_ENTITY_KEY, zombie.getNameKey());
        assertTrue(engine.registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .containsKey(zombie.getNameKey()));
    }

}
