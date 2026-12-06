package io.github.sob1234509876.oc.engine.api.render;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

public interface OcEngineApiRender {

    // Position is payload business: the snapshot hands the rendered instance itself in, so a
    // render reads live state (turret rotation, location) straight off it.
    @NonNull
    OcEngineApiRenderInstruction getInstruction(@Nullable Object payload);

}
