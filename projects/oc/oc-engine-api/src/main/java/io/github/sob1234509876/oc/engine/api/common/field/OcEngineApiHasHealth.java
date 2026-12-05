package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

public interface OcEngineApiHasHealth {
    @NonNull
    OcGggIntegerNumber getHealth();

    void setHealth(@NonNull OcGggIntegerNumber health);
}
