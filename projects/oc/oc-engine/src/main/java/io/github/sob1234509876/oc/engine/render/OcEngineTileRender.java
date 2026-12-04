package io.github.sob1234509876.oc.engine.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The tile render: emits the {@link OcEngineApiSingleColorRenderInstruction} of its tile type. Tile
 * rendering is type level — the instruction describes the look of the type and carries no
 * coordinates (the client places it per cell from the tile placement indices); the coordinate and
 * payload parameters of the generic render contract are ignored.
 *
 * <p>Shared strategy: one instance per {@code "#RRGGBB"} color ({@code of}), so the six noise tiles
 * and any content tile stay on exactly one render object each. The color is bound at {@code of}
 * time and the tile recomputes on every {@code getRender()}, so a recolored tile switches renders
 * without any re-registration.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcEngineTileRender implements OcEngineApiRender {

    /** Per color share of the stateless render. */
    @NonNull
    private static final Map<@NonNull String, @NonNull OcEngineTileRender> SHARES =
            new ConcurrentHashMap<>();

    /** The {@code "#RRGGBB"} color this render emits. */
    @Getter
    @NonNull
    private final String color;

    /** The shared render that emits {@code color} as single color instructions. */
    @NonNull
    public static OcEngineTileRender of(@NonNull String color) {
        return SHARES.computeIfAbsent(color, OcEngineTileRender::new);
    }

    /**
     * The type level instruction: the coordinates and payload are ignored (tiles are types, not
     * instances — the placement grid positions them on the client), so every call returns the same
     * single color instruction for this render's color.
     */
    @Override
    @NonNull
    public OcEngineApiSingleColorRenderInstruction getInstruction(double x, double y,
            @Nullable Object payload) {
        return OcEngineApiSingleColorRenderInstruction.of(color);
    }

}
