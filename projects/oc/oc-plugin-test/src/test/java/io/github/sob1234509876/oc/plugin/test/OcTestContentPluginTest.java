package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEnginePlugin;
import io.github.sob1234509876.oc.engine.OcEnginePlugins;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import lombok.NonNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The plugin mechanism exercised with this plugin's own class and code source: loading the
// plugin class from its code source into a child classloader, installing it as a Spring
// singleton that fills the engine registries, and running the plugin main reloaded from its
// own code source. One seam per @Test.
class OcTestContentPluginTest {

    @NonNull
    private static Path codeSourceOf(@NonNull Class<?> type) throws Exception {
        URL location = type.getProtectionDomain().getCodeSource().getLocation();
        return Paths.get(location.toURI());
    }

    @Test
    @DisplayName("插件名固定为 test-content")
    void nameIsStable() {
        assertEquals("test-content", new OcTestContentPlugin().getName());
    }

    @Test
    @DisplayName("load：插件类从其 code source 加载，实例可用且 loaders() 含该 loader")
    void loadInstantiatesThePluginFromItsCodeSource() throws Exception {
        Path codeSource = codeSourceOf(OcTestContentPlugin.class);
        OcEnginePlugin plugin = OcEnginePlugins.load(codeSource, List.of(),
                OcTestContentPlugin.class.getName());
        assertEquals("test-content", plugin.getName());
        assertFalse(OcEnginePlugins.loaders().isEmpty(), "the loader joined the registry");
    }

    @Test
    @DisplayName("install：插件成为 Spring 单例 bean，onRegister 把整套内容写进引擎 registry")
    void installRegistersThePluginAsSpringSingletonAndFillsTheRegistries() throws Exception {
        OcEngine engine = new OcEngine(1L);
        engine.init();
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.refresh();
            Path codeSource = codeSourceOf(OcTestContentPlugin.class);
            OcEnginePlugins.install(engine, context, codeSource, List.of(),
                    OcTestContentPlugin.class.getName());
            Object bean = context.getBean("test-content");
            assertInstanceOf(OcEnginePlugin.class, bean);
            assertEquals("test-content", ((OcEnginePlugin) bean).getName());
            assertNotNull(engine.registryOf(OcEngineApiEntity.class)
                            .get(OcTestContentFactory.PLAYER_ENTITY_NAME),
                    "the classic content landed through the install path");
            assertNotNull(engine.registryOf(OcEngineApiEntity.class)
                            .get(OcTestContentFactory.SOLDIER_ENTITY_NAME),
                    "the extension content landed through the install path");
        }
    }

    @Test
    @DisplayName("onRegister：重复注册构建全新内容图，两个引擎互不共享可变类型")
    void repeatedRegistrationBuildsAFreshContentGraph() {
        OcTestContentPlugin plugin = new OcTestContentPlugin();
        OcEngine first = OcTestSupport.engine(plugin, 2L);
        OcEngine second = OcTestSupport.engine(plugin, 3L);
        assertNotSame(
                OcTestSupport.entity(first, OcTestContentFactory.PLAYER_ENTITY_NAME),
                OcTestSupport.entity(second, OcTestContentFactory.PLAYER_ENTITY_NAME),
                "each engine registered its own mutable content graph");
        assertSame(OcTestSupport.entity(first, OcTestContentFactory.PLAYER_ENTITY_NAME),
                first.registryOf(OcEngineApiEntity.class)
                        .get(OcTestContentFactory.PLAYER_ENTITY_NAME));
    }

    @Test
    @DisplayName("run：插件 main 在重载后的入口类上执行并打印冒烟输出")
    void runReloadsTheEntryClassAndInvokesMain() throws Exception {
        Path codeSource = codeSourceOf(OcTestContentPlugin.class);
        PrintStream original = System.out;
        ByteArrayOutputStream capture = new ByteArrayOutputStream();
        System.setOut(new PrintStream(capture, true, StandardCharsets.UTF_8));
        try {
            OcEnginePlugins.run(OcTestContentPlugin.class, List.of(), "smoke");
        } finally {
            System.setOut(original);
        }
        assertTrue(capture.toString(StandardCharsets.UTF_8)
                        .contains("oc-plugin-test loaded and ran; args = smoke"),
                "the reloaded main ran: " + capture);
        assertDoesNotThrow(() -> OcEnginePlugins.load(codeSource, List.of(),
                OcTestContentPlugin.class.getName()),
                "the same code source also loads through the load seam");
    }
}
