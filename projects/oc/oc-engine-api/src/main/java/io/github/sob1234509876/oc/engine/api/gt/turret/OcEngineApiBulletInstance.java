package io.github.sob1234509876.oc.engine.api.gt.turret;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRotatable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTargeting;
import lombok.NonNull;

public interface OcEngineApiBulletInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiBullet>,
        OcEngineApiRotatable,
        OcEngineApiTargeting {

    double getX();

    double getY();

    void setX(double x);

    void setY(double y);

}
