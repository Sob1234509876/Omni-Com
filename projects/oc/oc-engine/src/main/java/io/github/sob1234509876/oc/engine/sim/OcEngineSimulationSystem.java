package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;

import lombok.NonNull;

/**
 * One step of the simulation pipeline. Every tick the engine calls the systems in ascending
 * {@link #order()} order, which makes the phase ordering explicit and lets a new system slot itself
 * between two existing phases instead of hard coding into the tick body.
 */
public interface OcEngineSimulationSystem {

    /** Stable name used in debug output, profiling and the pipeline description. */
    @NonNull
    String name();

    /** Phase of this system; lower runs earlier. */
    int order();

    /** Advances this system by one tick on the engine thread. */
    void tick(OcEngine engine);
}
