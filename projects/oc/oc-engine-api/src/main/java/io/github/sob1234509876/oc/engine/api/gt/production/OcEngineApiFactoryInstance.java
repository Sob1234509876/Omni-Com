package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import lombok.NonNull;
import org.jetbrains.annotations.Range;

/**
 * The live half of a factory. Production and train orders share this one mixed queue
 * ({@link OcEngineApiOrderQueue} over the bare {@link OcEngineApiOrder}); they run one at a time in
 * offer order, advancing by the factory's batch capacity per tick.
 */
public interface OcEngineApiFactoryInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiFactory> {

    @Range(from = 0, to = 1)
    double getRotation();

    void setRotation(@Range(from = 0, to = 1) double rotation);

    /**
     * The factory's order queue (production and train orders mixed). Setting the queue's current
     * value to {@code null} cancels the executing order; removing a pending order drops it before
     * it starts.
     */
    @NonNull
    OcEngineApiOrderQueue<OcEngineApiOrder> getOrderQueue();

}
