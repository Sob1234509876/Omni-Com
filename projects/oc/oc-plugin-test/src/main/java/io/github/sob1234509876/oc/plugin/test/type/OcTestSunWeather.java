package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import lombok.NonNull;

// The clear sky sun weather.
public final class OcTestSunWeather {

    public static final String KEY = "oc.testplugin.weather.sun";

    private OcTestSunWeather() {
    }

    // Creates the sun weather (registration stays with the factory).
    public static OcEngineWeather create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestSunWeather.class, new OcEngineWeather(KEY,
                "oc.testplugin.weather.sun.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
