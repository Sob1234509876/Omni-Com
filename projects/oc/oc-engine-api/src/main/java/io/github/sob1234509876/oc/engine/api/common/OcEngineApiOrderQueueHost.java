package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import lombok.NonNull;

/**
 * Shared mixin for every instance that runs a mixed order queue — shared by
 * {@code OcEngineApiEntityInstance}, {@code OcEngineApiFactoryInstance} and
 * {@code OcEngineApiBuilderInstance}. Every procedural operation of the instance runs
 * through this one queue, one order at a time in offer order.
 */
public interface OcEngineApiOrderQueueHost {

    /**
     * The instance's mixed order queue (fully mixed over the bare
     * {@link OcEngineApiOrder}). Setting the queue's current value to {@code null}
     * cancels the executing order; removing a pending order drops it before it starts.
     */
    @NonNull
    OcEngineApiOrderQueue<OcEngineApiOrder> getOrderQueue();

}
