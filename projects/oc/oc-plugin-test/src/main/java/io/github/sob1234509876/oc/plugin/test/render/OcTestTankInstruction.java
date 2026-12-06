package io.github.sob1234509876.oc.plugin.test.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderCommand;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.List;

// The tank's instruction: hull and turret sprite names on the main render, the set-environment
// command in front of it (the client paints the turret layer rotated by the command before the
// main sprites). A plain immutable carrier in the OcTestAnimationFrameInstruction shape, with
// @Getter over final fields so the interface accessor names stay.
@Getter
@EqualsAndHashCode
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcTestTankInstruction implements OcEngineApiRenderInstruction {

    @NonNull
    private final List<@NonNull String> sprites;

    @NonNull
    private final List<@NonNull OcEngineApiRenderCommand> beforeMainRender;

    @NonNull
    private final List<@NonNull OcEngineApiRenderCommand> afterMainRender;

    private final int loops;

    // Factory per the value type convention: builds the immutable instruction in one call.
    @NonNull
    public static OcTestTankInstruction of(@NonNull List<@NonNull String> sprites,
            @NonNull List<@NonNull OcEngineApiRenderCommand> beforeMainRender,
            @NonNull List<@NonNull OcEngineApiRenderCommand> afterMainRender, int loops) {
        return new OcTestTankInstruction(sprites, beforeMainRender, afterMainRender, loops);
    }
}
