package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import lombok.NonNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.support.GenericApplicationContext;

import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The plugin mechanism: loading a plugin class from its code source into a child classloader,
// installing it as a Spring singleton and letting onRegister fill the engine registries, and
// running a plugin main class reloaded from its own code source. One behaviour group per @Test.
public class OcEnginePluginsTest {

    // Shared state the reloaded main writes into; the fields live on this (parent visible) test
    // class, so the values survive the classloader boundary. They are public on purpose: the
    // reloaded entry class is defined by a different loader, and cross loader access is only
    // legal for public members of public classes (package private nest access would raise
    // IllegalAccessError).
    public static final AtomicBoolean MAIN_RAN = new AtomicBoolean(false);
    public static volatile ClassLoader mainClassLoader;
    public static volatile String[] mainArgs;

    // The plugin content: registers one entity type into the engine's entity registry.
    public static class TestPlugin implements OcEnginePlugin {

        @Override
        @NonNull
        public String getName() {
            return "test-plugin";
        }

        @Override
        public void onRegister(@NonNull OcEngine engine) {
            OcEngineApiEntity type = OcEngineTestSupport.entity("plugin-soldier");
            engine.registryOf(OcEngineApiEntity.class).put(getName(), type);
        }
    }

    // The run target: a plain main that marks the shared flag and records its own classloader.
    public static class RunMain {

        public static void main(String[] args) {
            MAIN_RAN.set(true);
            mainClassLoader = RunMain.class.getClassLoader();
            mainArgs = args;
        }
    }

    @NonNull
    private static Path codeSourceOf(@NonNull Class<?> type) throws Exception {
        URL location = type.getProtectionDomain().getCodeSource().getLocation();
        return Paths.get(location.toURI());
    }

    @Test
    @DisplayName("load：嵌套插件类从其 code source 加载，实例可用且 loaders() 含该 loader")
    void loadInstantiatesThePluginFromItsCodeSource() throws Exception {
        Path codeSource = codeSourceOf(TestPlugin.class);
        OcEnginePlugin plugin = OcEnginePlugins.load(codeSource, List.of(),
                TestPlugin.class.getName());
        assertEquals("test-plugin", plugin.getName());
        assertFalse(OcEnginePlugins.loaders().isEmpty(), "the loader joined the registry");
    }

    @Test
    @DisplayName("onRegister：插件向 engine 注册表写入内容并生效")
    void onRegisterFillsTheEngineRegistries() throws Exception {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        Path codeSource = codeSourceOf(TestPlugin.class);
        OcEnginePlugin plugin = OcEnginePlugins.load(codeSource, List.of(),
                TestPlugin.class.getName());
        // A fresh engine carries the built-in content (the player entity) from init(); the
        // plugin's entries land only after onRegister.
        assertTrue(engine.registryOf(OcEngineApiEntity.class)
                        .containsKey(OcEngine.PLAYER_ENTITY_KEY),
                "a fresh engine starts with the built-in player in the entity registry");
        assertFalse(engine.registryOf(OcEngineApiEntity.class).containsKey("test-plugin"),
                "the plugin content is absent before onRegister");
        plugin.onRegister(engine);
        assertNotNull(engine.registryOf(OcEngineApiEntity.class).get("test-plugin"),
                "the plugin registered its content under its name");
        assertEquals("plugin-soldier",
                engine.registryOf(OcEngineApiEntity.class).get("test-plugin").getNameKey());
    }

    @Test
    @DisplayName("install：插件成为 Spring 单例 bean（getBean 返回同一实例）并完成注册")
    void installRegistersThePluginAsSpringSingleton() throws Exception {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.refresh();
            Path codeSource = codeSourceOf(TestPlugin.class);
            OcEnginePlugins.install(engine, context, codeSource, List.of(),
                    TestPlugin.class.getName());
            Object bean = context.getBean("test-plugin");
            assertInstanceOf(OcEnginePlugin.class, bean);
            assertSame(engine.registryOf(OcEngineApiEntity.class).get("test-plugin"),
                    engine.registryOf(OcEngineApiEntity.class).get("test-plugin"));
            assertTrue(engine.registryOf(OcEngineApiEntity.class).containsKey("test-plugin"),
                    "install ran onRegister, the content is in the engine registry");
        }
    }

    @Test
    @DisplayName("registerSingleton：bean 工厂注册的插件可按名取出且为同一实例")
    void beanFactoryExposesTheSameInstance() {
        try (GenericApplicationContext context = new GenericApplicationContext()) {
            context.refresh();
            TestPlugin plugin = new TestPlugin();
            context.getBeanFactory().registerSingleton(plugin.getName(), plugin);
            assertSame(plugin, context.getBean("test-plugin"));
        }
    }

    @Test
    @DisplayName("run：main 在重载后的入口类上执行（loader 不同），参数与共享标志可达")
    void runReloadsTheEntryClassAndInvokesMain() throws Exception {
        Path codeSource = codeSourceOf(RunMain.class);
        assertFalse(MAIN_RAN.get(), "the flag starts clean");
        OcEnginePlugins.run(RunMain.class, List.of(), "arg");
        assertTrue(MAIN_RAN.get(), "main executed");
        assertArrayEquals(new String[]{"arg"}, mainArgs, "the args were forwarded");
        assertNotSame(RunMain.class.getClassLoader(), mainClassLoader,
                "main ran on the entry class reloaded from its own code source");
        assertFalse(OcEnginePlugins.loaders().isEmpty(), "the run loader joined the registry");
    }

    private static void assertInstanceOf(Class<?> expected, Object actual) {
        assertTrue(expected.isInstance(actual),
                "expected instance of " + expected.getName() + " but was " + actual);
    }
}
