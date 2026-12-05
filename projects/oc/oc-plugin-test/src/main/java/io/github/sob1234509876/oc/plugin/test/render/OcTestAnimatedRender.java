package io.github.sob1234509876.oc.plugin.test.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderCommand;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// The soldier's animation script render: every call emits the same two frame script (set
// frame, hold, advance, hold) run twice per draw, which is the whole command contract a
// client has to honour: non-empty sprite list, before/after command lists, loops > 1.
// Stateless, so one shared instance serves every soldier instance, mirroring the engine's
// per kind singleton renders.
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcTestAnimatedRender implements OcEngineApiRender {

    public static final String FRAME_ONE = "soldier-idle-0";

    public static final String FRAME_TWO = "soldier-idle-1";

    private static final OcTestAnimatedRender INSTANCE = new OcTestAnimatedRender();

    @NonNull
    public static OcTestAnimatedRender getInstance() {
        return INSTANCE;
    }

    @Override
    public @NonNull OcEngineApiRenderInstruction getInstruction(double x, double y,
            @Nullable Object payload) {
        List<OcEngineApiRenderCommand> before = List.of(
                OcTestSetFrameRenderCommand.of(FRAME_ONE),
                OcTestSleepRenderCommand.of(FRAME_ONE, 0.4d));
        List<OcEngineApiRenderCommand> after = List.of(
                OcTestSetFrameRenderCommand.of(FRAME_TWO),
                OcTestSleepRenderCommand.of(FRAME_TWO, 0.4d));
        return OcTestAnimationFrameInstruction.of(List.of(FRAME_ONE, FRAME_TWO), before, after, 2);
    }
}
