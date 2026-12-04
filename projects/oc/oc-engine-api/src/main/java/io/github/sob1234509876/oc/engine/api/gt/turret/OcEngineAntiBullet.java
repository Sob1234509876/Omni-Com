package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRenderable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTextured;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

public interface OcEngineAntiBullet extends OcEngineApiTypeAncestor,
        OcEngineApiTextured,
        OcEngineApiRenderable {

    double getRange();

    @NonNull
    NaturalNumber getMaxPower();

    @NonNull
    NaturalNumber getPowerRegenerateRate();

}
