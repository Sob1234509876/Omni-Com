package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRender;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTexture;
import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import lombok.NonNull;

public interface OcEngineApiFactory extends OcEngineApiTypeAncestor,
        OcEngineApiHasTexture,
        OcEngineApiHasRender {

    @NonNull
    OcGggNaturalNumber getBatchSize();

    @NonNull
    OcGggNaturalNumber getSpeedMultiplier();

}
