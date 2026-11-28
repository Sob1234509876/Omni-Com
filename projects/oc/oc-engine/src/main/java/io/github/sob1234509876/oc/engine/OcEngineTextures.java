package io.github.sob1234509876.oc.engine;

import lombok.NonNull;
import lombok.experimental.UtilityClass;

import java.net.MalformedURLException;
import java.net.URL;

/**
 * Shared placeholder textures and icons. The API types carry {@link URL} fields that must be
 * non-null on some getters ({@code OcEngineApiItem#getIcon}, {@code OcEngineApiTile#getTexture}),
 * so every implementation type needs a safe default before the game content assigns a real asset.
 * The {@code .invalid} DNS TLD is intentional: these are placeholders that can never resolve, which
 * keeps an unconfigured content type visibly broken instead of silently loading something else.
 */
@UtilityClass
public class OcEngineTextures {

    /** Placeholder used by tiles, weather and every icon-bearing type until real content arrives. */
    @NonNull
    public final URL DEFAULT_TEXTURE = texture("https://assets.omnicom.invalid/default.png");

    /** Placeholder tile texture of the noise generator's water surface. */
    @NonNull
    public final URL WATER = texture("https://assets.omnicom.invalid/tile-water.png");

    /** Placeholder tile texture of the noise generator's beach strip. */
    @NonNull
    public final URL SAND = texture("https://assets.omnicom.invalid/tile-sand.png");

    /** Placeholder tile texture of the noise generator's open grass land. */
    @NonNull
    public final URL GRASS = texture("https://assets.omnicom.invalid/tile-grass.png");

    /** Placeholder tile texture of the noise generator's forest ground. */
    @NonNull
    public final URL FOREST = texture("https://assets.omnicom.invalid/tile-forest.png");

    /** Placeholder tile texture of the noise generator's hill ground. */
    @NonNull
    public final URL HILL = texture("https://assets.omnicom.invalid/tile-hill.png");

    /** Placeholder tile texture of the noise generator's impassable rock. */
    @NonNull
    public final URL ROCK = texture("https://assets.omnicom.invalid/tile-rock.png");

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
