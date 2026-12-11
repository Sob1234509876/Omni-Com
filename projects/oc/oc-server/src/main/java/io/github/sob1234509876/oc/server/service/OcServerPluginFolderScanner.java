package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEnginePlugins;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;
import java.util.stream.Stream;

// The plugins-folder scanner (oc.server.plugins-folder, default "plugins"): the drop-zone
// counterpart of the explicit oc.server.plugins[i] yml list. Every *.jar in the folder whose
// manifest carries the Oc-Engine-Plugin-Class main attribute is a content plugin and goes
// through the same OcEnginePlugins.install path the yml list uses; every other jar in the
// folder is a plain dependency library and rides each plugin's child classloader instead, so
// a plugin never needs its dependencies spelled out one by one. A missing folder is the plain
// "no drop zone" case and skips silently — deployments without one keep working through the
// yml list alone. A broken plugin jar (unreadable, missing class, not an OcEnginePlugin)
// fails the start loudly, exactly like the yml list does: a silently missing content set is a
// worse failure mode than a failed boot.
//
// A stateless boot-time facade with no Spring lifecycle of its own, so it mirrors the
// OcEnginePlugins shape (final class, static entry point) instead of the service beans.
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcServerPluginFolderScanner {

    // The manifest main attribute that marks a jar as a content plugin; the value is the fully
    // qualified plugin class (an OcEnginePlugin with a no-arg constructor).
    @NonNull
    public static final String PLUGIN_CLASS_ATTRIBUTE = "Oc-Engine-Plugin-Class";

    // Scans folder and installs every plugin jar into the engine, registering each plugin
    // instance as a singleton of the context. Returns the installed plugin class names, in
    // install order (jars sorted by file name, so two boots over the same folder agree).
    @NonNull
    public static List<@NonNull String> installAll(@NonNull Path folder,
            @NonNull OcEngine engine, @NonNull ConfigurableApplicationContext context) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }

        List<Path> jars = jars(folder);
        List<@NonNull String> installed = new ArrayList<>();

        for (Path jar : jars) {
            String pluginClassName = pluginClassName(jar);

            // No attribute: a common dependency library, not a plugin — it only shows up
            // behind the actual plugins' classloaders.
            if (pluginClassName == null) {
                continue;
            }

            // Every other jar in the folder backs this one (jar first, dependencies behind,
            // per the OcEnginePlugins loader contract), so a drop zone needs no per-jar
            // dependency wiring at all.
            var dependencies = jars.stream().filter(other -> !other.equals(jar)).toList();
            OcEnginePlugins.install(engine, context, jar, dependencies, pluginClassName);
            installed.add(pluginClassName);
        }

        return installed;
    }

    // Sorted by file name so the install order is stable across boots and machines.
    @NonNull
    private static List<@NonNull Path> jars(@NonNull Path folder) {
        try (Stream<Path> entries = Files.list(folder)) {
            return entries.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".jar"))
                    .sorted()
                    .toList();
        } catch (@NonNull IOException e) {
            throw new IllegalStateException("cannot list the plugin folder " + folder, e);
        }
    }

    // The Oc-Engine-Plugin-Class manifest value, or null when the jar is a dependency library.
    @Nullable
    private static String pluginClassName(@NonNull Path jar) {
        try (JarFile jarFile = new JarFile(jar.toFile())) {
            var manifest = jarFile.getManifest();
            if (manifest == null) {
                return null;
            }
            var value = manifest.getMainAttributes().getValue(PLUGIN_CLASS_ATTRIBUTE);
            return value == null || value.isBlank() ? null : value;
        } catch (@NonNull IOException e) {
            throw new IllegalStateException("cannot read the plugin jar manifest: " + jar, e);
        }
    }

}
