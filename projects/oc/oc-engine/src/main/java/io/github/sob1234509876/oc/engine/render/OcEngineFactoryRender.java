package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;

/**
 * Text render of the factory kind; the default {@code OcEngineApiRender} of the matching engine type.
 */
public final class OcEngineFactoryRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEngineFactoryRender INSTANCE = new OcEngineFactoryRender();

    private OcEngineFactoryRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEngineFactoryRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "factory";
    }
}
