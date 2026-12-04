package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRenderable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTextured;
import lombok.NonNull;

public interface OcEngineApiTurret extends OcEngineApiTypeAncestor,
        OcEngineApiTextured,
        OcEngineApiRenderable {

    int getTicksPerAttack();

    @NonNull
    OcEngineApiBullet getBullet();

}
