package io.github.sob1234509876.oc.engine.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;

import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * The engine's plain text render instruction: a compact {@code "kind:id:x:y"} line that the text
 * renderer of the web client can parse. The server snapshot is a list of these; richer clients
 * replace the render objects on the types with their own implementations.
 */
@Data
@RequiredArgsConstructor
public class OcEngineTextRenderInstruction
        implements OcEngineApiRenderInstruction {

    @NonNull
    private final String kind;

    @NonNull
    private final String id;

    private final double x;

    private final double y;

    @Override
    public @NonNull String toString() {
        return kind + ":" + id + ":" + x + ":" + y;
    }
}
