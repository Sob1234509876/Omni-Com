package io.github.sob1234509876.oc.engine.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;

import lombok.Getter;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The tile render: emits one {@link OcEngineApiSingleColorRenderInstruction} per world tile, with
 * the requested world coordinates embedded exactly as they come in (tile top left corner, not an
 * instance center). Tiles are types without instances, so the payload is always irrelevant.
 *
 * <p>Shared strategy: one instance per {@code "#RRGGBB"} color ({@code of}), so the six noise tiles
 * and any content tile stay on exactly one render object each. The color is bound at {@code of}
 * time and the tile recomputes on every {@code getRender()}, so a recolored tile switches renders
 * without any re-registration.
 */
public final class OcEngineTileRender implements OcEngineApiRender {

    /** Per color share of the stateless render. */
    @NonNull
    private static final Map<@NonNull String, @NonNull OcEngineTileRender> SHARES =
            new ConcurrentHashMap<>();

    /** The {@code "#RRGGBB"} color this render emits. */
    @Getter
    @NonNull
    private final String color;

    private OcEngineTileRender(@NonNull String color) {
        this.color = color;
    }

    /** The shared render that emits {@code color} as single color instructions. */
    @NonNull
    public static OcEngineTileRender of(@NonNull String color) {
        return SHARES.computeIfAbsent(color, OcEngineTileRender::new);
    }

    @Override
    @NonNull
    public OcEngineApiSingleColorRenderInstruction getInstruction(double x, double y,
            @Nullable Object payload) {
        return OcEngineApiSingleColorRenderInstruction.of(x, y, color);
    }

}
