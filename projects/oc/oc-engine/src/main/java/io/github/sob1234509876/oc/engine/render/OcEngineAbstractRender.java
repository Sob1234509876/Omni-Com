package io.github.sob1234509876.oc.engine.render;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

// Shared body of the stateless text renders: one singleton per renderable kind turns the payload
// instance into a OcEngineTextRenderInstruction. Payloads that are not the expected instance type
// still render, with a dash id, so a snapshot never crashes on foreign content.
abstract class OcEngineAbstractRender
        implements OcEngineApiRender {

    // Renderable kind this instance emits ("entity", "bullet", ...).
    @NonNull
    abstract String kind();

    @Override
    public @NonNull OcEngineTextRenderInstruction getInstruction(@Nullable Object payload) {
        return new OcEngineTextRenderInstruction(kind(), idOf(payload));
    }

    // The id the instruction carries: the payload's id when it is an instance ancestor, a dash
    // otherwise. Renders receive the instance itself as payload from the snapshot, so the
    // position the client draws at is the instance's own live location, not a copy the render
    // receives.
    @NonNull
    static String idOf(@Nullable Object payload) {
        return payload instanceof OcEngineApiInstanceAncestor<?> instance
                ? instance.getId()
                : "-";
    }
}
