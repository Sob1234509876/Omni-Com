package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;

import lombok.NonNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Ordered list of {@link OcEngineSimulationSystem}s that makes up one simulation tick. Systems are
 * kept sorted by {@link OcEngineSimulationSystem#order()} on insertion, so the phase order is a
 * property of the systems themselves and adding a new one cannot accidentally run it at the wrong
 * time. Ported from the old {@code oc-rts-engine} {@code SystemPipeline}.
 */
public final class OcEngineSystemPipeline {

    @NonNull
    private final List<OcEngineSimulationSystem> systems = new ArrayList<>();

    /** Adds a system, keeping the list sorted by phase. */
    @NonNull
    public OcEngineSystemPipeline add(@NonNull OcEngineSimulationSystem system) {
        systems.add(system);
        systems.sort(Comparator.comparingInt(OcEngineSimulationSystem::order));
        return this;
    }

    @NonNull
    public OcEngineSystemPipeline remove(@NonNull OcEngineSimulationSystem system) {
        systems.remove(system);
        return this;
    }

    @NonNull
    public List<OcEngineSimulationSystem> getSystems() {
        return List.copyOf(systems);
    }

    /** Runs every system once, in phase order. */
    public void tick(@NonNull OcEngine engine) {
        for (int i = 0; i < systems.size(); i++) {
            systems.get(i).tick(engine);
        }
    }

    /** Human readable phase list, handy when a scenario seems to do nothing. */
    @NonNull
    public List<String> describe() {
        List<String> description = new ArrayList<>(systems.size());
        for (OcEngineSimulationSystem system : systems) {
            description.add(system.order() + ": " + system.name());
        }
        return description;
    }
}
