package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import lombok.NonNull;

/**
 * Run one action once. The engine advances the order one work unit per tick and calls
 * {@link OcEngineApiAction#run()} on completion — the queue gives the action ordering, progress
 * reporting and timeout semantics for free.
 */
public interface OcEngineApiActionOrder extends OcEngineApiOrder {

    /** The action to run when the order completes. */
    @NonNull
    OcEngineApiAction getAction();

}
