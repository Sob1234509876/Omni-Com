package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEnginePlugin;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.concurrent.atomic.AtomicLong;

// The test game-content plugin: the classic content set (ported verbatim from the old
// oc-server default content, renamed to the current vocabulary) plus extension content so
// every engine content path gets a carrier and a test. Loaded by the server through
// OcEnginePlugins.install and runnable standalone through OcEnginePlugins.run.
//
// Two lives:
// - content plugin: the server loads this jar through OcEnginePlugins.install, which
//   registers the instance as a Spring singleton bean and calls onRegister so the plugin
//   fills the engine's registries.
// - runnable plugin: OcEnginePlugins.run(OcTestContentPlugin.class, ...) calls the main
//   below inside a child classloader over this plugin's own code source, which is the
//   smoke-test entry for the plugin mechanism.
//
// The recycle counter is instance state on purpose: the content factory wires the recycle
// action's logic to this plugin's counter, so a test can observe the action run() effect
// through the plugin instance it registered the content with. onRegister also starts the
// iron mine's self-continuing production task, the plugin's answer to the engine having no
// building production system yet.
@NoArgsConstructor
public class OcTestContentPlugin implements OcEnginePlugin {

    // How many times the registered recycle action ran (through the ACTION order path).
    @Getter
    @NonNull
    private final AtomicLong recycleRuns = new AtomicLong();

    @Override
    public @NonNull String getName() {
        return "test-content";
    }

    // Every call builds a fresh content graph, so one plugin instance can register against
    // several engines without sharing mutable types between them.
    @Override
    public void onRegister(@NonNull OcEngine engine) {
        OcTestContentFactory.register(engine, recycleRuns::incrementAndGet);
        // The second map: the hell dimension rides the flattened dimension list behind surface.
        OcTestContentFactory.registerHellWorld(engine);
        // The iron mine ticker is a foreign task (a bare Runnable contract), so it rides the
        // engine's own drain phase and keeps resubmitting itself every tick.
        engine.submit(new OcTestIronMineTask(engine));
        // Hostile life: the random invasion rolls a first-seen chunk every 20 ticks, the night
        // zombies press the surface world after dark, and each zombie hunts the nearest player
        // body on its own two second sweep (the claw turret lands the actual damage). Same
        // self-continuing pattern.
        engine.submit(new OcTestEnemySpawnTask(engine));
        engine.submit(new OcTestNightZombieTask(engine));
        engine.submit(new OcTestZombieHuntTask(engine));
        // The opening portal pair: once the first base warehouse stands, a bidirectional gate
        // pair links the surface near the base with a walkable patch of the hell dimension.
        engine.submit(new OcTestPortalPairTask(engine));
    }

    // The OcEnginePlugins.run entry point: a smoke test that proves the plugin class loaded
    // and executed inside its own classloader.
    public static void main(@NonNull String[] args) {
        System.out.println("oc-plugin-test loaded and ran; args = " + String.join(",", args));
    }
}
