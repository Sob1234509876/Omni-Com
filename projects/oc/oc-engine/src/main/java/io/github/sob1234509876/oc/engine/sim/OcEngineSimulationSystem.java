package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;

import lombok.NonNull;

/**
 * One step of the simulation pipeline. The engine assembles its systems into an explicit list at
 * construction ({@code OcEngine} holds the canonical {@code List.of(...)}), and the pipeline calls
 * them strictly in list order — there are no phase numbers anymore. To slot a new system in, place
 * it at the matching position of the assembly list.
 */
public interface OcEngineSimulationSystem {

    /** Stable name used in debug output, profiling and the pipeline description. */
    @NonNull
    String name();

    /** Advances this system by one tick on the engine thread. */
    void tick(OcEngine engine);
}
