package io.github.sob1234509876.oc.engine.api.render;

import lombok.NonNull;

public interface OcEngineApiSleepRenderCommand extends OcEngineApiRenderCommand {

    @Override
    @NonNull
    default String getType() {
        return "sleep";
    }

    double getSleepTime(); // In seconds

}
