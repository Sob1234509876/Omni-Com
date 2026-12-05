package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRender;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTexture;
import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import lombok.NonNull;

public interface OcEngineApiBullet extends OcEngineApiTypeAncestor,
        OcEngineApiHasTexture,
        OcEngineApiHasRender {

    long getLifespan();

    double getSpeed();

    @NonNull
    OcGggNaturalNumber getDamage();

    @NonNull
    OcGggNaturalNumber getPowerNeededToDestroy();

}
