package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import org.jetbrains.annotations.Nullable;

public interface OcEngineApiHasTarget {

    @Nullable
    OcEngineApiEntityInstance getTarget();

    void setTarget(@Nullable OcEngineApiEntityInstance target);

}
