package io.github.sob1234509876.oc.engine.api.render;

import lombok.NonNull;

public interface OcEngineApiSetAnimationFrameRenderCommand extends OcEngineApiRenderCommand {

    @Override
    @NonNull
    default String getType() {
        return "set-animation-frame";
    }

    default String getAlgorithm() {
        return "linear";
    }

}
