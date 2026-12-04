package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import lombok.NonNull;

/**
 * Shared mixin for every type that carries a render — shared by
 * {@code OcEngineApiEntity}, {@code OcEngineApiBuilding}, {@code OcEngineApiTile},
 * {@code OcEngineApiWeather}, {@code OcEngineApiFactory}, {@code OcEngineApiBuilder},
 * {@code OcEngineApiTurret}, {@code OcEngineApiBullet} and {@code OcEngineAntiBullet}.
 * The API only declares the contract; the engine interprets it, and clients switch on
 * the returned instruction.
 */
public interface OcEngineApiRenderable {

    /**
     * The render that turns the subject into a render instruction for the client pipeline.
     * Type level: the returned instruction carries no coordinates — the client places it
     * per instance from the placement data.
     */
    @NonNull
    OcEngineApiRender getRender();

}
