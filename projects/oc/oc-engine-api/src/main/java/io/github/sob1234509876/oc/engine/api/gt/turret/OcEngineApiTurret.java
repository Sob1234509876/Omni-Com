package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRender;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTexture;
import lombok.NonNull;

public interface OcEngineApiTurret extends OcEngineApiTypeAncestor,
        OcEngineApiHasTexture,
        OcEngineApiHasRender {

    int getTicksPerAttack();

    // Turning rate of the barrel in circles per tick (1.0 = a full turn in one tick): additive
    // extension so the combat system integrates the barrel's turn through the API face.
    double getRotationSpeed();

    @NonNull
    OcEngineApiBullet getBullet();

}
