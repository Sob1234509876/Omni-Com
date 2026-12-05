package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

public interface OcEngineAntiBulletInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineAntiBullet> {

    @NonNull
    OcGggIntegerNumber getCurrentPower();

    void setCurrentPower(@NonNull OcGggIntegerNumber currentPower);

}
