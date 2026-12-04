package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasOrderQueue;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRotation;
import lombok.NonNull;

/**
 * The live half of a factory. Production and train orders share this one mixed queue
 * (over the bare {@code OcEngineApiOrder}); they run one at a time in
 * offer order, advancing by the factory's batch capacity per tick.
 */
public interface OcEngineApiFactoryInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiFactory>,
        OcEngineApiHasRotation,
        OcEngineApiHasOrderQueue {
}
