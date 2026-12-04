package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRotatable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTargeting;
import lombok.NonNull;

public interface OcEngineApiTurretInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiTurret>,
        OcEngineApiRotatable,
        OcEngineApiTargeting {

    int getTicksSinceAttack();

    void setTicksSinceAttack(int ticksSinceAttack);

}
