package io.github.sob1234509876.oc.engine.api.common;

import lombok.NonNull;

import java.net.URL;

/**
 * Shared mixin for every type that carries an icon — shared by
 * {@code OcEngineApiEntityTag}, {@code OcEngineApiItemTag}, {@code OcEngineApiTileTag},
 * {@code OcEngineApiItem} and {@code OcEngineApiWeather}.
 */
public interface OcEngineApiIconBearer {

    /** The icon asset shown for this subject in UI surfaces; never {@code null}. */
    @NonNull
    URL getIcon();

}
