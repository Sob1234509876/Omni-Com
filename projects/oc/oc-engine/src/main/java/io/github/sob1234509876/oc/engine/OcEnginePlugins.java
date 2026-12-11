package io.github.sob1234509876.oc.engine;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The plugin loader facade. Three entry points:
//
// load: build a child classloader over the plugin jar (plus its dependencies), instantiate the
// plugin class by name and keep the loader alive forever (plugin classes are hot references once
// instantiated; closing the loader would break every instance minted from it).
//
// install: load, register the plugin instance as a Spring singleton bean under its own name, then
// call onRegister so the plugin fills the engine's registries.
//
// run: launch another plugin module's main class in a child classloader built from the plugin's
// own code source plus dependencies — the same pattern the oc-server boot plugin uses to start
// plugin applications. The entry class is reloaded from the plugin location by name even when the
// caller's classloader already carries it, so the main body runs against a fresh copy of itself;
// everything else keeps the normal parent first delegation, which is what lets the plugin share
// the engine API types and the caller's harness classes.
//
// The static registry holds one URLClassLoader per loaded plugin, keyed by the plugin name
// (load/install) or the plugin class name (run). Loaders are never closed — plugin code outlives
// the call that loaded it.
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcEnginePlugins {

    @NonNull
    private static final Map<@NonNull String, @NonNull URLClassLoader> LOADERS = new LinkedHashMap<>();

    // Loads the plugin class from jar (dependencies first on the parent classpath, jar in front on
    // the loader), instantiates it through its no-arg constructor and registers the loader under
    // the plugin's name. The class is resolved by name through the new loader, so a fresh engine
    // process picks the jar's bytes even when a stale copy of the class exists elsewhere.
    @NonNull
    public static OcEnginePlugin load(@NonNull Path jar, @NonNull List<Path> dependencies,
            @NonNull String pluginClassName) {
        URLClassLoader loader = new URLClassLoader(urls(jar, dependencies),
                OcEnginePlugins.class.getClassLoader());
        try {
            Class<?> type = Class.forName(pluginClassName, true, loader);
            if (!OcEnginePlugin.class.isAssignableFrom(type)) {
                throw new IllegalArgumentException("plugin class " + pluginClassName
                        + " does not implement OcEnginePlugin");
            }
            OcEnginePlugin plugin = (OcEnginePlugin) type.getDeclaredConstructor().newInstance();
            LOADERS.put(plugin.getName(), loader);
            return plugin;
        } catch (@NonNull ReflectiveOperationException | IllegalArgumentException e) {
            // Nothing usable came out of this loader (no instance was minted and it never
            // joins the registry), so it is closed right away — a leaked loader would keep
            // the jar file handle alive (visible as a locked file on Windows) after the
            // start failed loudly.
            try {
                loader.close();
            } catch (@NonNull IOException ignored) {
                // The loud failure below is the part that matters; a stuck handle is noise.
            }
            throw new IllegalStateException("cannot load plugin class " + pluginClassName
                    + " from " + jar, e);
        }
    }

    // The Spring Boot path: load, expose the plugin as a singleton bean of the running context
    // (injectable by name wherever plugins are consumed), then let it register its content.
    public static void install(@NonNull OcEngine engine,
            @NonNull ConfigurableApplicationContext context, @NonNull Path jar,
            @NonNull List<Path> dependencies, @NonNull String pluginClassName) {
        OcEnginePlugin plugin = load(jar, dependencies, pluginClassName);
        context.getBeanFactory().registerSingleton(plugin.getName(), plugin);
        plugin.onRegister(engine);
    }

    // Runs the given plugin class's static main(String[]) in a child classloader over the class's
    // own code source (jar or class directory) plus dependencies. The entry class reloads from
    // that code source; see the class comment for the delegation contract.
    public static void run(@NonNull Class<?> plugin, @NonNull List<Path> dependencies,
            @NonNull String... args) {
        List<URL> urls = new ArrayList<>();
        urls.add(locationOf(plugin));
        for (Path dependency : dependencies) {
            urls.add(toUrl(dependency));
        }
        String entryName = plugin.getName();
        ClassLoader parent = plugin.getClassLoader();
        URLClassLoader loader = new URLClassLoader(urls.toArray(URL[]::new), parent) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                // Only the entry class reloads child first; every other name keeps parent first
                // delegation so the plugin shares the engine API types and the caller's classes.
                if (!name.equals(entryName)) {
                    return super.loadClass(name, resolve);
                }
                synchronized (getClassLoadingLock(name)) {
                    Class<?> loaded = findLoadedClass(name);
                    if (loaded == null) {
                        try {
                            loaded = findClass(name);
                        } catch (@NonNull ClassNotFoundException e) {
                            // A code source without the binary (in-memory classes and the like)
                            // falls back to the parent instead of failing the launch.
                            return super.loadClass(name, resolve);
                        }
                    }
                    if (resolve) {
                        resolveClass(loaded);
                    }
                    return loaded;
                }
            }
        };
        try {
            Class<?> reloaded = Class.forName(entryName, true, loader);
            Method main = reloaded.getMethod("main", String[].class);
            main.invoke(null, (Object) args);
            LOADERS.put(entryName, loader);
        } catch (@NonNull ReflectiveOperationException e) {
            throw new IllegalStateException("cannot run plugin class " + entryName, e);
        }
    }

    // Read only view of the live plugin classloaders, in registration order.
    @NonNull
    public static List<@NonNull URLClassLoader> loaders() {
        return List.copyOf(LOADERS.values());
    }

    // Jar in front, dependencies behind, so the plugin's own classes win inside its loader.
    @NonNull
    private static URL[] urls(@NonNull Path jar, @NonNull List<Path> dependencies) {
        List<URL> urls = new ArrayList<>();
        urls.add(toUrl(jar));
        for (Path dependency : dependencies) {
            urls.add(toUrl(dependency));
        }
        return urls.toArray(URL[]::new);
    }

    @NonNull
    private static URL locationOf(@NonNull Class<?> plugin) {
        try {
            return plugin.getProtectionDomain().getCodeSource().getLocation();
        } catch (@NonNull IllegalArgumentException e) {
            throw new IllegalStateException("no code source for " + plugin.getName(), e);
        }
    }

    @NonNull
    private static URL toUrl(@NonNull Path path) {
        try {
            return path.toUri().toURL();
        } catch (@NonNull MalformedURLException e) {
            throw new IllegalArgumentException("path is not a URL: " + path, e);
        }
    }
}
