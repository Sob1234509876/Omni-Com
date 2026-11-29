package io.github.sob1234509876.oc.engine.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import lombok.NonNull;

/**
 * The engine's plain text render instruction: a compact {@code "kind:id:x:y"} line that the text
 * renderer of the web client can parse. The server snapshot is a list of these; richer clients
 * replace the render objects on the types with their own implementations.
 */
public record OcEngineTextRenderInstruction(@NonNull String kind, @NonNull String id, double x, double y)
        implements OcEngineApiRenderInstruction {

    @Override
    public @NonNull String toString() {
        return kind + ":" + id + ":" + x + ":" + y;
    }
}
