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

    // The turret's attack range in tiles: the furthest target it engages and the radius the
    // client draws. 0 means "not set" and the range is the bullet's reach (lifespan x speed), so
    // a type that names no range behaves exactly as before this field existed. A positive value
    // overrides the bullet's reach (the bullet still dies at its own lifespan: a range beyond it
    // would let the turret engage targets the shell never reaches).
    double getRange();

    @NonNull
    OcEngineApiBullet getBullet();

}
