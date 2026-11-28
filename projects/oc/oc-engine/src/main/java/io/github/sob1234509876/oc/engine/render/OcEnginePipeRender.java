package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;

/**
 * Text render of the pipe kind; the default {@code OcEngineApiRender} of the matching engine type.
 */
public final class OcEnginePipeRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEnginePipeRender INSTANCE = new OcEnginePipeRender();

    private OcEnginePipeRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEnginePipeRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "pipe";
    }
}
