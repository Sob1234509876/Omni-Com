package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

public interface OcEngineApiHasCapacity {

    @NonNull
    OcGggIntegerNumber getUsedSpace();

    void setUsedSpace(@NonNull OcGggIntegerNumber usedSpace);

}
