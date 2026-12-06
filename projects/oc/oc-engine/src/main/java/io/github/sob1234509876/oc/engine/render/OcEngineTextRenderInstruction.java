package io.github.sob1234509876.oc.engine.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderCommand;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import lombok.NonNull;

import java.util.List;

// The engine's plain text render instruction: a compact "kind:id" line that the text renderer
// of the web client can parse, with the position resolved from the id on the client side (the
// payload the engine rendered carries its own live location). The server snapshot is a list of
// these; richer clients replace the render objects on the types with their own implementations.
// As a degenerate script it carries no sprites and no surrounding commands, with one loop.
public record OcEngineTextRenderInstruction(@NonNull String kind, @NonNull String id)
        implements OcEngineApiRenderInstruction {

    @Override
    public @NonNull String toString() {
        return kind + ":" + id;
    }

    @Override
    public @NonNull List<@NonNull String> getSprites() {
        return List.of();
    }

    @Override
    public @NonNull List<@NonNull OcEngineApiRenderCommand> getBeforeMainRender() {
        return List.of();
    }

    @Override
    public @NonNull List<@NonNull OcEngineApiRenderCommand> getAfterMainRender() {
        return List.of();
    }

    @Override
    public int getLoops() {
        return 1;
    }
}
