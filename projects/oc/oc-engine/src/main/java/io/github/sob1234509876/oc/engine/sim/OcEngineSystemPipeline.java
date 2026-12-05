package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;

import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Explicit list of {@link OcEngineSimulationSystem}s that makes up one simulation tick. The list is
 * assembled once at engine construction in declaration order and is immutable afterwards — the list
 * order is the execution order, so adding a new system means placing it at the matching position of
 * the assembly list, not picking a phase number. Ported from the old {@code oc-rts-engine}
 * {@code SystemPipeline}.
 */
@SuppressWarnings("ClassCanBeRecord")
public final class OcEngineSystemPipeline {

    @NonNull
    private final List<OcEngineSimulationSystem> systems;

    /** Freezes the pipeline in exactly the order the caller declared. */
    public OcEngineSystemPipeline(@NonNull List<OcEngineSimulationSystem> systems) {
        this.systems = List.copyOf(systems);
    }

    /** The frozen pipeline in execution order. */
    @NonNull
    public List<OcEngineSimulationSystem> getSystems() {
        return systems;
    }

    /** Runs every system once, in list order. */
    public void tick(@NonNull OcEngine engine) {
        for (OcEngineSimulationSystem system : systems) {
            system.tick(engine);
        }
    }

    /** Human readable system name list, handy when a scenario seems to do nothing. */
    @NonNull
    public List<String> describe() {
        List<String> description = new ArrayList<>(systems.size());
        for (OcEngineSimulationSystem system : systems) {
            description.add(system.name());
        }
        return description;
    }
}
