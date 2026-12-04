package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRenderable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTextured;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

public interface OcEngineApiFactory extends OcEngineApiTypeAncestor,
        OcEngineApiTextured,
        OcEngineApiRenderable {

    @NonNull
    NaturalNumber getBatchSize();

    @NonNull
    NaturalNumber getSpeedMultiplier();

}
