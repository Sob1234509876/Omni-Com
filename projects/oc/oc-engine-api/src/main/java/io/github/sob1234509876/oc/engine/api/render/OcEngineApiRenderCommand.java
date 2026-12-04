package io.github.sob1234509876.oc.engine.api.render;

import lombok.NonNull;

public interface OcEngineApiRenderCommand {

    @NonNull
    String getType();

    @NonNull
    String getSprite();

}
