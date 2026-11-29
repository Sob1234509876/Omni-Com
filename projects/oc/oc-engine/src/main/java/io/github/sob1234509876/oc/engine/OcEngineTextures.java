package io.github.sob1234509876.oc.engine;

import lombok.NonNull;
import lombok.experimental.UtilityClass;

import java.net.MalformedURLException;
import java.net.URL;

/**
 * Shared placeholder textures and icons. The API types carry {@link URL} fields that must be
 * non-null on some getters ({@code OcEngineApiWeather#getIcon}, {@code OcEngineApiItemTag} and the
 * other icon-bearing types), so every implementation type needs a safe default before the game
 * content assigns a real asset. The {@code .invalid} DNS TLD is intentional: these are placeholders
 * that can never resolve, which keeps an unconfigured content type visibly broken instead of
 * silently loading something else.
 *
 * <p>Tiles are not on this list any more: their texture is empty by default and their look goes
 * through the single color render pipeline (see {@code OcEngineNoiseChunkGenerator} for the fixed
 * tile colors).
 */
@UtilityClass
public class OcEngineTextures {

    /** Placeholder used by weather and every icon-bearing type until real content arrives. */
    @NonNull
    public final URL DEFAULT_TEXTURE = texture("https://assets.omnicom.invalid/default.png");

    @NonNull
    private URL texture(@NonNull String spec) {
        try {
            return new URL(spec);
        } catch (@NonNull MalformedURLException e) {
            // Every constant above is a hard coded well formed URL, so this is unreachable.
            throw new IllegalStateException("built-in texture URL is malformed", e);
        }
    }
}
