package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import lombok.NonNull;
import org.jetbrains.annotations.Range;

/**
 * The live half of a builder. Construction orders run through this queue
 * ({@link OcEngineApiOrderQueue} over the bare {@link OcEngineApiOrder}), one at a time in offer
 * order, accumulating the builder's work speed per tick.
 */
public interface OcEngineApiBuilderInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiBuilder> {

    @Range(from = 0, to = 1)
    double getRotation();

    void setRotation(@Range(from = 0, to = 1) double rotation);

    /**
     * The builder's order queue (build orders). Setting the queue's current value to {@code null}
     * cancels the executing order; removing a pending order drops it before it starts.
     */
    @NonNull
    OcEngineApiOrderQueue<OcEngineApiOrder> getOrderQueue();

}
