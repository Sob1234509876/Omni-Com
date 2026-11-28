package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;

/**
 * Text render of the portal kind; the default {@code OcEngineApiRender} of the matching engine type.
 */
public final class OcEnginePortalRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEnginePortalRender INSTANCE = new OcEnginePortalRender();

    private OcEnginePortalRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEnginePortalRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "portal";
    }
}
