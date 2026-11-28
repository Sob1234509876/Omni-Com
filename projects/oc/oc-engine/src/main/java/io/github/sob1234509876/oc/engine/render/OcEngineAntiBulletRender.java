package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;

/**
 * Text render of the antibullet kind; the default {@code OcEngineApiRender} of the matching engine type.
 */
public final class OcEngineAntiBulletRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEngineAntiBulletRender INSTANCE = new OcEngineAntiBulletRender();

    private OcEngineAntiBulletRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEngineAntiBulletRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "antibullet";
    }
}
