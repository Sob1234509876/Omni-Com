package io.github.sob1234509876.oc.engine.api.common.field;

import org.jetbrains.annotations.Range;

public interface OcEngineApiHasRotation {

    @Range(from = 0, to = 1)
    double getRotation();

    void setRotation(@Range(from = 0, to = 1) double rotation);

}
