package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEnginePlugins;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.server.service.OcServerPluginFolderScanner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The plugins-folder drop zone: jars whose manifest carries Oc-Engine-Plugin-Class install
// through the real OcEnginePlugins path with the folder's remaining jars as dependencies,
// jars without the attribute stay dependency libraries, a missing folder skips silently and
// a broken plugin jar fails the start loudly. Real jar files are minted in a temp folder
// from the test plugin class on the test classpath; no Mongo/FTP or Spring server stack is
// involved — a bare engine plus a bare AnnotationConfigApplicationContext, like the plugin
// loading test.
class OcServerPluginFolderScannerTest {

    private static final String PLUGIN_CLASS_RESOURCE =
            "io/github/sob1234509876/oc/server/OcServerTestContent$TestContentPlugin.class";

    private static final String PLUGIN_HOST_RESOURCE =
            "io/github/sob1234509876/oc/server/OcServerTestContent.class";

    // CleanupMode.NEVER: a successfully installed plugin's loader stays alive forever by
    // design (see OcEnginePlugins), so its jar handle outlives the test and Windows would
    // refuse the recursive delete of an open jar.
    @TempDir(cleanup = CleanupMode.NEVER)
    Path tempDir;

    @Test
    @DisplayName("扫描安装带 Oc-Engine-Plugin-Class 的 jar，其余 jar 作为依赖随行")
    void installsPluginJarsAndCarriesTheRemainingJarsAsDependencies() throws Exception {
        var pluginJar = writeJar("test-content-plugin.jar", OcServerTestContent.PLUGIN_CLASS,
                PLUGIN_CLASS_RESOURCE, PLUGIN_HOST_RESOURCE);
        var dependencyJar = writeJar("content-support.jar", null);

        var engine = new OcEngine(42L);
        engine.init();

        try (var context = new AnnotationConfigApplicationContext()) {
            context.refresh();

            var installed = OcServerPluginFolderScanner.installAll(tempDir, engine, context);

            assertEquals(List.of(OcServerTestContent.PLUGIN_CLASS), installed);
            // onRegister took effect: the plugin content sits in the engine registries and the
            // plugin instance is a named singleton of the context, exactly like the yml path.
            assertTrue(engine.registryOf(OcEngineApiItem.class).containsKey(OcEngine.IRON_ORE_ITEM_KEY));
            assertNotNull(context.getBean(OcServerTestContent.PLUGIN_NAME));

            // The dependency contract: the plugin jar rides first on its loader and every
            // other folder jar sits behind it.
            var loader = loaderFor(pluginJar);
            assertEquals(0, urlIndex(loader, pluginJar), "the plugin jar rides first");
            assertTrue(urlIndex(loader, dependencyJar) > 0, "the dependency jar rides behind");
        }
    }

    @Test
    @DisplayName("无 Oc-Engine-Plugin-Class 的 jar 只是依赖库，不安装插件")
    void jarsWithoutTheAttributeStayPlainDependencies() throws Exception {
        writeJar("content-support.jar", null, PLUGIN_CLASS_RESOURCE, PLUGIN_HOST_RESOURCE);

        var engine = new OcEngine(42L);
        engine.init();

        try (var context = new AnnotationConfigApplicationContext()) {
            context.refresh();

            var installed = OcServerPluginFolderScanner.installAll(tempDir, engine, context);

            assertTrue(installed.isEmpty(), "a dependency library must not install as a plugin");
            // Two built-ins since creative mode landed: player plus creative-player.
            assertEquals(2, engine.registryOf(OcEngineApiEntity.class).size(),
                    "nothing installed: only the engine built-in player and creative player remain");
            assertTrue(OcEnginePlugins.loaders().stream()
                            .noneMatch(candidate -> candidate.getURLs().length > 0
                                    && candidate.getURLs()[0].getPath().endsWith("content-support.jar")),
                    "a dependency library got no plugin loader of its own");
        }
    }

    @Test
    @DisplayName("文件夹不存在时静默跳过，引擎保持空注册表")
    void missingFolderIsSkippedSilently() {
        var engine = new OcEngine(42L);
        engine.init();

        try (var context = new AnnotationConfigApplicationContext()) {
            context.refresh();

            var installed = OcServerPluginFolderScanner.installAll(
                    tempDir.resolve("does-not-exist"), engine, context);

            assertTrue(installed.isEmpty());
            // Two built-ins since creative mode landed: player plus creative-player.
            assertEquals(2, engine.registryOf(OcEngineApiEntity.class).size(),
                    "nothing installed: only the engine built-in player and creative player remain");
        }
    }

    @Test
    @DisplayName("坏插件 jar（清单指向缺失类）响亮失败，与 yml 列表同语义")
    void brokenPluginJarFailsTheStartLoudly() throws Exception {
        writeJar("broken-plugin.jar", "io.example.missing.MissingPlugin",
                PLUGIN_CLASS_RESOURCE, PLUGIN_HOST_RESOURCE);

        var engine = new OcEngine(42L);
        engine.init();

        try (var context = new AnnotationConfigApplicationContext()) {
            context.refresh();

            assertThrows(IllegalStateException.class,
                    () -> OcServerPluginFolderScanner.installAll(tempDir, engine, context));
        }
    }

    // A real jar on disk: a manifest with the plugin attribute when given, plus the named
    // classpath resources as entries — the shape a production content jar ships.
    private Path writeJar(String fileName, String pluginClassName, String... resources)
            throws IOException {
        var jar = tempDir.resolve(fileName);
        var manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        if (pluginClassName != null) {
            manifest.getMainAttributes().putValue(
                    OcServerPluginFolderScanner.PLUGIN_CLASS_ATTRIBUTE, pluginClassName);
        }
        try (var out = Files.newOutputStream(jar);
             var jarOut = new JarOutputStream(out, manifest)) {
            for (String resource : resources) {
                jarOut.putNextEntry(new ZipEntry(resource));
                try (var in = OcServerPluginFolderScannerTest.class.getClassLoader()
                        .getResourceAsStream(resource)) {
                    Objects.requireNonNull(in, "test classpath lost " + resource);
                    in.transferTo(jarOut);
                }
                jarOut.closeEntry();
            }
        }
        return jar;
    }

    // The plugin loader OcEnginePlugins kept for the jar just installed (the registry is
    // process-wide, so the lookup goes through the jar's own URL rather than position).
    private URLClassLoader loaderFor(Path pluginJar) {
        var path = pluginJar.toUri().getPath();
        for (var loader : OcEnginePlugins.loaders()) {
            for (URL url : loader.getURLs()) {
                if (url.getPath().equals(path)) {
                    return loader;
                }
            }
        }
        throw new AssertionError("no plugin loader carries " + path);
    }

    // Position of a jar on a loader, -1 when absent.
    private int urlIndex(URLClassLoader loader, Path jar) {
        var path = jar.toUri().getPath();
        var urls = loader.getURLs();
        for (int i = 0; i < urls.length; i++) {
            if (urls[i].getPath().equals(path)) {
                return i;
            }
        }
        return -1;
    }

}
