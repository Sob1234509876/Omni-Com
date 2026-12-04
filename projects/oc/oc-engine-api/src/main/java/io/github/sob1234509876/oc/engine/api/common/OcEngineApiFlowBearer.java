package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

/**
 * Shared mixin for every transport instance with a live flow pool — shared by
 * {@code OcEngineApiPortalInstance} and {@code OcEngineApiPipeInstance}. The pool
 * ceilings and refill rates live on the types ({@code OcEngineApiFlowDefinition}).
 */
public interface OcEngineApiFlowBearer {

    /** The instance's current flow budget; transfers consume it, regeneration refills it. */
    @NonNull
    NaturalNumber getFlow();

    /** Sets the current flow; transfers and the regeneration phase are the writers. */
    void setFlow(@NonNull NaturalNumber flow);

}
