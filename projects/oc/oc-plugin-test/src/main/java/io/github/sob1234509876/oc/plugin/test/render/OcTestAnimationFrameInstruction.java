package io.github.sob1234509876.oc.plugin.test.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderCommand;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import lombok.NonNull;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.Getter;
import lombok.AccessLevel;

import java.util.List;

// The plugin's animation script instruction: sprites plus the surrounding command lists the
// render contract carries. A plain immutable carrier — @Getter over final fields keeps the
// interface accessor names (getSprites/getBeforeMainRender/getAfterMainRender/getLoops),
// which is what a client keyed on the JSON shape consumes.
@Getter
@EqualsAndHashCode
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcTestAnimationFrameInstruction implements OcEngineApiRenderInstruction {

    @NonNull
    private final List<@NonNull String> sprites;

    @NonNull
    private final List<@NonNull OcEngineApiRenderCommand> beforeMainRender;

    @NonNull
    private final List<@NonNull OcEngineApiRenderCommand> afterMainRender;

    private final int loops;

    // Factory per the value type convention: builds the immutable script in one call.
    @NonNull
    public static OcTestAnimationFrameInstruction of(@NonNull List<@NonNull String> sprites,
            @NonNull List<@NonNull OcEngineApiRenderCommand> beforeMainRender,
            @NonNull List<@NonNull OcEngineApiRenderCommand> afterMainRender, int loops) {
        return new OcTestAnimationFrameInstruction(sprites, beforeMainRender, afterMainRender,
                loops);
    }
}
