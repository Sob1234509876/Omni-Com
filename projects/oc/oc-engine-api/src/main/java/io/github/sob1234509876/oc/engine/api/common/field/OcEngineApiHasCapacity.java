package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

public interface OcEngineApiHasCapacity {

    @NonNull
    NaturalNumber getUsedSpace();

    void setUsedSpace(@NonNull NaturalNumber usedSpace);

}
