package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRender;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTexture;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

public interface OcEngineApiFactory extends OcEngineApiTypeAncestor,
        OcEngineApiHasTexture,
        OcEngineApiHasRender {

    @NonNull
    OcGggIntegerNumber getBatchSize();

    @NonNull
    OcGggIntegerNumber getSpeedMultiplier();

    // Advance stride in ticks (1 = every tick): additive extension so the progress system can
    // integrate the content-configured production slowness through the API face.
    int getTickStride();

}
