package io.github.sob1234509876.oc.engine.api.common.container;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import lombok.NonNull;

public interface OcEngineApiCarrierContainer {

    @NonNull
    OccObservableList<@NonNull OcEngineApiCarrierInstance> getCarriers();

}
