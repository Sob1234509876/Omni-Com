package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRender;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTexture;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;

import lombok.NonNull;

public interface OcEngineApiBullet extends OcEngineApiTypeAncestor,
        OcEngineApiHasTexture,
        OcEngineApiHasRender {

    long getLifespan();

    double getSpeed();

    @NonNull
    OcGggIntegerNumber getDamage();

    // Area damage around the impact point, as a fraction of the direct damage; zero means the
    // shell carries no splash at all.
    @NonNull
    OcGggIntegerNumber getSplashDamage();

    // The splash radius around the impact point in tiles, zero = no splash; pairs with
    // getSplashDamage — the share lands only on entities of the strike target's camp and falls
    // off with the squared relative distance.
    double getSplashRadius();

    @NonNull
    OcGggIntegerNumber getPowerNeededToDestroy();

}
