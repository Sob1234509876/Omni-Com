package io.github.sob1234509876.oc.engine.render;

import lombok.NonNull;

/**
 * Text render of the weather kind; the default {@code OcEngineApiRender} of the matching engine type.
 */
public final class OcEngineWeatherRender extends OcEngineAbstractRender {

    /** Shared stateless instance. */
    public static final OcEngineWeatherRender INSTANCE = new OcEngineWeatherRender();

    private OcEngineWeatherRender() {
    }

    /** Shared stateless instance, accessor style for consistency with the API classes. */
    public static @NonNull OcEngineWeatherRender getInstance() {
        return INSTANCE;
    }

    @Override
    @NonNull
    String kind() {
        return "weather";
    }
}
