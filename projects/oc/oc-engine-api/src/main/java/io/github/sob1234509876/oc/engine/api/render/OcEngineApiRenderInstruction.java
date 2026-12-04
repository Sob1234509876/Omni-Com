package io.github.sob1234509876.oc.engine.api.render;

import lombok.NonNull;
import org.jetbrains.annotations.Range;

import java.util.List;

public interface OcEngineApiRenderInstruction {

    @NonNull
    List<@NonNull String> getSprites();

    @NonNull
    List<@NonNull OcEngineApiRenderCommand> getBeforeMainRender();

    @NonNull
    List<@NonNull OcEngineApiRenderCommand> getAfterMainRender();

    @Range(from = 0, to = Integer.MAX_VALUE) // Infinite loop for loops=0
    int getLoops();

}
