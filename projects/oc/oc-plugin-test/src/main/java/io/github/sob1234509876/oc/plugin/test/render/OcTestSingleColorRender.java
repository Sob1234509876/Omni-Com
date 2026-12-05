package io.github.sob1234509876.oc.plugin.test.render;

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

// The plugin's flat fill render for one building type: emits the API single color
// instruction of the bound color, the same instruction shape the engine's tile render
// pipeline uses. Shares one instance per color like OcEngineTileRender.of does, so
// recolored content stays on exactly one render object per look.
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcTestSingleColorRender implements OcEngineApiRender {

    // Per color share of the stateless render.
    @NonNull
    private static final Map<@NonNull String, @NonNull OcTestSingleColorRender> SHARES =
            new ConcurrentHashMap<>();

    // The "#RRGGBB" color this render emits.
    @Getter
    @NonNull
    private final String color;

    @NonNull
    public static OcTestSingleColorRender of(@NonNull String color) {
        return SHARES.computeIfAbsent(color, OcTestSingleColorRender::new);
    }

    // The type level instruction: coordinates and payload are ignored, a solid fill has no
    // per instance state.
    @Override
    public @NonNull OcEngineApiRenderInstruction getInstruction(double x, double y,
            @Nullable Object payload) {
        return OcEngineApiSingleColorRenderInstruction.of(color);
    }
}
