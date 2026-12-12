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

// The engine built-in content's flat fill look: emits the API single color instruction of the
// bound color, the same instruction shape the tile render pipeline uses. The engine's own content
// (the player entity above all) ships without art assets, so its look is one striking color; a
// content plugin may swap the render object or pin a texture on the type afterwards.
//
// Shared strategy: one instance per "#RRGGBB" color (of), mirroring OcEngineTileRender, so every
// built-in look stays on exactly one render object per color.
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcEngineSingleColorRender implements OcEngineApiRender {

    // Per color share of the stateless render.
    @NonNull
    private static final Map<@NonNull String, @NonNull OcEngineSingleColorRender> SHARES =
            new ConcurrentHashMap<>();

    // The "#RRGGBB" color this render emits.
    @Getter
    @NonNull
    private final String color;

    // The shared render that emits color as single color instructions.
    @NonNull
    public static OcEngineSingleColorRender of(@NonNull String color) {
        return SHARES.computeIfAbsent(color, OcEngineSingleColorRender::new);
    }

    // The type level instruction: the payload is ignored, a solid fill has no per instance state
    // (the client resolves the draw position from the rendered instance itself).
    @Override
    @NonNull
    public OcEngineApiRenderInstruction getInstruction(@Nullable Object payload) {
        return OcEngineApiSingleColorRenderInstruction.of(color);
    }

}
