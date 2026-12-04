package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import lombok.NonNull;

public interface OcEngineApiHasOrderQueue {

    @NonNull
    OcEngineApiOrderQueue<OcEngineApiOrder> getOrderQueue();

}
