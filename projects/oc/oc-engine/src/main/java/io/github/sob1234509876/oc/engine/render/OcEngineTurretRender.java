package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;

/**
 * Text render of the turret kind; the default {@code OcEngineApiRender} of the matching engine type.
 */
public final class OcEngineTurretRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEngineTurretRender INSTANCE = new OcEngineTurretRender();

    private OcEngineTurretRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEngineTurretRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "turret";
    }
}
