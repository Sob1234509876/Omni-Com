package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.i18n.OcEngineApiLanguagePack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.ListResourceBundle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The language pack registry: the built-in en-US pack init() registers, the register/query/
// enumerate API and the override + merge semantics of mergedBundle. Packs here use programmatic
// ListResourceBundles (a standard ResourceBundle implementation) so no properties fixtures ride
// the test.
class OcEngineI18nRegistryTest {

    // A pack over a programmatic bundle.
    private static OcEngineLanguagePack pack(String language, String[][] entries) {
        return new OcEngineLanguagePack(language, 0L, new ListResourceBundle() {
            @Override
            protected Object[][] getContents() {
                return entries;
            }
        });
    }

    @Test
    @DisplayName("init 注册内置 en-US 包：按语言可查，携带 oc.engine.* 英文文本")
    void initRegistersBuiltInEnUsPack() {
        OcEngine engine = OcEngineTestSupport.engine(20L);

        assertTrue(engine.i18nRegistry().byLanguage(OcEngine.DEFAULT_LANGUAGE_NAME).isPresent(),
                "the built-in default pack is registered after init()");
        var merged = engine.i18nRegistry().mergedBundle(OcEngine.DEFAULT_LANGUAGE_NAME);
        assertEquals("Player", merged.getProperty(OcEngine.PLAYER_ENTITY_KEY),
                "the built-in pack carries the English display text of the built-in keys");
        assertEquals("Warehouse", merged.getProperty(OcEngine.WAREHOUSE_BUILDING_KEY));
        assertEquals("Iron Ore", merged.getProperty(OcEngine.IRON_ORE_ITEM_KEY));
        assertEquals("Iron Ingot", merged.getProperty(OcEngine.IRON_INGOT_ITEM_KEY));
    }

    @Test
    @DisplayName("init 注册内置 zh-CN 包：按语言可查，携带 oc.engine.* 中文文本（含创造模式玩家）")
    void initRegistersBuiltInZhCnPack() {
        OcEngine engine = OcEngineTestSupport.engine(25L);

        assertTrue(engine.i18nRegistry().byLanguage(OcEngine.CHINESE_LANGUAGE_NAME).isPresent(),
                "the built-in Chinese pack is registered after init()");
        var merged = engine.i18nRegistry().mergedBundle(OcEngine.CHINESE_LANGUAGE_NAME);
        assertEquals("玩家", merged.getProperty(OcEngine.PLAYER_ENTITY_KEY));
        assertEquals("创造模式玩家", merged.getProperty(OcEngine.CREATIVE_PLAYER_ENTITY_KEY),
                "the creative avatar ships its Chinese display text");
        assertEquals("仓库", merged.getProperty(OcEngine.WAREHOUSE_BUILDING_KEY));
        assertEquals("铁矿石", merged.getProperty(OcEngine.IRON_ORE_ITEM_KEY));
    }

    @Test
    @DisplayName("register/byLanguage/languages：注册后可按语言代码查询并枚举")
    void registerQueryAndEnumerate() {
        OcEngine engine = OcEngineTestSupport.engine(21L);
        var registry = engine.i18nRegistry();

        registry.register(pack("zh-CN", new String[][] {{"some.key", "文本"}}));

        assertTrue(registry.byLanguage("zh-CN").isPresent(), "the pack answers for its language");
        assertEquals("文本", registry.mergedBundle("zh-CN").getProperty("some.key"));
        assertTrue(registry.languages().containsAll(List.of("en-US", "zh-CN")),
                "both language codes enumerate");
        assertFalse(registry.byLanguage("fr-FR").isPresent(), "no pack answers for fr-FR");
        assertTrue(registry.mergedBundle("fr-FR").isEmpty(),
                "the merged projection of an unknown language is empty");
    }

    @Test
    @DisplayName("覆盖语义：同语言代码后注册的包整体替换先注册的（后注册优先）")
    void laterRegistrationReplacesEarlierPackOfSameCode() {
        OcEngine engine = OcEngineTestSupport.engine(22L);
        var registry = engine.i18nRegistry();

        registry.register(pack("zh-CN", new String[][] {
                {"some.key", "第一版"}, {"only.first", "仅第一包"}}));
        registry.register(pack("zh-CN", new String[][] {{"some.key", "第二版"}}));

        assertEquals("第二版", registry.mergedBundle("zh-CN").getProperty("some.key"),
                "the later registered pack answers");
        assertFalse(registry.mergedBundle("zh-CN").containsKey("only.first"),
                "the replaced pack's keys are gone with it");
        assertEquals(1, registry.languages().stream().filter("zh-CN"::equals).count(),
                "one registry slot per language code");
    }

    @Test
    @DisplayName("合并投影：同语言的多个包按注册序合并，后者的键覆盖前者")
    void mergedBundleMergesPacksOfOneLanguageWithLaterKeysWinning() {
        OcEngine engine = OcEngineTestSupport.engine(23L);
        var registry = engine.i18nRegistry();

        var first = pack("zh-CN", new String[][] {{"shared.key", "前者"}, {"first.only", "仅前者"}});
        var second = pack("zh-CN", new String[][] {{"shared.key", "后者"}, {"second.only", "仅后者"}});
        registry.register(first);
        // A second pack of the same language riding a custom registry key — the merge path the
        // single-code-per-slot put semantics never hit, kept honest for foreign registrations.
        registry.put("custom-slot", second);

        var merged = registry.mergedBundle("zh-CN");
        assertEquals("后者", merged.getProperty("shared.key"), "later keys override earlier ones");
        assertEquals("仅前者", merged.getProperty("first.only"));
        assertEquals("仅后者", merged.getProperty("second.only"));
    }

    @Test
    @DisplayName("包的 name 即语言代码，creationTime 随包携带")
    void packCarriesItsLanguageAndCreationTime() {
        var pack = pack("de-DE", new String[][] {{"k", "v"}});
        OcEngine engine = OcEngineTestSupport.engine(24L);
        engine.i18nRegistry().register(pack);

        var registered = engine.i18nRegistry().byLanguage("de-DE").orElseThrow();
        assertEquals("de-DE", registered.getName());
        assertEquals(0L, registered.getCreationTime());
        assertEquals("v", registered.getBundle().getString("k"));
        assertTrue(engine.registryOf(OcEngineApiLanguagePack.class).containsKey("de-DE"),
                "the pack registry is a regular engine registry under the pack kind class");
    }

}
