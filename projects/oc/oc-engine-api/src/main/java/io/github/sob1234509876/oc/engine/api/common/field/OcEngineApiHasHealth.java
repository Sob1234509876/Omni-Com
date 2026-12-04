package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

public interface OcEngineApiHasHealth {
    @NonNull
    NaturalNumber getHealth();

    void setHealth(@NonNull NaturalNumber health);
}
