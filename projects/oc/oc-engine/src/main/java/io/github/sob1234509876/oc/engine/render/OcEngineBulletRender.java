package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;

/**
 * Text render of the bullet kind; the default {@code OcEngineApiRender} of the matching engine type.
 */
public final class OcEngineBulletRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEngineBulletRender INSTANCE = new OcEngineBulletRender();

    private OcEngineBulletRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEngineBulletRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "bullet";
    }
}
