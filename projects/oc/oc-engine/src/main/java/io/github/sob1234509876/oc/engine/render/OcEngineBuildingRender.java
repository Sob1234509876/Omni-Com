package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;

/**
 * Text render of the building kind; the default {@code OcEngineApiRender} of the matching engine type.
 */
public final class OcEngineBuildingRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEngineBuildingRender INSTANCE = new OcEngineBuildingRender();

    private OcEngineBuildingRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEngineBuildingRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "building";
    }
}
