package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;

/**
 * Text render of the builder kind; the default {@code OcEngineApiRender} of the matching engine type.
 */
public final class OcEngineBuilderRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEngineBuilderRender INSTANCE = new OcEngineBuilderRender();

    private OcEngineBuilderRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEngineBuilderRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "builder";
    }
}
