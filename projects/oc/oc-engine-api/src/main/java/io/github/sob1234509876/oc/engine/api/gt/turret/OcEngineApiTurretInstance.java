package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRotation;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTarget;
import lombok.NonNull;

public interface OcEngineApiTurretInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiTurret>,
        OcEngineApiHasRotation,
        OcEngineApiHasTarget {

    int getTicksSinceAttack();

    void setTicksSinceAttack(int ticksSinceAttack);

}
