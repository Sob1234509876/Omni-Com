package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiCapacityBearer;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import lombok.NonNull;

public interface OcEngineApiCarrierInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiCarrier>,
        OcEngineApiCapacityBearer {

    @NonNull
    OccObservableList<@NonNull OcEngineApiEntityInstance> getEntities();

}
