package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRotation;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTarget;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTeam;
import lombok.NonNull;

public interface OcEngineApiBulletInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiBullet>,
        OcEngineApiHasRotation,
        OcEngineApiHasTarget,
        OcEngineApiHasTeam {

    double getX();

    double getY();

    void setX(double x);

    void setY(double y);

}
