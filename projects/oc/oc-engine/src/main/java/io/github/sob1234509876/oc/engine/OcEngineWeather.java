package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiWeather;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineWeatherRender;
import lombok.Data;
import lombok.NonNull;

import java.net.URL;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiWeather}: a weather
 * kind a dimension can carry. The render defaults to the shared text render; content replaces it
 * with its own implementation when it wants a richer instruction stream.
 */
@Data
public class OcEngineWeather implements OcEngineApiWeather {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private URL icon;

    @NonNull
    private OcEngineApiRender render = OcEngineWeatherRender.getInstance();

}
