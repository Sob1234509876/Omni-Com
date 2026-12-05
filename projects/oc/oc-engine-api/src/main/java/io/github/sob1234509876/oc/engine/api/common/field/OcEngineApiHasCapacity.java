package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import lombok.NonNull;

public interface OcEngineApiHasCapacity {

    @NonNull
    OcGggNaturalNumber getUsedSpace();

    void setUsedSpace(@NonNull OcGggNaturalNumber usedSpace);

}
