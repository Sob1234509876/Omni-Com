package io.github.sob1234509876.oc.engine.api.common;

import org.jetbrains.annotations.Range;

/**
 * Shared mixin for every instance with a facing — shared by
 * {@code OcEngineApiEntityInstance}, {@code OcEngineApiFactoryInstance},
 * {@code OcEngineApiBuilderInstance}, {@code OcEngineApiTurretInstance} and
 * {@code OcEngineApiBulletInstance}.
 */
public interface OcEngineApiRotatable {

    /**
     * The instance's facing as a normalized fraction of a full turn; {@code 0} and {@code 1}
     * are the same direction. Movement and turret aiming write it every tick.
     */
    @Range(from = 0, to = 1)
    double getRotation();

    /** Sets the facing; the value must lie in the annotated {@code [0, 1]} range. */
    void setRotation(@Range(from = 0, to = 1) double rotation);

}
