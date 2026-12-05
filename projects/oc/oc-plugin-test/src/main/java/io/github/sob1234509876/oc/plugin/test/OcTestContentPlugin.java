package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEnginePlugin;
import lombok.NoArgsConstructor;
import lombok.NonNull;

// The test game-content plugin. The blank template registers nothing; the real
// content lands in a later change together with the coverage tests that walk
// every engine path the content touches.
//
// Two lives:
// - content plugin: the server loads this jar through OcEnginePlugins.install,
//   which registers the instance as a Spring singleton bean and calls
//   onRegister so the plugin fills the engine's registries.
// - runnable plugin: OcEnginePlugins.run(OcTestContentPlugin.class, ...) calls
//   the main below inside a child classloader over this plugin's own code
//   source, which is the smoke-test entry while the content grows.
@NoArgsConstructor
public class OcTestContentPlugin implements OcEnginePlugin {

    @Override
    public @NonNull String getName() {
        return "test-content";
    }

    // Content registration lands with the first real content change; the blank
    // template deliberately touches nothing.
    @Override
    public void onRegister(@NonNull OcEngine engine) {
    }

    // The OcEnginePlugins.run entry point: a smoke test that proves the plugin
    // class loaded and executed inside its own classloader.
    public static void main(@NonNull String[] args) {
        System.out.println("oc-plugin-test loaded and ran; args = " + String.join(",", args));
    }
}
