package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiOrderQueueHost;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRotatable;
import lombok.NonNull;

/**
 * The live half of a builder. Construction orders run through this queue
 * (over the bare {@code OcEngineApiOrder}), one at a time in offer
 * order, accumulating the builder's work speed per tick.
 */
public interface OcEngineApiBuilderInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiBuilder>,
        OcEngineApiRotatable,
        OcEngineApiOrderQueueHost {
}
