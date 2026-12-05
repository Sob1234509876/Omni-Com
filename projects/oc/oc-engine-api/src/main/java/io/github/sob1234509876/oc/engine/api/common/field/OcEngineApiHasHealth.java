package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import lombok.NonNull;

public interface OcEngineApiHasHealth {
    @NonNull
    OcGggNaturalNumber getHealth();

    void setHealth(@NonNull OcGggNaturalNumber health);
}
