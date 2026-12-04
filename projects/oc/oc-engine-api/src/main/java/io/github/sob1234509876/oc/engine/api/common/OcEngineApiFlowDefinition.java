package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

/**
 * Shared mixin for every type that defines a flow budget — shared by
 * {@code OcEngineApiPortal} and {@code OcEngineApiPipe}. Flow is the working budget
 * of the transport: transfers through it consume the instance pool
 * ({@code OcEngineApiFlowBearer}) and the regeneration phase refills it each tick
 * up to the max defined here.
 */
public interface OcEngineApiFlowDefinition {

    /** The pool ceiling: flow the transport can carry at most. */
    @NonNull
    NaturalNumber getMaxFlow();

    /** The flow refill per regeneration tick, up to {@link #getMaxFlow()}. */
    @NonNull
    NaturalNumber getFlowRegenerationRate();

}
