package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasCapacity;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import lombok.NonNull;

public interface OcEngineApiCarrierInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiCarrier>,
        OcEngineApiHasCapacity {

    @NonNull
    OccObservableList<@NonNull OcEngineApiEntityInstance> getEntities();

}
