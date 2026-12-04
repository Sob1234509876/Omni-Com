package io.github.sob1234509876.oc.engine.api.common;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

/**
 * Shared mixin for every type that may carry a texture asset — shared by
 * {@code OcEngineApiEntity}, {@code OcEngineApiBuilding}, {@code OcEngineApiTile},
 * {@code OcEngineApiFactory}, {@code OcEngineApiBuilder}, {@code OcEngineApiTurret},
 * {@code OcEngineApiBullet} and {@code OcEngineAntiBullet}.
 */
public interface OcEngineApiTextured {

    /**
     * The subject's texture URL, or empty when no asset is assigned. Empty by default: types
     * carry no texture until content assigns a real asset, and the flat color path goes through
     * {@link OcEngineApiRenderable#getRender()} instead.
     */
    @NonNull
    Optional<@Nullable URL> getTexture();

}
