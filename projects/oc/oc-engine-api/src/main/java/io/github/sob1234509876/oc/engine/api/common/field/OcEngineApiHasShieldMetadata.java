package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

public interface OcEngineApiHasShieldMetadata {

    @NonNull
    NaturalNumber getMaxShield();

    @NonNull
    NaturalNumber getShieldRegenerationRate();
}
