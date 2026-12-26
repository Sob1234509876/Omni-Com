package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import lombok.NonNull;

// The classic rain weather.
public final class OcTestRainWeather {

    public static final String KEY = "oc.testplugin.weather.rain";

    private OcTestRainWeather() {
    }

    // Creates the rain weather (registration stays with the factory).
    public static OcEngineWeather create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestRainWeather.class, new OcEngineWeather(KEY,
                "oc.testplugin.weather.rain.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
