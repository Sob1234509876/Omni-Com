package io.github.sob1234509876.oc.engine;

import lombok.NonNull;

// A content plugin. A jar (or class directory) built on the engine implements this interface with
// a no-arg constructor; OcEnginePlugins#load instantiates it and OcEnginePlugins#install hands it
// the engine through onRegister, where the plugin fills the engine's content registries
// (registryOf(...)) with its types. The instance registered under its name is the plugin's
// identity for the rest of the run.
public interface OcEnginePlugin {

    // The registry key and Spring singleton name of this plugin.
    @NonNull
    String getName();

    // Called once after the plugin instance was created (and, on the install path, registered as
    // a singleton bean). The implementation puts its content into the engine's registries here.
    void onRegister(@NonNull OcEngine engine);
}
