package io.github.sob1234509876.oc.plugin.test.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSetAnimationFrameRenderCommand;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

// One keyframe step: pins the main render to the named sprite. The type discriminator and
// the linear algorithm come from the API interface defaults, so the implementation only
// carries the sprite.
@Getter
@EqualsAndHashCode
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcTestSetFrameRenderCommand implements OcEngineApiSetAnimationFrameRenderCommand {

    @NonNull
    private final String sprite;

    @NonNull
    public static OcTestSetFrameRenderCommand of(@NonNull String sprite) {
        return new OcTestSetFrameRenderCommand(sprite);
    }
}
