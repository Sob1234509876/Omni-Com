package io.github.sob1234509876.oc.plugin.test.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSleepRenderCommand;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

// One pause step: holds the current frame for the given seconds before the next command.
// The type discriminator comes from the API interface default; the implementation adds the
// duration the client waits.
@Getter
@EqualsAndHashCode
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcTestSleepRenderCommand implements OcEngineApiSleepRenderCommand {

    @NonNull
    private final String sprite;

    private final double sleepTime;

    @NonNull
    public static OcTestSleepRenderCommand of(@NonNull String sprite, double sleepTime) {
        return new OcTestSleepRenderCommand(sprite, sleepTime);
    }
}
