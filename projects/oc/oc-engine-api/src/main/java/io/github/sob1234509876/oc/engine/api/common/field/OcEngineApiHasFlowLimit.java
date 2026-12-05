package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import lombok.NonNull;

public interface OcEngineApiHasFlowLimit {

    @NonNull
    OcGggNaturalNumber getMaxFlow();

    @NonNull
    OcGggNaturalNumber getFlowRegenerationRate();

}
