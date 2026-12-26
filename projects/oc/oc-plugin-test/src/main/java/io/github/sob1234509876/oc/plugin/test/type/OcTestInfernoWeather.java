package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import lombok.NonNull;

// The underworld weather: the hell dimension's burning sky.
public final class OcTestInfernoWeather {

    public static final String KEY = "oc.testplugin.weather.inferno";

    private OcTestInfernoWeather() {
    }

    // Creates the inferno weather (registration stays with the factory; the hell dimension
    // reuses it as its sky).
    public static OcEngineWeather create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestInfernoWeather.class, new OcEngineWeather(KEY,
                "oc.testplugin.weather.inferno.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
