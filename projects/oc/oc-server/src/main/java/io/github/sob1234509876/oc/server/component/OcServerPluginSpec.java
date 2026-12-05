package io.github.sob1234509876.oc.server.component;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.List;

// One oc.server.plugins[i] entry: a content plugin jar (or class directory) the server loads
// through a child URLClassLoader right after engine.init(), plus the plugin class implementing
// OcEnginePlugin inside it. dependencies lists the jars the plugin's loader carries behind its
// own code (see OcEnginePlugins#load for the classloader contract).
@Data
@NoArgsConstructor
public class OcServerPluginSpec {

    // Path of the plugin jar or class directory; missing paths fail the start loudly.
    @NonNull
    private String jar;

    // Jars the plugin needs on its loader besides the engine itself; loaded in list order.
    @NonNull
    private List<@NonNull String> dependencies = List.of();

    // The fully qualified plugin class implementing OcEnginePlugin, instantiated through its
    // no-arg constructor.
    @NonNull
    private String className;

}
