package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import lombok.NonNull;

// The extension storm weather.
public final class OcTestStormWeather {

    public static final String KEY = "oc.testplugin.weather.storm";

    private OcTestStormWeather() {
    }

    // Creates the storm weather (registration stays with the factory).
    public static OcEngineWeather create(@NonNull OcTestTypeContext context) {
        return context.put(OcTestStormWeather.class, new OcEngineWeather(KEY,
                "oc.testplugin.weather.storm.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE));
    }
}
