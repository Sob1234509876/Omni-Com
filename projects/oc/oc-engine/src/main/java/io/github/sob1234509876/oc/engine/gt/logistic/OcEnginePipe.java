package io.github.sob1234509876.oc.engine.gt.logistic;

import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipe;

import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipe}: the
 * type half of the pipe pair. Flow is the pipe's working budget: transfers through the pipe consume
 * it and the regeneration phase refills it each tick.
 */
@Data
public class OcEnginePipe implements OcEngineApiPipe {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private NaturalNumber maxFlow = Natural.ONE;

    @NonNull
    private NaturalNumber flowRegenerationRate = Natural.ZERO;

}
