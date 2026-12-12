package io.github.sob1234509876.oc.engine.gt.logistic;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipe;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;

// Implementation of OcEngineApiPipe: the type half of the pipe pair. Flow is the pipe's working
// budget: transfers through the pipe consume it and the regeneration phase refills it each tick.
@Data
public class OcEnginePipe implements OcEngineApiPipe {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    // The pipe's texture URL; null until content wires a real asset.
    @Nullable
    private URL texture = null;

    @NonNull
    private OcGggIntegerNumber maxFlow = OcEngineAmounts.ONE;

    @NonNull
    private OcGggIntegerNumber flowRegenerationRate = OcEngineAmounts.ZERO;

}
