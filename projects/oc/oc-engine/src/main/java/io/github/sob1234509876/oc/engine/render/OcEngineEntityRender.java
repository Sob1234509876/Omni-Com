package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;
/**
 * Text render of entity instances; the default {@code OcEngineApiRender} of
 * {@code OcEngineEntity}.
 */
public final class OcEngineEntityRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEngineEntityRender INSTANCE = new OcEngineEntityRender();

    private OcEngineEntityRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEngineEntityRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "entity";
    }
}
