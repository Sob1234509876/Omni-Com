package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

public interface OcEngineApiHasHealthMetadata {

    @NonNull
    NaturalNumber getMaxHealth();

    @NonNull
    NaturalNumber getHealthRegenerationRate();
}
